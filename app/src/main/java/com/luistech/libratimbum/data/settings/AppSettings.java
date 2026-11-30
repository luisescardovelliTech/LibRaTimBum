package com.luistech.libratimbum.data.settings;

import android.content.Context;
import android.content.SharedPreferences;

import com.luistech.libratimbum.BuildConfig;

import java.security.KeyStore;

// Configurações (chave e modelos vêm do .env)
public class AppSettings {
    private static final String PREFS = "configuracoes";
    private static final String INDEXED_MODEL = "modelo_embeddings_indexado";
    private static final String CHUNK_SIZE = "chunk_tamanho";
    private static final String CHUNK_OVERLAP = "chunk_sobreposicao";
    private static final String TOP_K = "top_k";
    // Dados da versão antiga
    private static final String[] LEGACY_KEYS = {"api_key_cifrada", "modelo_chat", "modelo_embeddings"};
    private static final String LEGACY_KEYSTORE_ALIAS = "gato_pintado_api_key";

    public static final int DEFAULT_CHUNK_SIZE = 1200;
    public static final int DEFAULT_CHUNK_OVERLAP = 200;
    public static final int DEFAULT_TOP_K = 6;

    private final SharedPreferences prefs;

    public AppSettings(Context context) {
        prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        removeLegacyOpenRouterConfig();
    }

    // Apaga a configuração antiga
    private void removeLegacyOpenRouterConfig() {
        SharedPreferences.Editor edit = prefs.edit();
        boolean found = false;
        for (String key : LEGACY_KEYS) {
            if (prefs.contains(key)) {
                edit.remove(key);
                found = true;
            }
        }
        if (!found) return;
        edit.apply();
        try {
            KeyStore ks = KeyStore.getInstance("AndroidKeyStore");
            ks.load(null);
            if (ks.containsAlias(LEGACY_KEYSTORE_ALIAS)) ks.deleteEntry(LEGACY_KEYSTORE_ALIAS);
        } catch (Exception ignored) {
            // Ignora se falhar
        }
    }

    // Chave do .env
    public String getApiKey() {
        return orNull(BuildConfig.OPENROUTER_API_KEY);
    }

    public String getChatModel() {
        return orNull(BuildConfig.OPENROUTER_CHAT_MODEL);
    }

    public String getEmbeddingModel() {
        return orNull(BuildConfig.OPENROUTER_EMBEDDING_MODEL);
    }

    // Diz se o modelo de embeddings mudou
    public boolean embeddingModelChanged() {
        String current = getEmbeddingModel();
        String previous = prefs.getString(INDEXED_MODEL, null);
        prefs.edit().putString(INDEXED_MODEL, current).apply();
        return current != null && !current.equals(previous);
    }

    public int getChunkSize() {
        return prefs.getInt(CHUNK_SIZE, DEFAULT_CHUNK_SIZE);
    }

    public int getChunkOverlap() {
        return prefs.getInt(CHUNK_OVERLAP, DEFAULT_CHUNK_OVERLAP);
    }

    public int getTopK() {
        return prefs.getInt(TOP_K, DEFAULT_TOP_K);
    }

    public void setSearchParams(int chunkSize, int overlap, int topK) {
        int size = clamp(chunkSize, 400, 4000);
        prefs.edit()
                .putInt(CHUNK_SIZE, size)
                .putInt(CHUNK_OVERLAP, clamp(overlap, 0, size / 2))
                .putInt(TOP_K, clamp(topK, 2, 12))
                .apply();
    }

    private static String orNull(String s) {
        return s == null || s.isEmpty() ? null : s;
    }

    private static int clamp(int v, int min, int max) {
        return Math.max(min, Math.min(max, v));
    }
}
