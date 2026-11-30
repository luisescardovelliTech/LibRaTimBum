package com.luistech.libratimbum.data.repository;

import android.content.ContentResolver;
import android.content.Context;
import android.database.Cursor;
import android.net.Uri;
import android.provider.OpenableColumns;

import androidx.lifecycle.LiveData;

import com.luistech.libratimbum.ai.retrieval.HybridRetriever;
import com.luistech.libratimbum.ai.retrieval.QueryTerms;
import com.luistech.libratimbum.data.database.AppDatabase;
import com.luistech.libratimbum.data.database.dao.ChunkDao;
import com.luistech.libratimbum.data.database.entities.BookEntity;
import com.luistech.libratimbum.data.settings.AppSettings;
import com.luistech.libratimbum.domain.model.ProcessingStatus;
import com.luistech.libratimbum.utils.TextNormalizer;
import com.luistech.libratimbum.workers.BookProcessingWorker;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.List;

// Importa, busca e apaga livros
public class BookRepository {
    public static final long MAX_FILE_SIZE = 300L * 1024 * 1024;

    public static class ImportException extends Exception {
        public ImportException(String message) {
            super(message);
        }
    }

    public static class SearchHit {
        public final String pageLabel;
        public final String snippet;

        SearchHit(String pageLabel, String snippet) {
            this.pageLabel = pageLabel;
            this.snippet = snippet;
        }
    }

    private final Context context;
    private final AppDatabase db;
    private final AppSettings settings;
    private final HybridRetriever retriever;

    public BookRepository(Context context, AppDatabase db, AppSettings settings, HybridRetriever retriever) {
        this.context = context.getApplicationContext();
        this.db = db;
        this.settings = settings;
        this.retriever = retriever;
    }

    public LiveData<List<BookEntity>> observeBooks() {
        return db.bookDao().observeAll();
    }

    public LiveData<BookEntity> observeBook(long id) {
        return db.bookDao().observe(id);
    }

    public List<BookEntity> getAll() {
        return db.bookDao().getAll();
    }

    public BookEntity get(long id) {
        return db.bookDao().get(id);
    }

    // Copia o PDF e agenda o processamento
    public BookEntity importBook(Uri uri) throws ImportException {
        ContentResolver resolver = context.getContentResolver();
        String name = "livro.pdf";
        long size = -1;
        try (Cursor c = resolver.query(uri, new String[]{OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE},
                null, null, null)) {
            if (c != null && c.moveToFirst()) {
                if (!c.isNull(0)) name = c.getString(0);
                if (!c.isNull(1)) size = c.getLong(1);
            }
        } catch (SecurityException e) {
            throw new ImportException("Sem permissão para ler o arquivo escolhido.");
        }
        if (size > MAX_FILE_SIZE) {
            throw new ImportException(name + " tem mais de 300 MB, grande demais para importar.");
        }

        long now = System.currentTimeMillis();
        BookEntity book = new BookEntity();
        book.title = name.replaceAll("(?i)\\.pdf$", "").trim();
        if (book.title.isEmpty()) book.title = "Livro sem título";
        book.fileName = name;
        book.fileSize = Math.max(size, 0);
        book.processingStatus = ProcessingStatus.PENDING;
        book.createdAt = now;
        book.updatedAt = now;
        book.id = db.bookDao().insert(book);

        File dest = new File(booksDir(), book.id + ".pdf");
        try (InputStream in = resolver.openInputStream(uri); OutputStream out = new FileOutputStream(dest)) {
            if (in == null) throw new IOException("sem conteúdo");
            byte[] head = new byte[5];
            int read = readFully(in, head);
            if (read < 5 || !new String(head, 0, 5, "US-ASCII").equals("%PDF-")) {
                throw new ImportException(name + " não parece ser um arquivo PDF.");
            }
            out.write(head, 0, read);
            byte[] buf = new byte[64 * 1024];
            long total = read;
            int n;
            while ((n = in.read(buf)) != -1) {
                total += n;
                if (total > MAX_FILE_SIZE) throw new ImportException(name + " tem mais de 300 MB.");
                out.write(buf, 0, n);
            }
            book.fileSize = total;
        } catch (ImportException e) {
            removeBook(book.id, dest);
            throw e;
        } catch (IOException | SecurityException e) {
            removeBook(book.id, dest);
            throw new ImportException("Não consegui copiar " + name + ".");
        }
        book.filePath = dest.getAbsolutePath();
        db.bookDao().update(book);
        BookProcessingWorker.enqueue(context, book.id, false);
        return book;
    }

