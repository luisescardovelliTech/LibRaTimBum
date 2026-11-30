package com.luistech.libratimbum.data.database.entities;

import androidx.annotation.NonNull;
import androidx.room.ColumnInfo;
import androidx.room.Entity;
import androidx.room.ForeignKey;
import androidx.room.Index;
import androidx.room.PrimaryKey;

@Entity(tableName = "messages",
        foreignKeys = @ForeignKey(entity = ConversationEntity.class, parentColumns = "id",
                childColumns = "conversation_id", onDelete = ForeignKey.CASCADE),
        indices = {@Index("conversation_id")})
public class MessageEntity {

    public static final String ROLE_USER = "user";
    public static final String ROLE_ASSISTANT = "assistant";

    @PrimaryKey(autoGenerate = true)
    public long id;

    @ColumnInfo(name = "conversation_id")
    public long conversationId;

    @NonNull
    public String role = ROLE_USER;

    @NonNull
    public String content = "";

    // Recomendações em JSON
    public String recommendations;

    @ColumnInfo(name = "created_at")
    public long createdAt;
}
