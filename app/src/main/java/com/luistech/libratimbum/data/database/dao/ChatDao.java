package com.luistech.libratimbum.data.database.dao;

import androidx.lifecycle.LiveData;
import androidx.room.ColumnInfo;
import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.Query;
import androidx.room.Transaction;

import com.luistech.libratimbum.data.database.entities.ConversationEntity;
import com.luistech.libratimbum.data.database.entities.MessageEntity;
import com.luistech.libratimbum.data.database.entities.MessageSourceEntity;

import java.util.List;

@Dao
public abstract class ChatDao {

    public static class ConversationRow {
        public long id;
        public String title;
        @ColumnInfo(name = "scope_type")
        public String scopeType;
        @ColumnInfo(name = "selected_book_id")
        public Long selectedBookId;
        @ColumnInfo(name = "created_at")
        public long createdAt;
        @ColumnInfo(name = "updated_at")
        public long updatedAt;
        @ColumnInfo(name = "book_title")
        public String bookTitle;
    }

    // Citação pronta para a tela
    public static class SourceRow {
        @ColumnInfo(name = "message_id")
        public long messageId;
        @ColumnInfo(name = "source_identifier")
        public String sourceIdentifier;
        @ColumnInfo(name = "book_id")
        public long bookId;
        @ColumnInfo(name = "page_start")
        public int pageStart;
        @ColumnInfo(name = "page_end")
        public int pageEnd;
        @ColumnInfo(name = "book_title")
        public String bookTitle;
    }

    @Insert
    public abstract long insertConversation(ConversationEntity conversation);

    @Insert
    public abstract long insertMessage(MessageEntity message);

    @Insert
    public abstract void insertSources(List<MessageSourceEntity> sources);

    @Query("SELECT * FROM conversations WHERE id = :id")
    public abstract ConversationEntity getConversation(long id);

    @Query("SELECT c.id, c.title, c.scope_type, c.selected_book_id, c.created_at, c.updated_at, "
            + "b.title AS book_title FROM conversations c LEFT JOIN books b ON b.id = c.selected_book_id "
            + "ORDER BY c.updated_at DESC")
    public abstract LiveData<List<ConversationRow>> observeConversations();

    @Query("UPDATE conversations SET scope_type = :scopeType, selected_book_id = :bookId, "
            + "updated_at = :now WHERE id = :id")
    public abstract void updateScope(long id, String scopeType, Long bookId, long now);

    @Query("UPDATE conversations SET updated_at = :now WHERE id = :id")
    public abstract void touch(long id, long now);

    @Query("DELETE FROM conversations WHERE id = :id")
    public abstract void deleteConversation(long id);

    @Query("DELETE FROM conversations")
    public abstract void deleteAllConversations();

    @Query("SELECT * FROM messages WHERE conversation_id = :conversationId ORDER BY created_at, id")
    public abstract LiveData<List<MessageEntity>> observeMessages(long conversationId);

    @Query("SELECT * FROM (SELECT * FROM messages WHERE conversation_id = :conversationId "
            + "ORDER BY created_at DESC, id DESC LIMIT :limit) ORDER BY created_at, id")
    public abstract List<MessageEntity> recentMessages(long conversationId, int limit);

    @Query("SELECT s.message_id, s.source_identifier, s.book_id, s.page_start, s.page_end, "
            + "b.title AS book_title FROM message_sources s "
            + "JOIN messages m ON m.id = s.message_id JOIN books b ON b.id = s.book_id "
            + "WHERE m.conversation_id = :conversationId ORDER BY s.id")
    public abstract LiveData<List<SourceRow>> observeSources(long conversationId);

    @Query("SELECT * FROM conversations")
    public abstract List<ConversationEntity> allConversations();

    @Query("SELECT * FROM messages WHERE conversation_id = :conversationId ORDER BY created_at, id")
    public abstract List<MessageEntity> messagesOf(long conversationId);

    @Query("SELECT s.message_id, s.source_identifier, s.book_id, s.page_start, s.page_end, "
            + "b.title AS book_title FROM message_sources s "
            + "JOIN messages m ON m.id = s.message_id JOIN books b ON b.id = s.book_id "
            + "WHERE m.conversation_id = :conversationId ORDER BY s.id")
    public abstract List<SourceRow> sourcesOf(long conversationId);

    // Salva pergunta e resposta juntas
    @Transaction
    public long saveExchange(long conversationId, String scopeType, Long scopeBookId,
                             MessageEntity question, MessageEntity answer,
                             List<MessageSourceEntity> sources) {
        long now = answer.createdAt;
        if (conversationId <= 0) {
            ConversationEntity c = new ConversationEntity();
            c.title = titleFrom(question.content);
            c.scopeType = scopeType;
            c.selectedBookId = scopeBookId;
            c.createdAt = question.createdAt;
            c.updatedAt = now;
            conversationId = insertConversation(c);
        } else {
            updateScope(conversationId, scopeType, scopeBookId, now);
        }
        question.conversationId = conversationId;
        answer.conversationId = conversationId;
        insertMessage(question);
        long answerId = insertMessage(answer);
        for (MessageSourceEntity s : sources) s.messageId = answerId;
        if (!sources.isEmpty()) insertSources(sources);
        return conversationId;
    }

    static String titleFrom(String question) {
        String t = question.trim().replaceAll("\\s+", " ");
        return t.length() <= 60 ? t : t.substring(0, 57).trim() + "…";
    }
}
