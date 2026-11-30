package com.luistech.libratimbum.domain.model;

// Livro recomendado pelo Gato
public class Recommendation {
    public long bookId;
    public String reason;

    public Recommendation() {
    }

    public Recommendation(long bookId, String reason) {
        this.bookId = bookId;
        this.reason = reason;
    }
}
