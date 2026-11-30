package com.luistech.libratimbum.data.database.entities;

import androidx.annotation.NonNull;
import androidx.room.ColumnInfo;
import androidx.room.Entity;
import androidx.room.ForeignKey;
import androidx.room.Index;
import androidx.room.PrimaryKey;

// Trecho do livro com seu embedding
@Entity(tableName = "book_chunks",
        foreignKeys = @ForeignKey(entity = BookEntity.class, parentColumns = "id",
                childColumns = "book_id", onDelete = ForeignKey.CASCADE),
        indices = {@Index("book_id"), @Index({"book_id", "embedding_model"})})
public class ChunkEntity {

    @PrimaryKey(autoGenerate = true)
    public long id;

    @ColumnInfo(name = "book_id")
    public long bookId;

    @ColumnInfo(name = "chunk_index")
    public int chunkIndex;

    @ColumnInfo(name = "page_start")
    public int pageStart;

    @ColumnInfo(name = "page_end")
    public int pageEnd;

    public String chapter;

    @NonNull
    public String content = "";

    public byte[] embedding;

    @ColumnInfo(name = "embedding_model")
    public String embeddingModel;

    @ColumnInfo(name = "embedding_dimension")
    public int embeddingDimension;

    @ColumnInfo(name = "embedded_at")
    public long embeddedAt;

    @ColumnInfo(name = "created_at")
    public long createdAt;
}
