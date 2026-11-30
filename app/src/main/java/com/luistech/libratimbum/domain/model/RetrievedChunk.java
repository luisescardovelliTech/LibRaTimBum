package com.luistech.libratimbum.domain.model;

// Trecho encontrado na busca
public class RetrievedChunk {
    public final long chunkId;
    public final long bookId;
    public final String bookTitle;
    public final String bookAuthor;
    public final int pageStart;
    public final int pageEnd;
    public final String chapter;
    public final String content;
    public final double score;

    public RetrievedChunk(long chunkId, long bookId, String bookTitle, String bookAuthor,
                          int pageStart, int pageEnd, String chapter, String content, double score) {
        this.chunkId = chunkId;
        this.bookId = bookId;
        this.bookTitle = bookTitle;
        this.bookAuthor = bookAuthor;
        this.pageStart = pageStart;
        this.pageEnd = pageEnd;
        this.chapter = chapter;
        this.content = content;
        this.score = score;
    }

    public String pageLabel() {
        return pageStart == pageEnd ? "página " + pageStart : "páginas " + pageStart + "–" + pageEnd;
    }
}
