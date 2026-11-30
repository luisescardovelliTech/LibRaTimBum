package com.luistech.libratimbum.ai.openrouter;

import java.util.List;

// Formatos de envio e resposta da OpenRouter
public final class OpenRouterDtos {
    private OpenRouterDtos() {
    }

    public static class Message {
        public String role;
        public String content;

        public Message(String role, String content) {
            this.role = role;
            this.content = content;
        }
    }

    public static class ChatRequest {
        public String model;
        public List<Message> messages;
        public Double temperature;
        public Integer max_tokens;
    }

    public static class ChatResponse {
        public List<Choice> choices;
        public ApiError error;
    }

    public static class Choice {
        public Message message;
        public String finish_reason;
        public ApiError error;
    }

    public static class ApiError {
        public String message;
    }

    public static class ErrorBody {
        public ApiError error;
    }

    public static class EmbeddingRequest {
        public String model;
        public List<String> input;
        public String encoding_format = "float";
    }

    public static class EmbeddingResponse {
        public List<EmbeddingData> data;
        public ApiError error;
    }

    public static class EmbeddingData {
        public float[] embedding;
        public Integer index;
    }
}
