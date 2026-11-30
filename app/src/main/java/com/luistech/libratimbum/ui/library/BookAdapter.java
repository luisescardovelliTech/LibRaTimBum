package com.luistech.libratimbum.ui.library;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.progressindicator.LinearProgressIndicator;
import com.luistech.libratimbum.R;
import com.luistech.libratimbum.data.database.entities.BookEntity;
import com.luistech.libratimbum.ui.bookdetails.BookDetailActivity;
import com.luistech.libratimbum.ui.common.BookUi;

import java.util.Objects;

// Lista de livros
public class BookAdapter extends ListAdapter<BookEntity, BookAdapter.Holder> {
    public static final int GRID = 0;
    public static final int LIST = 1;
    public static final int SHELF = 2;

    private int mode;

    public BookAdapter(int mode) {
        super(DIFF);
        this.mode = mode;
    }

    public void setMode(int mode) {
        if (this.mode == mode) return;
        this.mode = mode;
        notifyDataSetChanged();
    }

    @Override
    public int getItemViewType(int position) {
        return mode;
    }

    @NonNull
    @Override
    public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        int layout = viewType == LIST ? R.layout.item_book_list : R.layout.item_book_grid;
        View v = LayoutInflater.from(parent.getContext()).inflate(layout, parent, false);
        if (viewType == SHELF) {
            v.getLayoutParams().width = (int) (128 * parent.getResources().getDisplayMetrics().density);
        }
        return new Holder(v);
    }

    @Override
    public void onBindViewHolder(@NonNull Holder h, int position) {
        BookEntity b = getItem(position);
        h.title.setText(b.title);
        h.author.setText(BookUi.author(h.itemView.getContext(), b));
        BookUi.bindCover(h.cover, b);
        BookUi.bindStatus(h.status, b);
        boolean working = b.processingStatus.isWorking();
        h.progress.setVisibility(working ? View.VISIBLE : View.GONE);
        if (working) h.progress.setProgressCompat(b.progress, true);
        if (h.pages != null) h.pages.setText(BookUi.pages(h.itemView.getContext(), b));
        if (h.error != null) {
            h.error.setVisibility(b.processingError == null ? View.GONE : View.VISIBLE);
            h.error.setText(b.processingError);
        }
        h.itemView.setOnClickListener(v -> BookDetailActivity.start(v.getContext(), b.id));
    }

    static class Holder extends RecyclerView.ViewHolder {
        final ImageView cover;
        final TextView title;
        final TextView author;
        final TextView status;
        final TextView pages;
        final TextView error;
        final LinearProgressIndicator progress;

        Holder(View v) {
            super(v);
            cover = v.findViewById(R.id.capa);
            title = v.findViewById(R.id.titulo);
            author = v.findViewById(R.id.autor);
            status = v.findViewById(R.id.status);
            pages = v.findViewById(R.id.paginas);
            error = v.findViewById(R.id.erro);
            progress = v.findViewById(R.id.progresso);
        }
    }

    private static final DiffUtil.ItemCallback<BookEntity> DIFF = new DiffUtil.ItemCallback<BookEntity>() {
        @Override
        public boolean areItemsTheSame(@NonNull BookEntity a, @NonNull BookEntity b) {
            return a.id == b.id;
        }

        @Override
        public boolean areContentsTheSame(@NonNull BookEntity a, @NonNull BookEntity b) {
            return a.updatedAt == b.updatedAt && a.progress == b.progress
                    && a.processingStatus == b.processingStatus
                    && Objects.equals(a.coverPath, b.coverPath) && Objects.equals(a.title, b.title);
        }
    };
}
