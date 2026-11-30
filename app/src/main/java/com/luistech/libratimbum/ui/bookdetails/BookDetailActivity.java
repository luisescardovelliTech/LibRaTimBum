package com.luistech.libratimbum.ui.bookdetails;

import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.text.format.DateFormat;
import android.text.format.Formatter;
import android.view.View;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.FileProvider;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.lifecycle.ViewModelProvider;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.progressindicator.LinearProgressIndicator;
import com.luistech.libratimbum.R;
import com.luistech.libratimbum.data.database.entities.BookEntity;
import com.luistech.libratimbum.data.repository.BookRepository;
import com.luistech.libratimbum.ui.chat.ChatActivity;
import com.luistech.libratimbum.ui.common.BookUi;

import java.io.File;
import java.util.Date;

public class BookDetailActivity extends AppCompatActivity {
    private static final String EXTRA_BOOK_ID = "book_id";

    private BookDetailViewModel vm;
    private BookEntity current;

    public static void start(Context context, long bookId) {
        context.startActivity(new Intent(context, BookDetailActivity.class).putExtra(EXTRA_BOOK_ID, bookId));
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_book_detail);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.raiz), (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return insets;
        });

        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        toolbar.setNavigationOnClickListener(v -> finish());

        long id = getIntent().getLongExtra(EXTRA_BOOK_ID, -1);
        vm = new ViewModelProvider(this).get(BookDetailViewModel.class);

        ImageView cover = findViewById(R.id.capa);
        TextView title = findViewById(R.id.titulo);
        TextView author = findViewById(R.id.autor);
        TextView pages = findViewById(R.id.paginas);
        TextView status = findViewById(R.id.status);
        LinearProgressIndicator progress = findViewById(R.id.progresso);
        TextView error = findViewById(R.id.erro);
        TextView description = findViewById(R.id.descricao);
        TextView info = findViewById(R.id.info);

        vm.book(id).observe(this, book -> {
            if (book == null) {
                finish();
                return;
            }
            boolean statusChanged = current == null || current.processingStatus != book.processingStatus;
            current = book;
            BookUi.bindCover(cover, book);
            title.setText(book.title);
            author.setText(BookUi.author(this, book));
            pages.setText(BookUi.pages(this, book));
            BookUi.bindStatus(status, book);
            progress.setVisibility(book.processingStatus.isWorking() ? View.VISIBLE : View.GONE);
            progress.setProgressCompat(book.progress, true);
            error.setVisibility(book.processingError == null ? View.GONE : View.VISIBLE);
            error.setText(book.processingError);
            description.setText(book.description == null ? getString(R.string.detalhes_sem_descricao) : book.description);
            info.setText(infoText(book, vm.stats().getValue()));
            if (statusChanged) vm.refreshStats();
        });
        vm.stats().observe(this, s -> {
            if (current != null) info.setText(infoText(current, s));
        });
        vm.searchResult().observe(this, r -> {
            if (r == null) return;
            showResults(r);
            vm.consumeSearch();
        });

        findViewById(R.id.btn_conversar).setOnClickListener(v -> ChatActivity.startNew(this, id));
        findViewById(R.id.btn_pesquisar).setOnClickListener(v -> askSearch());
        findViewById(R.id.btn_abrir).setOnClickListener(v -> openPdf());
        findViewById(R.id.btn_reprocessar).setOnClickListener(v -> {
            vm.reprocess();
            Toast.makeText(this, R.string.detalhes_reprocessando, Toast.LENGTH_SHORT).show();
        });
        findViewById(R.id.btn_remover).setOnClickListener(v -> confirmDelete());
    }

    private String infoText(BookEntity b, int[] stats) {
        StringBuilder sb = new StringBuilder();
        if (b.fileName != null) sb.append(getString(R.string.detalhes_arquivo, b.fileName)).append('\n');
        sb.append(getString(R.string.detalhes_tamanho, Formatter.formatShortFileSize(this, b.fileSize))).append('\n');
        sb.append(getString(R.string.detalhes_importado,
                DateFormat.getMediumDateFormat(this).format(new Date(b.createdAt))));
        if (stats != null) sb.append('\n').append(getString(R.string.detalhes_trechos, stats[0], stats[1]));
        return sb.toString();
    }

    private void askSearch() {
        View content = getLayoutInflater().inflate(R.layout.dialog_input, null);
        EditText input = content.findViewById(R.id.entrada);
        input.setHint(R.string.pesquisa_dica);
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.detalhes_pesquisar)
                .setView(content)
                .setPositiveButton(R.string.pesquisar, (d, w) -> {
                    String q = input.getText().toString().trim();
                    if (!q.isEmpty()) vm.search(q);
                })
                .setNegativeButton(R.string.cancelar, null)
                .show();
    }

    private void showResults(BookDetailViewModel.SearchResult r) {
        MaterialAlertDialogBuilder dialog = new MaterialAlertDialogBuilder(this).setPositiveButton(R.string.fechar, null);
        if (r.hits.isEmpty()) {
            dialog.setMessage(getString(R.string.pesquisa_vazia, r.query)).show();
            return;
        }
        CharSequence[] items = new CharSequence[r.hits.size()];
        for (int i = 0; i < items.length; i++) {
            BookRepository.SearchHit h = r.hits.get(i);
            items[i] = h.pageLabel + "\n" + h.snippet;
        }
        dialog.setTitle(getString(R.string.pesquisa_resultados, r.query)).setItems(items, null).show();
    }

    private void openPdf() {
        if (current == null || current.filePath == null) return;
        Uri uri = FileProvider.getUriForFile(this, getPackageName() + ".files", new File(current.filePath));
        Intent view = new Intent(Intent.ACTION_VIEW).setDataAndType(uri, "application/pdf")
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        try {
            startActivity(Intent.createChooser(view, current.title));
        } catch (ActivityNotFoundException e) {
            Toast.makeText(this, R.string.detalhes_sem_app_pdf, Toast.LENGTH_LONG).show();
        }
    }

    private void confirmDelete() {
        if (current == null) return;
        new MaterialAlertDialogBuilder(this)
                .setTitle(getString(R.string.detalhes_remover_titulo, current.title))
                .setMessage(R.string.detalhes_remover_msg)
                .setPositiveButton(R.string.remover, (d, w) -> vm.delete(() -> runOnUiThread(this::finish)))
                .setNegativeButton(R.string.cancelar, null)
                .show();
    }
}
