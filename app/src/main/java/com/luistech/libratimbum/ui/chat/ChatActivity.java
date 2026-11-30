package com.luistech.libratimbum.ui.chat;

import android.animation.ObjectAnimator;
import android.animation.ValueAnimator;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.TextView;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.snackbar.Snackbar;
import com.luistech.libratimbum.R;
import com.luistech.libratimbum.data.database.entities.BookEntity;

import java.util.ArrayList;
import java.util.List;

public class ChatActivity extends AppCompatActivity {
    private static final String EXTRA_CONVERSATION = "conversation_id";
    private static final String EXTRA_BOOK = "book_id";
    private static final int[] SUGGESTIONS = {R.string.sugestao_1, R.string.sugestao_2, R.string.sugestao_3,
            R.string.sugestao_4, R.string.sugestao_5, R.string.sugestao_6};

    private ChatViewModel vm;
    private EditText input;
    private ObjectAnimator dots;

    // Abre uma conversa nova
    public static void startNew(Context context, Long bookId) {
        Intent i = new Intent(context, ChatActivity.class);
        if (bookId != null) i.putExtra(EXTRA_BOOK, bookId.longValue());
        context.startActivity(i);
    }

    public static void open(Context context, long conversationId) {
        context.startActivity(new Intent(context, ChatActivity.class).putExtra(EXTRA_CONVERSATION, conversationId));
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_chat);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.raiz), (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            Insets ime = insets.getInsets(WindowInsetsCompat.Type.ime());
            v.setPadding(bars.left, bars.top, bars.right, Math.max(bars.bottom, ime.bottom));
            return insets;
        });

        vm = new ViewModelProvider(this).get(ChatViewModel.class);
        long bookExtra = getIntent().getLongExtra(EXTRA_BOOK, -1);
        vm.init(getIntent().getLongExtra(EXTRA_CONVERSATION, -1), bookExtra > 0 ? bookExtra : null);

        RecyclerView list = findViewById(R.id.mensagens);
        LinearLayoutManager lm = new LinearLayoutManager(this);
        lm.setStackFromEnd(true);
        list.setLayoutManager(lm);
        ChatAdapter adapter = new ChatAdapter();
        list.setAdapter(adapter);

        View suggestionsScroll = findViewById(R.id.sugestoes_scroll);
        ChipGroup suggestions = findViewById(R.id.sugestoes);
        for (int res : SUGGESTIONS) {
            Chip chip = new Chip(this);
            chip.setText(res);
            chip.setCheckable(false);
            chip.setOnClickListener(v -> send(getString(res)));
            suggestions.addView(chip);
        }

        vm.items().observe(this, items -> {
            adapter.submitList(items, () -> list.scrollToPosition(Math.max(0, items.size() - 1)));
            suggestionsScroll.setVisibility(items.size() <= 1 ? View.VISIBLE : View.GONE);
        });

        View statusRow = findViewById(R.id.estado);
        TextView statusText = findViewById(R.id.estado_texto);
        vm.status().observe(this, s -> {
            statusRow.setVisibility(s == null ? View.GONE : View.VISIBLE);
            statusText.setText(s);
            animateDots(s != null);
        });

        vm.error().observe(this, e -> {
            if (e == null) return;
            if (input.getText().length() == 0) input.setText(e.question);
            Snackbar.make(list, e.message, Snackbar.LENGTH_LONG)
                    .setAction(R.string.chat_tentar, v -> send(e.question)).show();
            vm.consumeError();
        });

        TextView scopeView = findViewById(R.id.escopo);
        vm.scope().observe(this, s -> scopeView.setText(scopeLabel(s)));
        vm.books().observe(this, b -> scopeView.setText(scopeLabel(vm.scope().getValue())));
        scopeView.setOnClickListener(v -> pickScope());

        input = findViewById(R.id.entrada);
        findViewById(R.id.btn_enviar).setOnClickListener(v -> send(input.getText().toString()));
        input.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_SEND) {
                send(input.getText().toString());
                return true;
            }
            return false;
        });
        findViewById(R.id.btn_voltar).setOnClickListener(v -> finish());
    }

    private void send(String text) {
        if (vm.isBusy() || text.trim().isEmpty()) return;
        vm.send(text);
        input.setText("");
    }

    private String scopeLabel(Long bookId) {
        if (bookId != null && vm.books().getValue() != null) {
            for (BookEntity b : vm.books().getValue()) {
                if (b.id == bookId) return getString(R.string.chat_escopo_livro, b.title) + "  ▾";
            }
        }
        return getString(R.string.chat_escopo_biblioteca) + "  ▾";
    }

    private void pickScope() {
        List<BookEntity> books = vm.books().getValue() == null ? new ArrayList<>() : vm.books().getValue();
        CharSequence[] labels = new CharSequence[books.size() + 1];
        labels[0] = getString(R.string.chat_escopo_biblioteca);
        int checked = 0;
        Long current = vm.scope().getValue();
        for (int i = 0; i < books.size(); i++) {
            labels[i + 1] = books.get(i).title;
            if (current != null && books.get(i).id == current) checked = i + 1;
        }
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.chat_escolher_escopo)
                .setSingleChoiceItems(labels, checked, (d, which) -> {
                    vm.setScope(which == 0 ? null : books.get(which - 1).id);
                    d.dismiss();
                })
                .setNegativeButton(R.string.cancelar, null)
                .show();
    }

    private void animateDots(boolean on) {
        View view = findViewById(R.id.pontos);
        if (dots != null) dots.cancel();
        view.setAlpha(1f);
        if (!on || !ValueAnimator.areAnimatorsEnabled()) return;
        dots = ObjectAnimator.ofFloat(view, View.ALPHA, 1f, 0.2f);
        dots.setDuration(600);
        dots.setRepeatMode(ValueAnimator.REVERSE);
        dots.setRepeatCount(ValueAnimator.INFINITE);
        dots.start();
    }

    @Override
    protected void onDestroy() {
        if (dots != null) dots.cancel();
        super.onDestroy();
    }
}
