package com.luistech.libratimbum;

import android.app.Application;
import android.app.NotificationChannel;
import android.app.NotificationManager;

import androidx.annotation.NonNull;
import androidx.room.Room;
import androidx.work.Configuration;

import com.luistech.libratimbum.ai.openrouter.OpenRouterClient;
import com.luistech.libratimbum.ai.prompts.PromptBuilder;
import com.luistech.libratimbum.ai.retrieval.HybridRetriever;
import com.luistech.libratimbum.data.cloud.CloudSync;
import com.luistech.libratimbum.data.database.AppDatabase;
import com.luistech.libratimbum.data.repository.BookRepository;
import com.luistech.libratimbum.data.repository.ChatRepository;
import com.luistech.libratimbum.data.settings.AppSettings;
import com.luistech.libratimbum.domain.usecase.AskGatoUseCase;
import com.luistech.libratimbum.workers.BookProcessingWorker;
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

// Cria e guarda as dependências do app
public class GatoApp extends Application implements Configuration.Provider {
    private static GatoApp instance;

    public AppDatabase db;
    public AppSettings settings;
    public OpenRouterClient openRouter;
    public HybridRetriever retriever;
    public PromptBuilder prompts;
    public BookRepository books;
    public ChatRepository chats;
    public CloudSync cloud;
    public AskGatoUseCase askGato;
    // Threads para banco, rede e busca
    public final ExecutorService io = Executors.newFixedThreadPool(3);

    public static GatoApp get() {
        return instance;
    }

    @Override
    public void onCreate() {
        super.onCreate();
        instance = this;
        PDFBoxResourceLoader.init(this);
        createNotificationChannel();

        db = Room.databaseBuilder(this, AppDatabase.class, AppDatabase.NAME).build();
        settings = new AppSettings(this);
        openRouter = new OpenRouterClient(settings);
        retriever = new HybridRetriever(db.chunkDao(), db.bookDao(), openRouter, settings);
        prompts = new PromptBuilder(this);
        books = new BookRepository(this, db, settings, retriever);
        cloud = new CloudSync(this, db, io);
        chats = new ChatRepository(db, cloud);
        askGato = new AskGatoUseCase(settings, retriever, prompts, openRouter, books, chats);

        cloud.watchBooks(books.observeBooks());
        io.execute(() -> {
            // Modelo trocado: reindexa tudo
            if (settings.embeddingModelChanged()) books.reindexAll();
            else books.resumeUnfinished();
        });
    }

    @NonNull
    @Override
    public Configuration getWorkManagerConfiguration() {
        return new Configuration.Builder().build();
    }

    private void createNotificationChannel() {
        NotificationChannel channel = new NotificationChannel(BookProcessingWorker.CHANNEL_ID,
                getString(R.string.notif_canal), NotificationManager.IMPORTANCE_LOW);
        channel.setDescription(getString(R.string.notif_canal_desc));
        getSystemService(NotificationManager.class).createNotificationChannel(channel);
    }
}
