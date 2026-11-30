package com.luistech.libratimbum.domain.model;

// Etapas do processamento de um livro
public enum ProcessingStatus {
    PENDING,
    EXTRACTING,
    CHUNKING,
    EMBEDDING,
    INDEXING,
    PROCESSED,
    FAILED;

    public boolean isWorking() {
        return this != PROCESSED && this != FAILED;
    }
}
