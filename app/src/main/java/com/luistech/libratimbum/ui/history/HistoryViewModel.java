package com.luistech.libratimbum.ui.history;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.ViewModel;

import com.luistech.libratimbum.GatoApp;
import com.luistech.libratimbum.data.database.dao.ChatDao;

import java.util.List;

public class HistoryViewModel extends ViewModel {
    private final GatoApp app = GatoApp.get();
    private final LiveData<List<ChatDao.ConversationRow>> conversations = app.chats.observeConversations();

    public LiveData<List<ChatDao.ConversationRow>> conversations() {
        return conversations;
    }

    public void delete(long id) {
        app.io.execute(() -> app.chats.deleteConversation(id));
    }
}
