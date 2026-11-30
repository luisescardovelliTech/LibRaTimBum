package com.luistech.libratimbum.workers;

import android.app.Notification;
import android.content.Context;
import android.content.pm.ServiceInfo;
import android.os.Build;

import androidx.annotation.NonNull;
import androidx.core.app.NotificationCompat;
import androidx.work.BackoffPolicy;
import androidx.work.Data;
import androidx.work.ExistingWorkPolicy;
import androidx.work.ForegroundInfo;
import androidx.work.OneTimeWorkRequest;
import androidx.work.WorkManager;
import androidx.work.Worker;
import androidx.work.WorkerParameters;

import com.luistech.libratimbum.GatoApp;
import com.luistech.libratimbum.R;
import com.luistech.libratimbum.ai.embeddings.EmbeddingIndexer;
import com.luistech.libratimbum.ai.openrouter.ApiException;
import com.luistech.libratimbum.ai.rag.TextChunker;
import com.luistech.libratimbum.data.database.AppDatabase;
import com.luistech.libratimbum.data.database.dao.BookDao;
import com.luistech.libratimbum.data.database.entities.BookEntity;
import com.luistech.libratimbum.data.database.entities.ChunkEntity;
import com.luistech.libratimbum.data.pdf.PdfExtractor;
import com.luistech.libratimbum.data.settings.AppSettings;
import com.luistech.libratimbum.domain.model.ProcessingStatus;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

// Processa um livro: lê, divide, vetoriza
public class BookProcessingWorker extends Worker {
    public static final String CHANNEL_ID = "processamento_livros";
    private static final String KEY_BOOK_ID = "book_id";
    private static final int MAX_ATTEMPTS = 4;

    private final GatoApp app;
    private final AppDatabase db;
    private final BookDao books;
    private final AppSettings settings;

    public BookProcessingWorker(@NonNull Context context, @NonNull WorkerParameters params) {
        super(context, params);
        app = (GatoApp) context.getApplicationContext();
        db = app.db;
        books = db.bookDao();
        settings = app.settings;
    }

    public static void enqueue(Context context, long bookId, boolean replace) {
        OneTimeWorkRequest request = new OneTimeWorkRequest.Builder(BookProcessingWorker.class)
                .setInputData(new Data.Builder().putLong(KEY_BOOK_ID, bookId).build())
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
                .addTag("livros")
                .build();
        WorkManager.getInstance(context).enqueueUniqueWork(workName(bookId),
                replace ? ExistingWorkPolicy.REPLACE : ExistingWorkPolicy.KEEP, request);
    }

    public static void cancel(Context context, long bookId) {
        WorkManager.getInstance(context).cancelUniqueWork(workName(bookId));
    }

    private static String workName(long bookId) {
        return "livro-" + bookId;
    }

    @NonNull
    @Override
    public Result doWork() {
        long id = getInputData().getLong(KEY_BOOK_ID, -1);
        BookEntity book = books.get(id);
        if (book == null) return Result.success();
        goForeground(book);

        try {
            File pdf = book.filePath == null ? null : new File(book.filePath);
            if (pdf == null || !pdf.exists()) return fail(id, "O arquivo do livro não foi encontrado.");

            if (db.chunkDao().countForBook(id) == 0) {
                String error = extractAndChunk(book, pdf);
                if (error != null) return fail(id, error);
                book = books.get(id);
                if (book == null || isStopped()) return Result.success();
            }

            String model = settings.getEmbeddingModel();
            if (settings.getApiKey() == null || model == null) {
                return fail(id, "A busca por palavras já funciona. Para a busca por significado, preencha "
                        + "OPENROUTER_API_KEY e OPENROUTER_EMBEDDING_MODEL no arquivo .env, recompile e toque em Reprocessar.");
            }

            status(id, ProcessingStatus.EMBEDDING, 40, null);
            new EmbeddingIndexer(db, app.openRouter).indexBook(id, book.title, model, (done, total) ->
                    status(id, ProcessingStatus.EMBEDDING, 40 + (total == 0 ? 55 : 55 * done / total), null));
            if (isStopped()) return Result.success();

            status(id, ProcessingStatus.INDEXING, 96, null);
            describe(book);
            status(id, ProcessingStatus.PROCESSED, 100, null);
            return Result.success();
        } catch (ApiException e) {
            if (e.retryable && getRunAttemptCount() + 1 < MAX_ATTEMPTS) {
                status(id, ProcessingStatus.EMBEDDING, books.get(id) == null ? 0 : books.get(id).progress,
                        e.getMessage() + " Vou tentar de novo em instantes.");
                return Result.retry();
            }
            return fail(id, e.getMessage());
        } catch (Exception e) {
            return fail(id, "Falha inesperada ao processar o livro.");
        }
    }

