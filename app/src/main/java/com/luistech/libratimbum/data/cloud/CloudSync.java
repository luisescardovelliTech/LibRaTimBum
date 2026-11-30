package com.luistech.libratimbum.data.cloud;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;

import com.google.android.gms.tasks.Task;
import com.google.firebase.auth.AuthResult;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.auth.GoogleAuthProvider;
import com.google.firebase.firestore.CollectionReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.WriteBatch;
import com.luistech.libratimbum.data.database.AppDatabase;
import com.luistech.libratimbum.data.database.dao.ChatDao;
import com.luistech.libratimbum.data.database.entities.BookEntity;
import com.luistech.libratimbum.data.database.entities.ConversationEntity;
import com.luistech.libratimbum.data.database.entities.MessageEntity;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ExecutorService;

// Copia livros e conversas para o Firestore
public class CloudSync {
    private static final String PREFS = "nuvem";
    private static final String INSTALL = "instalacao";
    private static final int BATCH_LIMIT = 450;

    private final AppDatabase room;
    private final ExecutorService io;
    private final String install;
    private final FirebaseAuth auth = FirebaseAuth.getInstance();
    private final FirebaseFirestore firestore = FirebaseFirestore.getInstance();
    // O que já foi enviado de cada livro
    private final Map<Long, String> pushedBooks = new HashMap<>();

    public CloudSync(Context context, AppDatabase room, ExecutorService io) {
        this.room = room;
        this.io = io;
        SharedPreferences prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        String id = prefs.getString(INSTALL, null);
        if (id == null) {
            id = UUID.randomUUID().toString().substring(0, 8);
            prefs.edit().putString(INSTALL, id).apply();
        }
        install = id;
    }

    // Envia os livros quando a lista muda
    public void watchBooks(LiveData<List<BookEntity>> books) {
        books.observeForever(this::syncBooks);
    }

    @Nullable
    public String account() {
        FirebaseUser u = auth.getCurrentUser();
        return u == null ? null : (u.getEmail() != null ? u.getEmail() : u.getDisplayName());
    }

    public Task<AuthResult> signIn(String googleIdToken) {
        return auth.signInWithCredential(GoogleAuthProvider.getCredential(googleIdToken, null))
                .addOnSuccessListener(r -> pushAll());
    }

    public void signOut() {
        auth.signOut();
        synchronized (pushedBooks) {
            pushedBooks.clear();
        }
    }

    // Envia tudo depois do login
    public void pushAll() {
        io.execute(() -> {
            syncBooks(room.bookDao().getAll());
            for (ConversationEntity c : room.chatDao().allConversations()) pushConversationNow(c.id);
        });
    }

    public void pushConversation(long conversationId) {
        if (user() != null) io.execute(() -> pushConversationNow(conversationId));
    }

    public void deleteConversation(long conversationId) {
        CollectionReference col = col("conversations");
        if (col == null) return;
        String key = key(conversationId);
        col.document(key).collection("messages").get().addOnSuccessListener(snap -> {
            WriteBatch batch = firestore.batch();
            for (DocumentSnapshot d : snap.getDocuments()) batch.delete(d.getReference());
            batch.delete(col.document(key));
            batch.commit();
        });
    }

    // Apaga da nuvem as conversas deste aparelho
    public void deleteAllConversations() {
        CollectionReference col = col("conversations");
        if (col == null) return;
        col.whereEqualTo("instalacao", install).get().addOnSuccessListener(snap -> {
            for (DocumentSnapshot d : snap.getDocuments()) {
                String id = d.getId();
                deleteConversation(Long.parseLong(id.substring(id.indexOf('_') + 1)));
            }
        });
    }

    private void syncBooks(List<BookEntity> books) {
        CollectionReference col = col("books");
        if (col == null || books == null) return;
        synchronized (pushedBooks) {
            WriteBatch batch = firestore.batch();
            int ops = 0;
            Set<Long> present = new HashSet<>();
            for (BookEntity b : books) {
                present.add(b.id);
                String sig = b.title + '|' + b.author + '|' + b.description + '|' + b.pageCount + '|' + b.processingStatus;
                if (sig.equals(pushedBooks.get(b.id))) continue;
                batch.set(col.document(key(b.id)), bookDoc(b));
                pushedBooks.put(b.id, sig);
                if (++ops == BATCH_LIMIT) break;
            }
            for (Long id : new ArrayList<>(pushedBooks.keySet())) {
                if (!present.contains(id) && ops < BATCH_LIMIT) {
                    batch.delete(col.document(key(id)));
                    pushedBooks.remove(id);
                    ops++;
                }
            }
            if (ops > 0) batch.commit();
        }
    }

    private void pushConversationNow(long conversationId) {
        CollectionReference col = col("conversations");
        if (col == null) return;
        ChatDao dao = room.chatDao();
        ConversationEntity c = dao.getConversation(conversationId);
        if (c == null) return;

        Map<Long, List<Map<String, Object>>> sources = new HashMap<>();
        for (ChatDao.SourceRow s : dao.sourcesOf(conversationId)) {
            Map<String, Object> m = new HashMap<>();
            m.put("fonte", s.sourceIdentifier);
            m.put("livro", s.bookTitle);
            m.put("paginaInicial", s.pageStart);
            m.put("paginaFinal", s.pageEnd);
            List<Map<String, Object>> list = sources.get(s.messageId);
            if (list == null) sources.put(s.messageId, list = new ArrayList<>());
            list.add(m);
        }

        Map<String, Object> conv = new HashMap<>();
        conv.put("titulo", c.title);
        conv.put("escopo", c.scopeType);
        conv.put("livro", c.selectedBookId == null ? null : key(c.selectedBookId));
        conv.put("criadaEm", c.createdAt);
        conv.put("atualizadaEm", c.updatedAt);
        conv.put("instalacao", install);

        WriteBatch batch = firestore.batch();
        batch.set(col.document(key(c.id)), conv);
        int ops = 1;
        for (MessageEntity m : dao.messagesOf(conversationId)) {
            Map<String, Object> doc = new HashMap<>();
            doc.put("papel", m.role);
            doc.put("texto", m.content);
            doc.put("recomendacoes", m.recommendations);
            doc.put("fontes", sources.get(m.id));
            doc.put("criadaEm", m.createdAt);
            batch.set(col.document(key(c.id)).collection("messages").document(String.valueOf(m.id)), doc);
            if (++ops == BATCH_LIMIT) {
                batch.commit();
                batch = firestore.batch();
                ops = 0;
            }
        }
        if (ops > 0) batch.commit();
    }

    private Map<String, Object> bookDoc(BookEntity b) {
        Map<String, Object> m = new HashMap<>();
        m.put("titulo", b.title);
        m.put("autor", b.author);
        m.put("descricao", b.description);
        m.put("paginas", b.pageCount);
        m.put("arquivo", b.fileName);
        m.put("tamanho", b.fileSize);
        m.put("status", b.processingStatus.name());
        m.put("importadoEm", b.createdAt);
        m.put("atualizadoEm", b.updatedAt);
        m.put("instalacao", install);
        return m;
    }

    @Nullable
    private FirebaseUser user() {
        return auth.getCurrentUser();
    }

    @Nullable
    private CollectionReference col(String name) {
        FirebaseUser u = user();
        return u == null ? null : firestore.collection("users").document(u.getUid()).collection(name);
    }

    // Id único por aparelho
    private String key(long localId) {
        return install + "_" + localId;
    }
}
