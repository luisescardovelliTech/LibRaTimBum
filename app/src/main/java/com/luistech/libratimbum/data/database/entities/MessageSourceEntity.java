package com.luistech.libratimbum.data.database.entities;

import androidx.annotation.NonNull;
import androidx.room.ColumnInfo;
import androidx.room.Entity;
import androidx.room.ForeignKey;
import androidx.room.Index;
import androidx.room.PrimaryKey;

// Fonte usada na resposta
@Entity(tableName = "message_sources",
        foreignKeys = {
                @ForeignKey(entity = MessageEntity.class, parentColumns = "id",
                        childColumns = "message_id", onDelete = ForeignKey.CASCADE),
                @ForeignKey(entity = ChunkEntity.class, parentColumns = "id",
                        childColumns = "chunk_id", onDelete = ForeignKey.SET_NULL),
                @ForeignKey(entity = BookEntity.class, parentColumns = "id",
                        childColumns = "book_id", onDelete = ForeignKey.CASCADE)},
        indices = {@Index("message_id"), @Index("chunk_id"), @Index("book_id")})
public class MessageSourceEntity {

    @PrimaryKey(autoGenerate = true)
    public long id;

    @ColumnInfo(name = "message_id")
    public long messageId;

    @ColumnInfo(name = "chunk_id")
    public Long chunkId;

    @ColumnInfo(name = "book_id")
    public long bookId;

    @ColumnInfo(name = "page_start")
    public int pageStart;

    @ColumnInfo(name = "page_end")
    public int pageEnd;

    @NonNull
    @ColumnInfo(name = "source_identifier")
    public String sourceIdentifier = "";
}
