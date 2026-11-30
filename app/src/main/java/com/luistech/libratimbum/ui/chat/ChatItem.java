package com.luistech.libratimbum.ui.chat;

import com.luistech.libratimbum.data.database.entities.BookEntity;

import java.util.Collections;
import java.util.List;
import java.util.Objects;

// Uma mensagem pronta para a tela
public class ChatItem {
    public static final int GATO = 0;
    public static final int USER = 1;

    public static class RecCard {
        public final BookEntity book;
        public final String reason;

        public RecCard(BookEntity book, String reason) {
            this.book = book;
            this.reason = reason;
        }
    }

    public final long id;
    public final int type;
    public final String text;
    // Texto das fontes
    public final String sources;
    public final List<RecCard> recommendations;

    public ChatItem(long id, int type, String text, String sources, List<RecCard> recommendations) {
        this.id = id;
        this.type = type;
        this.text = text;
        this.sources = sources;
        this.recommendations = recommendations == null ? Collections.<RecCard>emptyList() : recommendations;
    }

    boolean sameContent(ChatItem o) {
        if (recommendations.size() != o.recommendations.size()) return false;
        for (int i = 0; i < recommendations.size(); i++) {
            BookEntity a = recommendations.get(i).book;
            BookEntity b = o.recommendations.get(i).book;
            if (a.id != b.id || a.updatedAt != b.updatedAt) return false;
        }
        return type == o.type && text.equals(o.text) && Objects.equals(sources, o.sources);
    }
}
