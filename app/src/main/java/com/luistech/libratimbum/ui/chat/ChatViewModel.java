package com.luistech.libratimbum.ui.chat;

import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MediatorLiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import com.luistech.libratimbum.GatoApp;
import com.luistech.libratimbum.R;
import com.luistech.libratimbum.ai.openrouter.ApiException;
import com.luistech.libratimbum.data.database.dao.ChatDao;
import com.luistech.libratimbum.data.database.entities.BookEntity;
import com.luistech.libratimbum.data.database.entities.ConversationEntity;
import com.luistech.libratimbum.data.database.entities.MessageEntity;
import com.luistech.libratimbum.domain.model.Recommendation;
import com.luistech.libratimbum.domain.usecase.AskGatoUseCase;

import java.lang.reflect.Type;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class ChatViewModel extends ViewModel {

    public static class ChatError {
        public final String message;
        public final String question;

        ChatError(String message, String question) {
            this.message = message;
            this.question = question;
        }
    }

    private static final Type REC_LIST = new TypeToken<List<Recommendation>>() {
    }.getType();

    private final GatoApp app = GatoApp.get();
    private final Handler main = new Handler(Looper.getMainLooper());
    private final Gson gson = new Gson();

    private final LiveData<List<BookEntity>> books = app.books.observeBooks();
    private final MutableLiveData<Long> scope = new MutableLiveData<>();
    private final MutableLiveData<String> status = new MutableLiveData<>();
    private final MutableLiveData<ChatError> error = new MutableLiveData<>();
    private final MediatorLiveData<List<ChatItem>> items = new MediatorLiveData<>();

    private LiveData<List<MessageEntity>> messages;
    private LiveData<List<ChatDao.SourceRow>> sources;
    private long conversationId;
    private boolean initialized;
    private boolean busy;
    private String pendingQuestion;
    private long pendingSince;

    public LiveData<List<ChatItem>> items() {
        return items;
    }

    public LiveData<List<BookEntity>> books() {
        return books;
    }

    public LiveData<Long> scope() {
        return scope;
    }

    public LiveData<String> status() {
        return status;
    }

    public LiveData<ChatError> error() {
        return error;
    }

    public void consumeError() {
        error.setValue(null);
    }

    public void init(long conversation, Long bookId) {
        if (initialized) return;
        initialized = true;
        items.addSource(books, b -> rebuild());
        items.addSource(scope, s -> rebuild());
        if (conversation > 0) {
            app.io.execute(() -> {
                ConversationEntity c = app.chats.getConversation(conversation);
                main.post(() -> {
                    if (c == null) {
                        scope.setValue(bookId);
                        return;
                    }
                    scope.setValue(c.selectedBookId);
                    bind(c.id);
                });
            });
        } else {
            scope.setValue(bookId);
        }
    }

    public void setScope(Long bookId) {
        scope.setValue(bookId);
        long id = conversationId;
        if (id > 0) app.io.execute(() -> app.chats.updateScope(id, bookId));
    }

    public boolean isBusy() {
        return busy;
    }

    public void send(String text) {
        String question = text == null ? "" : text.trim();
        if (busy || question.isEmpty()) return;
        busy = true;
        pendingQuestion = question;
        pendingSince = System.currentTimeMillis();
        status.setValue(app.getString(R.string.chat_pensando));
        rebuild();

        long convId = conversationId;
        Long scopeId = scope.getValue();
        app.io.execute(() -> {
            try {
                long saved = app.askGato.ask(convId, scopeId, question, this::onStage);
                main.post(() -> {
                    busy = false;
                    status.setValue(null);
                    if (saved != conversationId) bind(saved);
                });
            } catch (ApiException e) {
                Log.w("GatoChat", "Falha na OpenRouter (" + e.httpCode + "): " + e.getMessage());
                fail(e.getMessage(), question);
            } catch (RuntimeException e) {
                Log.e("GatoChat", "Erro inesperado ao responder", e);
                fail("Hum... algo saiu do lugar na estante. Tente de novo.", question);
            }
        });
    }

    private void fail(String message, String question) {
        main.post(() -> {
            busy = false;
            pendingQuestion = null;
            status.setValue(null);
            error.setValue(new ChatError(message, question));
            rebuild();
        });
    }

    private void onStage(AskGatoUseCase.Stage stage, String detail) {
        String text;
        switch (stage) {
            case SEARCHING:
                text = detail == null ? app.getString(R.string.chat_pesquisando)
                        : app.getString(R.string.chat_pesquisando_livro, detail);
                break;
            case READING:
                String[] parts = detail.split("\\|");
                int chunks = Integer.parseInt(parts[0]);
                text = chunks == 0 ? app.getString(R.string.chat_lendo_nada)
                        : app.getString(R.string.chat_lendo, chunks, Integer.parseInt(parts[1]));
                break;
            case RECOMMENDING:
                text = app.getString(R.string.chat_recomendando);
                break;
            default:
                text = app.getString(R.string.chat_respondendo);
        }
        status.postValue(text);
    }

    private void bind(long id) {
        if (messages != null) items.removeSource(messages);
        if (sources != null) items.removeSource(sources);
        conversationId = id;
        messages = app.chats.observeMessages(id);
        sources = app.chats.observeSources(id);
        items.addSource(messages, list -> {
            if (pendingQuestion != null && list != null) {
                for (MessageEntity m : list) {
                    if (MessageEntity.ROLE_USER.equals(m.role) && m.createdAt >= pendingSince
                            && m.content.equals(pendingQuestion)) {
                        pendingQuestion = null;
                        break;
                    }
                }
            }
            rebuild();
        });
        items.addSource(sources, s -> rebuild());
    }

    private void rebuild() {
        Map<Long, BookEntity> bookMap = new HashMap<>();
        if (books.getValue() != null) for (BookEntity b : books.getValue()) bookMap.put(b.id, b);

        List<ChatItem> out = new ArrayList<>();
        Long scopeId = scope.getValue();
        BookEntity scopeBook = scopeId == null ? null : bookMap.get(scopeId);
        out.add(new ChatItem(0, ChatItem.GATO, scopeBook == null ? app.getString(R.string.chat_boas_vindas)
                : app.getString(R.string.chat_boas_vindas_livro, scopeBook.title), null, null));

        Map<Long, String> sourcesByMessage = sourceTexts(sources == null ? null : sources.getValue());
        List<MessageEntity> msgs = messages == null ? null : messages.getValue();
        if (msgs != null) {
            for (MessageEntity m : msgs) {
                if (MessageEntity.ROLE_USER.equals(m.role)) {
                    out.add(new ChatItem(m.id, ChatItem.USER, m.content, null, null));
                } else {
                    out.add(new ChatItem(m.id, ChatItem.GATO, m.content, sourcesByMessage.get(m.id),
                            recommendations(m, bookMap)));
                }
            }
        }
        if (pendingQuestion != null) out.add(new ChatItem(-1, ChatItem.USER, pendingQuestion, null, null));
        items.setValue(out);
    }

    // Monta o texto das fontes
    private Map<Long, String> sourceTexts(List<ChatDao.SourceRow> rows) {
        Map<Long, Map<String, String>> grouped = new LinkedHashMap<>();
        if (rows != null) {
            for (ChatDao.SourceRow r : rows) {
                String where = r.bookTitle + " — " + (r.pageStart == r.pageEnd
                        ? "página " + r.pageStart : "páginas " + r.pageStart + "–" + r.pageEnd);
                Map<String, String> lines = grouped.get(r.messageId);
                if (lines == null) grouped.put(r.messageId, lines = new LinkedHashMap<>());
                String ids = lines.get(where);
                lines.put(where, ids == null ? r.sourceIdentifier : ids + ", " + r.sourceIdentifier);
            }
        }
        Map<Long, String> out = new HashMap<>();
        String header = app.getString(R.string.chat_fontes);
        for (Map.Entry<Long, Map<String, String>> e : grouped.entrySet()) {
            StringBuilder sb = new StringBuilder(header);
            for (Map.Entry<String, String> line : e.getValue().entrySet()) {
                sb.append("\n• ").append(line.getKey()).append("  [").append(line.getValue()).append(']');
            }
            out.put(e.getKey(), sb.toString());
        }
        return out;
    }

    private List<ChatItem.RecCard> recommendations(MessageEntity m, Map<Long, BookEntity> bookMap) {
        List<ChatItem.RecCard> out = new ArrayList<>();
        if (m.recommendations == null) return out;
        try {
            List<Recommendation> recs = gson.fromJson(m.recommendations, REC_LIST);
            for (Recommendation r : recs) {
                BookEntity b = bookMap.get(r.bookId);
                if (b != null) out.add(new ChatItem.RecCard(b, r.reason)); // Ignora livro apagado
            }
        } catch (RuntimeException ignored) {
            // JSON inválido: mostra só o texto
        }
        return out;
    }
}
