package com.luistech.libratimbum.data.repository;

import androidx.lifecycle.LiveData;

import com.luistech.libratimbum.data.cloud.CloudSync;
import com.luistech.libratimbum.data.database.AppDatabase;
import com.luistech.libratimbum.data.database.dao.ChatDao;
import com.luistech.libratimbum.data.database.entities.ConversationEntity;
import com.luistech.libratimbum.data.database.entities.MessageEntity;
import com.luistech.libratimbum.data.database.entities.MessageSourceEntity;

import java.util.List;

// Conversas, mensagens e citações
public class ChatRepository {
    private final ChatDao dao;
    private final CloudSync cloud;

    public ChatRepository(AppDatabase db, CloudSync cloud) {
        this.dao = db.chatDao();
        this.cloud = cloud;
    }

    public LiveData<List<ChatDao.ConversationRow>> observeConversations() {
        return dao.observeConversations();
    }

    public LiveData<List<MessageEntity>> observeMessages(long conversationId) {
        return dao.observeMessages(conversationId);
    }

    public LiveData<List<ChatDao.SourceRow>> observeSources(long conversationId) {
        return dao.observeSources(conversationId);
    }

    public ConversationEntity getConversation(long id) {
        return dao.getConversation(id);
    }

    public List<MessageEntity> recentMessages(long conversationId, int limit) {
        return conversationId <= 0 ? java.util.Collections.<MessageEntity>emptyList()
                : dao.recentMessages(conversationId, limit);
    }

    public void updateScope(long conversationId, Long bookId) {
        dao.updateScope(conversationId, scopeOf(bookId), bookId, System.currentTimeMillis());
        cloud.pushConversation(conversationId);
    }

    public long saveExchange(long conversationId, Long scopeBookId, MessageEntity question,
                             MessageEntity answer, List<MessageSourceEntity> sources) {
        long id = dao.saveExchange(conversationId, scopeOf(scopeBookId), scopeBookId, question, answer, sources);
        cloud.pushConversation(id);
        return id;
    }

    public void deleteConversation(long id) {
        dao.deleteConversation(id);
        cloud.deleteConversation(id);
    }

    public void deleteAll() {
        cloud.deleteAllConversations();
        dao.deleteAllConversations();
    }

    private static String scopeOf(Long bookId) {
        return bookId == null ? ConversationEntity.SCOPE_LIBRARY : ConversationEntity.SCOPE_BOOK;
    }
}
