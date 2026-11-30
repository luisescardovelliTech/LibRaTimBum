package com.luistech.libratimbum.ui.common;

import android.content.Context;
import android.content.res.ColorStateList;
import android.net.Uri;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.core.content.ContextCompat;

import com.luistech.libratimbum.R;
import com.luistech.libratimbum.data.database.entities.BookEntity;
import com.luistech.libratimbum.domain.model.ProcessingStatus;

import java.io.File;

// Mostra capa, autor e status
public final class BookUi {
    private BookUi() {
    }

    public static void bindCover(ImageView view, BookEntity book) {
        view.setContentDescription(view.getContext().getString(R.string.capa_de, book.title));
        if (book.coverPath != null && new File(book.coverPath).exists()) {
            view.setImageURI(null);
            view.setImageURI(Uri.fromFile(new File(book.coverPath)));
        } else {
            view.setImageDrawable(null);
        }
    }

    public static String author(Context ctx, BookEntity book) {
        return book.author == null ? ctx.getString(R.string.autor_desconhecido) : book.author;
    }

    public static String pages(Context ctx, BookEntity book) {
        return book.pageCount > 0
                ? ctx.getResources().getQuantityString(R.plurals.paginas, book.pageCount, book.pageCount)
                : ctx.getString(R.string.paginas_desconhecidas);
    }

    public static void bindStatus(TextView pill, BookEntity book) {
        Context ctx = pill.getContext();
        pill.setText(label(ctx, book.processingStatus));
        int color;
        switch (book.processingStatus) {
            case PROCESSED:
                color = R.color.verde_escuro;
                break;
            case FAILED:
                color = R.color.erro;
                break;
            default:
                color = R.color.roxo_secundario;
        }
        pill.setBackgroundTintList(ColorStateList.valueOf(ContextCompat.getColor(ctx, color)));
    }

    public static String label(Context ctx, ProcessingStatus s) {
        switch (s) {
            case EXTRACTING:
                return ctx.getString(R.string.status_extracting);
            case CHUNKING:
                return ctx.getString(R.string.status_chunking);
            case EMBEDDING:
                return ctx.getString(R.string.status_embedding);
            case INDEXING:
                return ctx.getString(R.string.status_indexing);
            case PROCESSED:
                return ctx.getString(R.string.status_processed);
            case FAILED:
                return ctx.getString(R.string.status_failed);
            default:
                return ctx.getString(R.string.status_pending);
        }
    }
}
