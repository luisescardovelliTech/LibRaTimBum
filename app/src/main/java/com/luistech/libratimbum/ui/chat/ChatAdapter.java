package com.luistech.libratimbum.ui.chat;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import com.luistech.libratimbum.R;
import com.luistech.libratimbum.data.database.entities.BookEntity;
import com.luistech.libratimbum.ui.bookdetails.BookDetailActivity;
import com.luistech.libratimbum.ui.common.BookUi;

public class ChatAdapter extends ListAdapter<ChatItem, ChatAdapter.Holder> {

    public ChatAdapter() {
        super(new DiffUtil.ItemCallback<ChatItem>() {
            @Override
            public boolean areItemsTheSame(@NonNull ChatItem a, @NonNull ChatItem b) {
                return a.id == b.id && a.type == b.type;
            }

            @Override
            public boolean areContentsTheSame(@NonNull ChatItem a, @NonNull ChatItem b) {
                return a.sameContent(b);
            }
        });
    }

    @Override
    public int getItemViewType(int position) {
        return getItem(position).type;
    }

    @NonNull
    @Override
    public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        int layout = viewType == ChatItem.USER ? R.layout.item_msg_usuario : R.layout.item_msg_gato;
        return new Holder(LayoutInflater.from(parent.getContext()).inflate(layout, parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull Holder h, int position) {
        ChatItem item = getItem(position);
        h.text.setText(item.text);
        if (h.sources == null) return;

        h.sources.setVisibility(item.sources == null ? View.GONE : View.VISIBLE);
        h.sources.setText(item.sources);

        h.recs.removeAllViews();
        LayoutInflater inflater = LayoutInflater.from(h.itemView.getContext());
        for (ChatItem.RecCard rec : item.recommendations) {
            View card = inflater.inflate(R.layout.item_recomendacao, h.recs, false);
            BookEntity b = rec.book;
            BookUi.bindCover((ImageView) card.findViewById(R.id.capa), b);
            ((TextView) card.findViewById(R.id.titulo)).setText(b.title);
            ((TextView) card.findViewById(R.id.autor)).setText(BookUi.author(card.getContext(), b));
            TextView desc = card.findViewById(R.id.descricao);
            desc.setVisibility(b.description == null ? View.GONE : View.VISIBLE);
            desc.setText(b.description);
            TextView reason = card.findViewById(R.id.motivo);
            reason.setVisibility(rec.reason == null || rec.reason.isEmpty() ? View.GONE : View.VISIBLE);
            reason.setText(card.getContext().getString(R.string.chat_motivo, rec.reason));
            card.findViewById(R.id.btn_detalhes).setOnClickListener(v -> BookDetailActivity.start(v.getContext(), b.id));
            h.recs.addView(card);
        }
    }

    static class Holder extends RecyclerView.ViewHolder {
        final TextView text;
        final TextView sources;
        final LinearLayout recs;

        Holder(View v) {
            super(v);
            text = v.findViewById(R.id.texto);
            sources = v.findViewById(R.id.fontes);
            recs = v.findViewById(R.id.recomendacoes);
        }
    }
}
