package com.luistech.libratimbum.ai.retrieval;

import android.database.sqlite.SQLiteException;
import android.util.Log;

import com.luistech.libratimbum.ai.embeddings.EmbeddingCodec;
import com.luistech.libratimbum.ai.openrouter.ApiException;
import com.luistech.libratimbum.ai.openrouter.OpenRouterClient;
import com.luistech.libratimbum.data.database.dao.BookDao;
import com.luistech.libratimbum.data.database.dao.ChunkDao;
import com.luistech.libratimbum.data.database.entities.BookEntity;
import com.luistech.libratimbum.data.settings.AppSettings;
import com.luistech.libratimbum.domain.model.RetrievedChunk;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;

// Busca por significado + busca por palavras
public class HybridRetriever {
    private static final int CANDIDATES = 24;

    private final ChunkDao chunkDao;
    private final BookDao bookDao;
    private final OpenRouterClient client;
    private final AppSettings settings;

    public HybridRetriever(ChunkDao chunkDao, BookDao bookDao, OpenRouterClient client, AppSettings settings) {
        this.chunkDao = chunkDao;
        this.bookDao = bookDao;
        this.client = client;
        this.settings = settings;
    }

    public List<RetrievedChunk> retrieve(String query, Long bookId, int topK) throws ApiException {
        List<String> terms = QueryTerms.terms(query);
        List<List<Long>> rankings = new ArrayList<>();
        rankings.add(keywordRanking(terms, bookId));
        try {
            rankings.add(vectorRanking(query, bookId));
        } catch (ApiException e) {
            // Sem embeddings: usa só a busca por palavras
            Log.w("GatoRAG", "Busca semântica indisponível (" + e.httpCode + "): " + e.getMessage());
        }

        Map<Long, Double> fused = QueryTerms.fuse(rankings);
        if (fused.isEmpty()) return Collections.emptyList();
        List<Long> ids = new ArrayList<>(fused.keySet());
        Collections.sort(ids, (a, b) -> Double.compare(fused.get(b), fused.get(a)));
        if (ids.size() > topK) ids = new ArrayList<>(ids.subList(0, topK));

        Map<Long, ChunkDao.ChunkHit> hits = new HashMap<>();
        List<Long> bookIds = new ArrayList<>();
        for (ChunkDao.ChunkHit h : chunkDao.getByIds(ids)) {
            hits.put(h.id, h);
            if (!bookIds.contains(h.bookId)) bookIds.add(h.bookId);
        }
        Map<Long, BookEntity> books = new HashMap<>();
        for (BookEntity b : bookDao.getByIds(bookIds)) books.put(b.id, b);

        List<RetrievedChunk> out = new ArrayList<>();
        for (Long id : ids) {
            ChunkDao.ChunkHit h = hits.get(id);
            BookEntity b = h == null ? null : books.get(h.bookId);
            if (b == null) continue;
            out.add(new RetrievedChunk(h.id, b.id, b.title, b.author, h.pageStart, h.pageEnd,
                    h.chapter, h.content, fused.get(id)));
        }
        return out;
    }

    // Busca por palavras
    public List<ChunkDao.ChunkHit> keywordHits(List<String> terms, Long bookId, int limit) {
        String fts = QueryTerms.ftsQuery(terms);
        if (fts == null) return new ArrayList<>();
        List<ChunkDao.ChunkHit> hits;
        try {
            hits = bookId == null ? chunkDao.searchAll(fts, limit * 3) : chunkDao.searchInBook(fts, bookId, limit * 3);
        } catch (SQLiteException e) {
            return new ArrayList<>();
        }
        Map<Long, Double> score = new HashMap<>();
        for (ChunkDao.ChunkHit h : hits) score.put(h.id, QueryTerms.keywordScore(h.content, terms));
        List<ChunkDao.ChunkHit> sorted = new ArrayList<>(hits);
        Collections.sort(sorted, (a, b) -> Double.compare(score.get(b.id), score.get(a.id)));
        return sorted.size() > limit ? new ArrayList<>(sorted.subList(0, limit)) : sorted;
    }

    private List<Long> keywordRanking(List<String> terms, Long bookId) {
        List<Long> ids = new ArrayList<>();
        for (ChunkDao.ChunkHit h : keywordHits(terms, bookId, CANDIDATES)) ids.add(h.id);
        return ids;
    }

    // Compara a pergunta com todos os vetores
    private List<Long> vectorRanking(String query, Long bookId) throws ApiException {
        String model = settings.getEmbeddingModel();
        if (model == null || settings.getApiKey() == null || chunkDao.countEmbeddedAll(model) == 0) {
            return new ArrayList<>();
        }
        float[] q = client.embed(model, Collections.singletonList(query)).get(0);
        List<Long> scope = bookId == null ? chunkDao.booksWithChunks() : Collections.singletonList(bookId);

        PriorityQueue<double[]> best = new PriorityQueue<>(CANDIDATES + 1, (a, b) -> Double.compare(a[1], b[1]));
        for (Long id : scope) {
            for (ChunkDao.VectorRow row : chunkDao.vectors(id, model, q.length)) {
                double sim = EmbeddingCodec.cosine(q, EmbeddingCodec.toFloats(row.embedding));
                best.add(new double[]{row.id, sim});
                if (best.size() > CANDIDATES) best.poll();
            }
        }
        List<double[]> sorted = new ArrayList<>(best);
        Collections.sort(sorted, (a, b) -> Double.compare(b[1], a[1]));
        List<Long> ids = new ArrayList<>();
        for (double[] s : sorted) ids.add((long) s[0]);
        return ids;
    }
}
