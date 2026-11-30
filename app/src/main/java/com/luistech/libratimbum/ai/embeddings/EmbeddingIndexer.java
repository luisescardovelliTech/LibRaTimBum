package com.luistech.libratimbum.ai.embeddings;

import com.luistech.libratimbum.ai.openrouter.ApiException;
import com.luistech.libratimbum.ai.openrouter.OpenRouterClient;
import com.luistech.libratimbum.data.database.AppDatabase;
import com.luistech.libratimbum.data.database.dao.ChunkDao;
import com.luistech.libratimbum.data.database.entities.ChunkEntity;

import java.util.ArrayList;
import java.util.List;

// Gera os embeddings que faltam, em lotes
public class EmbeddingIndexer {
    public static final int BATCH_SIZE = 32;

    public interface Progress {
        void onProgress(int done, int total);
    }

    private final AppDatabase db;
    private final OpenRouterClient client;

    public EmbeddingIndexer(AppDatabase db, OpenRouterClient client) {
        this.db = db;
        this.client = client;
    }

    public void indexBook(long bookId, String bookTitle, String model, Progress progress) throws ApiException {
        ChunkDao dao = db.chunkDao();
        int total = dao.countForBook(bookId);
        int maxRounds = total / BATCH_SIZE + 2;
        for (int round = 0; round < maxRounds; round++) {
            List<ChunkEntity> pending = dao.pendingEmbedding(bookId, model, BATCH_SIZE);
            if (pending.isEmpty()) return;
            List<String> inputs = new ArrayList<>(pending.size());
            for (ChunkEntity c : pending) inputs.add(embeddingText(bookTitle, c));
            List<float[]> vectors = client.embed(model, inputs);
            long now = System.currentTimeMillis();
            db.runInTransaction(() -> {
                for (int i = 0; i < pending.size(); i++) {
                    float[] v = vectors.get(i);
                    dao.setEmbedding(pending.get(i).id, EmbeddingCodec.toBytes(v), model, v.length, now);
                }
            });
            progress.onProgress(dao.countEmbedded(bookId, model), total);
        }
    }

    // Junta título e capítulo ao texto
    static String embeddingText(String bookTitle, ChunkEntity c) {
        StringBuilder sb = new StringBuilder();
        sb.append(bookTitle);
        if (c.chapter != null) sb.append(" — ").append(c.chapter);
        return sb.append('\n').append(c.content).toString();
    }
}
