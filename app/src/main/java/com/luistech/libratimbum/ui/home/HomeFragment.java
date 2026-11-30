package com.luistech.libratimbum.ui.home;

import android.animation.ObjectAnimator;
import android.animation.ValueAnimator;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.AccelerateDecelerateInterpolator;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.luistech.libratimbum.R;
import com.luistech.libratimbum.data.database.entities.BookEntity;
import com.luistech.libratimbum.MainActivity;
import com.luistech.libratimbum.ui.chat.ChatActivity;
import com.luistech.libratimbum.ui.library.BookAdapter;
import com.luistech.libratimbum.ui.library.LibraryViewModel;

import java.util.List;

public class HomeFragment extends Fragment {
    private static final int RECENT_COUNT = 8;
    private ObjectAnimator floatAnim;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_home, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        LibraryViewModel vm = new ViewModelProvider(requireActivity()).get(LibraryViewModel.class);
        MainActivity main = (MainActivity) requireActivity();
        TextView count = view.findViewById(R.id.contagem);
        View empty = view.findViewById(R.id.vazio);
        View recentSection = view.findViewById(R.id.secao_recentes);
        RecyclerView recent = view.findViewById(R.id.recentes);

        BookAdapter adapter = new BookAdapter(BookAdapter.SHELF);
        recent.setLayoutManager(new LinearLayoutManager(requireContext(), LinearLayoutManager.HORIZONTAL, false));
        recent.setAdapter(adapter);

        vm.books().observe(getViewLifecycleOwner(), books -> {
            int n = books.size();
            count.setText(n == 0 ? getString(R.string.home_estante_vazia)
                    : getResources().getQuantityString(R.plurals.home_contagem, n, n));
            empty.setVisibility(n == 0 ? View.VISIBLE : View.GONE);
            recentSection.setVisibility(n == 0 ? View.GONE : View.VISIBLE);
            List<BookEntity> top = books.size() > RECENT_COUNT ? books.subList(0, RECENT_COUNT) : books;
            adapter.submitList(top);
        });

        view.findViewById(R.id.btn_conversar).setOnClickListener(v -> ChatActivity.startNew(requireContext(), null));
        view.findViewById(R.id.btn_adicionar).setOnClickListener(v -> main.openImporter());
        view.findViewById(R.id.btn_ver_biblioteca).setOnClickListener(v -> main.selectTab(R.id.nav_biblioteca));

        // Animação do gato
        if (ValueAnimator.areAnimatorsEnabled()) {
            floatAnim = ObjectAnimator.ofFloat(view.findViewById(R.id.avatar), View.TRANSLATION_Y, 0f, -10f);
            floatAnim.setDuration(1800);
            floatAnim.setRepeatMode(ValueAnimator.REVERSE);
            floatAnim.setRepeatCount(ValueAnimator.INFINITE);
            floatAnim.setInterpolator(new AccelerateDecelerateInterpolator());
            floatAnim.start();
        }
    }

    @Override
    public void onDestroyView() {
        if (floatAnim != null) floatAnim.cancel();
        super.onDestroyView();
    }
}