    private String extractAndChunk(BookEntity book, File pdf) {
        long id = book.id;
        status(id, ProcessingStatus.EXTRACTING, 2, null);
        PdfExtractor extractor = new PdfExtractor();
        PdfExtractor.Result r;
        try {
            r = extractor.extract(pdf, (page, total) -> {
                if (page % 5 == 0 || page == total) {
                    status(id, ProcessingStatus.EXTRACTING, 2 + 28 * page / Math.max(1, total), null);
                }
            });
        } catch (PdfExtractor.PdfException e) {
            return e.getMessage();
        }

        book.pageCount = r.pageCount;
        if (r.title != null && r.title.length() > 2 && !r.title.toLowerCase().startsWith("microsoft word")) {
            book.title = r.title;
        }
        if (r.author != null) book.author = r.author;
        if (book.description == null && r.subject != null && r.subject.length() > 20) book.description = r.subject;
        if (book.coverPath == null) {
            File cover = app.books.coverFileFor(id);
            if (extractor.renderCover(pdf, cover)) book.coverPath = cover.getAbsolutePath();
        }
        book.updatedAt = System.currentTimeMillis();
        books.update(book);

        if (PdfExtractor.looksScanned(r)) {
            return "Este PDF parece digitalizado (só imagens), sem texto para ler. "
                    + "O reconhecimento de texto (OCR) ainda não está disponível.";
        }

        status(id, ProcessingStatus.CHUNKING, 32, null);
        List<TextChunker.Chunk> parts = new TextChunker(settings.getChunkSize(), settings.getChunkOverlap())
                .split(r.pages);
        long now = System.currentTimeMillis();
        List<ChunkEntity> rows = new ArrayList<>(parts.size());
        for (int i = 0; i < parts.size(); i++) {
            TextChunker.Chunk p = parts.get(i);
            ChunkEntity c = new ChunkEntity();
            c.bookId = id;
            c.chunkIndex = i;
            c.pageStart = p.pageStart;
            c.pageEnd = p.pageEnd;
            c.chapter = p.chapter;
            c.content = p.content;
            c.createdAt = now;
            rows.add(c);
        }
        db.runInTransaction(() -> {
            db.chunkDao().deleteForBook(id); // Apaga os trechos antigos
            db.chunkDao().insertAll(rows);
        });
        status(id, ProcessingStatus.CHUNKING, 38, null);
        return null;
    }

    // Gera a descrição do livro
    private void describe(BookEntity book) {
        String chatModel = settings.getChatModel();
        if (book.description != null || chatModel == null) return;
        try {
            String text = app.openRouter.chat(chatModel,
                    app.prompts.descriptionPrompt(book, db.chunkDao().firstChunks(book.id, 4)), 0.2, 220);
            BookEntity fresh = books.get(book.id);
            if (fresh != null && text != null && !text.trim().isEmpty()) {
                fresh.description = text.trim();
                fresh.updatedAt = System.currentTimeMillis();
                books.update(fresh);
            }
        } catch (ApiException ignored) {
            // Segue sem descrição
        }
    }

    private Result fail(long id, String message) {
        status(id, ProcessingStatus.FAILED, 0, message);
        return Result.failure();
    }

    private void status(long id, ProcessingStatus s, int progress, String error) {
        books.setStatus(id, s, progress, error, System.currentTimeMillis());
    }

    // Notificação de progresso
    private void goForeground(BookEntity book) {
        Notification n = new NotificationCompat.Builder(getApplicationContext(), CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_menu_book)
                .setContentTitle(getApplicationContext().getString(R.string.notif_processando))
                .setContentText(book.title)
                .setProgress(0, 0, true)
                .setOngoing(true)
                .setSilent(true)
                .build();
        int notificationId = (int) (1000 + book.id);
        ForegroundInfo info = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q
                ? new ForegroundInfo(notificationId, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
                : new ForegroundInfo(notificationId, n);
        try {
            setForegroundAsync(info).get();
        } catch (Exception ignored) {
            // Segue sem notificação
        }
    }
}