    // Processa o livro de novo
    public void reprocess(long id) {
        db.chunkDao().deleteForBook(id);
        db.bookDao().setStatus(id, ProcessingStatus.PENDING, 0, null, System.currentTimeMillis());
        BookProcessingWorker.enqueue(context, id, true);
    }

    // Reindexa todos os livros
    public void reindexAll() {
        long now = System.currentTimeMillis();
        for (BookEntity b : db.bookDao().getAll()) {
            db.bookDao().setStatus(b.id, ProcessingStatus.PENDING, 0, null, now);
            BookProcessingWorker.enqueue(context, b.id, true);
        }
    }

    // Continua o que parou
    public void resumeUnfinished() {
        for (BookEntity b : db.bookDao().getUnfinished()) BookProcessingWorker.enqueue(context, b.id, false);
    }

    public void delete(long id) {
        BookProcessingWorker.cancel(context, id);
        BookEntity b = db.bookDao().get(id);
        if (b == null) return;
        deleteFile(b.filePath);
        deleteFile(b.coverPath);
        db.bookDao().delete(id); // Apaga trechos e citações junto
    }

    public void deleteAll() {
        for (BookEntity b : db.bookDao().getAll()) {
            BookProcessingWorker.cancel(context, b.id);
            deleteFile(b.filePath);
            deleteFile(b.coverPath);
        }
        db.bookDao().deleteAll();
    }

    // Total de trechos e trechos com vetor
    public int[] indexStats(long id) {
        String model = settings.getEmbeddingModel();
        int chunks = db.chunkDao().countForBook(id);
        int embedded = model == null ? 0 : db.chunkDao().countEmbedded(id, model);
        return new int[]{chunks, embedded};
    }

    // Busca palavras dentro do livro
    public List<SearchHit> searchInBook(long bookId, String query) {
        List<String> terms = QueryTerms.terms(query);
        List<SearchHit> out = new ArrayList<>();
        for (ChunkDao.ChunkHit h : retriever.keywordHits(terms, bookId, 20)) {
            String label = h.pageStart == h.pageEnd ? "Página " + h.pageStart
                    : "Páginas " + h.pageStart + "–" + h.pageEnd;
            out.add(new SearchHit(label, snippet(h.content, terms)));
        }
        return out;
    }

    public File coverFileFor(long id) {
        return new File(booksDir(), id + "_capa.jpg");
    }

    static String snippet(String content, List<String> terms) {
        String folded = TextNormalizer.fold(content);
        int at = -1;
        for (String t : terms) {
            int i = folded.indexOf(t.length() >= 5 ? t.substring(0, t.length() - 2) : t);
            if (i >= 0 && (at < 0 || i < at)) at = i;
        }
        if (at < 0) at = 0;
        int start = Math.max(0, at - 80);
        int end = Math.min(content.length(), at + 160);
        return (start > 0 ? "…" : "") + content.substring(start, end).trim() + (end < content.length() ? "…" : "");
    }

    private File booksDir() {
        File dir = new File(context.getFilesDir(), "books");
        if (!dir.exists()) dir.mkdirs();
        return dir;
    }

    private void removeBook(long id, File file) {
        file.delete();
        db.bookDao().delete(id);
    }

    private static void deleteFile(String path) {
        if (path != null) new File(path).delete();
    }

    private static int readFully(InputStream in, byte[] buf) throws IOException {
        int off = 0;
        while (off < buf.length) {
            int n = in.read(buf, off, buf.length - off);
            if (n == -1) break;
            off += n;
        }
        return off;
    }
}
