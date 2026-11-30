package com.luistech.libratimbum.ai.openrouter;

// Erro da OpenRouter com mensagem para o usuário
public class ApiException extends Exception {
    public final int httpCode;
    public final boolean retryable;

    public ApiException(int httpCode, String userMessage, boolean retryable) {
        super(userMessage);
        this.httpCode = httpCode;
        this.retryable = retryable;
    }
}
