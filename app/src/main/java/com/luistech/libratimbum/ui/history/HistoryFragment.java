package com.luistech.libratimbum.ui.history;

import android.os.Bundle;
import android.text.format.DateUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.luistech.libratimbum.R;
import com.luistech.libratimbum.data.database.dao.ChatDao.ConversationRow;
import com.luistech.libratimbum.ui.chat.ChatActivity;

public class HistoryFragment extends Fragment {
    private static final DiffUtil.ItemCallback<ConversationRow> DIFF = new DiffUtil.ItemCallback<ConversationRow>() {
        @Override
        public boolean areItemsTheSame(@NonNull ConversationRow a, @NonNull ConversationRow b) {
            return a.id == b.id;
        }

        @Override
        public boolean areContentsTheSame(@NonNull ConversationRow a, @NonNull ConversationRow b) {
            return a.updatedAt == b.updatedAt && java.util.Objects.equals(a.title, b.title)
                    && java.util.Objects.equals(a.bookTitle, b.bookTitle);
        }
    };

    private HistoryViewModel vm;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_history, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        vm = new ViewModelProvider(this).get(HistoryViewModel.class);
        RecyclerView list = view.findViewById(R.id.lista);
        View empty = view.findViewById(R.id.vazio);
        Adapter adapter = new Adapter();
        list.setLayoutManager(new LinearLayoutManager(requireContext()));
        list.setAdapter(adapter);
        vm.conversations().observe(getViewLifecycleOwner(), rows -> {
            adapter.submitList(rows);
            empty.setVisibility(rows.isEmpty() ? View.VISIBLE : View.GONE);
        });
        view.findViewById(R.id.fab_nova).setOnClickListener(v -> ChatActivity.startNew(requireContext(), null));
    }

    private void confirmDelete(ConversationRow row) {
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.historico_excluir)
                .setMessage(getString(R.string.historico_excluir_msg, row.title))
                .setPositiveButton(R.string.excluir, (d, w) -> vm.delete(row.id))
                .setNegativeButton(R.string.cancelar, null)
                .show();
    }

    private class Adapter extends ListAdapter<ConversationRow, Adapter.Holder> {
        Adapter() {
            super(DIFF);
        }

        @NonNull
        @Override
        public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            return new Holder(LayoutInflater.from(parent.getContext()).inflate(R.layout.item_conversa, parent, false));
        }

        @Override
        public void onBindViewHolder(@NonNull Holder h, int position) {
            ConversationRow row = getItem(position);
            h.title.setText(row.title);
            h.scope.setText(row.bookTitle == null ? getString(R.string.chat_escopo_biblioteca)
                    : getString(R.string.chat_escopo_livro, row.bookTitle));
            h.dates.setText(getString(R.string.historico_datas,
                    DateUtils.formatDateTime(requireContext(), row.createdAt, DateUtils.FORMAT_SHOW_DATE),
                    DateUtils.getRelativeTimeSpanString(row.updatedAt)));
            h.itemView.setOnClickListener(v -> ChatActivity.open(requireContext(), row.id));
            h.delete.setOnClickListener(v -> confirmDelete(row));
        }

        class Holder extends RecyclerView.ViewHolder {
            final TextView title;
            final TextView scope;
            final TextView dates;
            final View delete;

            Holder(View v) {
                super(v);
                title = v.findViewById(R.id.titulo);
                scope = v.findViewById(R.id.escopo);
                dates = v.findViewById(R.id.datas);
                delete = v.findViewById(R.id.btn_excluir);
            }
        }
    }
}
