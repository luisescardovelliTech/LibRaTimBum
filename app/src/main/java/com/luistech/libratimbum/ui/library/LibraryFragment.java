package com.luistech.libratimbum.ui.library;

import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.chip.ChipGroup;
import com.luistech.libratimbum.R;
import com.luistech.libratimbum.MainActivity;

public class LibraryFragment extends Fragment {
    private LibraryViewModel vm;
    private BookAdapter adapter;
    private RecyclerView list;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_library, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        vm = new ViewModelProvider(requireActivity()).get(LibraryViewModel.class);
        list = view.findViewById(R.id.lista);
        View empty = view.findViewById(R.id.vazio);
        TextView emptyText = view.findViewById(R.id.vazio_texto);
        ImageButton layoutBtn = view.findViewById(R.id.btn_layout);
        MaterialButton sortBtn = view.findViewById(R.id.btn_ordem);
        EditText search = view.findViewById(R.id.busca);
        ChipGroup filters = view.findViewById(R.id.filtros);

        adapter = new BookAdapter(BookAdapter.GRID);
        list.setAdapter(adapter);

        vm.gridMode().observe(getViewLifecycleOwner(), grid -> {
            boolean g = Boolean.TRUE.equals(grid);
            list.setLayoutManager(g ? new GridLayoutManager(requireContext(), 2) : new LinearLayoutManager(requireContext()));
            adapter.setMode(g ? BookAdapter.GRID : BookAdapter.LIST);
            layoutBtn.setImageResource(g ? R.drawable.ic_view_list : R.drawable.ic_grid_view);
            layoutBtn.setContentDescription(getString(g ? R.string.mostrar_lista : R.string.mostrar_grade));
        });
        layoutBtn.setOnClickListener(v -> vm.toggleLayout());

        sortBtn.setText(getString(R.string.ordenar, sortLabel(vm.sort())));
        sortBtn.setOnClickListener(v -> sortBtn.setText(getString(R.string.ordenar, sortLabel(vm.cycleSort()))));

        search.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                vm.setQuery(s.toString());
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        });

        filters.setOnCheckedStateChangeListener((group, ids) -> {
            int id = ids.isEmpty() ? R.id.filtro_todos : ids.get(0);
            if (id == R.id.filtro_prontos) vm.setFilter(LibraryViewModel.Filter.READY);
            else if (id == R.id.filtro_processando) vm.setFilter(LibraryViewModel.Filter.WORKING);
            else if (id == R.id.filtro_falhas) vm.setFilter(LibraryViewModel.Filter.FAILED);
            else vm.setFilter(LibraryViewModel.Filter.ALL);
        });

        vm.filteredBooks().observe(getViewLifecycleOwner(), books -> {
            adapter.submitList(books);
            boolean none = books.isEmpty();
            empty.setVisibility(none ? View.VISIBLE : View.GONE);
            boolean libraryEmpty = vm.books().getValue() == null || vm.books().getValue().isEmpty();
            emptyText.setText(libraryEmpty ? R.string.biblioteca_vazia : R.string.biblioteca_sem_resultado);
        });

        view.findViewById(R.id.fab_adicionar).setOnClickListener(v -> ((MainActivity) requireActivity()).openImporter());
    }

    private String sortLabel(LibraryViewModel.Sort s) {
        switch (s) {
            case TITLE:
                return getString(R.string.ordem_titulo);
            case AUTHOR:
                return getString(R.string.ordem_autor);
            default:
                return getString(R.string.ordem_recentes);
        }
    }
}
