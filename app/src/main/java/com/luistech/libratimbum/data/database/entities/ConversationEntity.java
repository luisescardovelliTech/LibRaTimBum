package com.luistech.libratimbum.data.database.entities;

import androidx.annotation.NonNull;
import androidx.room.ColumnInfo;
import androidx.room.Entity;
import androidx.room.ForeignKey;
import androidx.room.Index;
import androidx.room.PrimaryKey;

@Entity(tableName = "conversations",
        foreignKeys = @ForeignKey(entity = BookEntity.class, parentColumns = "id",
                childColumns = "selected_book_id", onDelete = ForeignKey.SET_NULL),
        indices = {@Index("selected_book_id"), @Index("updated_at")})
public class ConversationEntity {

    public static final String SCOPE_LIBRARY = "LIBRARY";
    public static final String SCOPE_BOOK = "BOOK";

    @PrimaryKey(autoGenerate = true)
    public long id;

    @NonNull
    public String title = "";

    @NonNull
    @ColumnInfo(name = "scope_type")
    public String scopeType = SCOPE_LIBRARY;

    @ColumnInfo(name = "selected_book_id")
    public Long selectedBookId;

    @ColumnInfo(name = "created_at")
    public long createdAt;

    @ColumnInfo(name = "updated_at")
    public long updatedAt;
}
