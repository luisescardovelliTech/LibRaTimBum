package com.luistech.libratimbum.ai.openrouter;

import retrofit2.Call;
import retrofit2.http.Body;
import retrofit2.http.POST;

// Endpoints da OpenRouter
public interface OpenRouterApi {

    @POST("chat/completions")
    Call<OpenRouterDtos.ChatResponse> chat(@Body OpenRouterDtos.ChatRequest body);

    @POST("embeddings")
    Call<OpenRouterDtos.EmbeddingResponse> embeddings(@Body OpenRouterDtos.EmbeddingRequest body);
}
