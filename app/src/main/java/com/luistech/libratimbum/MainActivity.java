package com.luistech.libratimbum;

import android.Manifest;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;

import androidx.activity.EdgeToEdge;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;

import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.android.material.snackbar.Snackbar;
import com.luistech.libratimbum.ui.history.HistoryFragment;
import com.luistech.libratimbum.ui.home.HomeFragment;
import com.luistech.libratimbum.ui.library.LibraryFragment;
import com.luistech.libratimbum.ui.library.LibraryViewModel;
import com.luistech.libratimbum.ui.settings.SettingsFragment;

import java.util.List;

// Tela principal com o menu de baixo
public class MainActivity extends AppCompatActivity {
    private BottomNavigationView nav;
    private LibraryViewModel library;

    private final ActivityResultLauncher<String[]> picker = registerForActivityResult(
            new ActivityResultContracts.OpenMultipleDocuments(), this::onPdfsPicked);

    private final ActivityResultLauncher<String> notificationPermission = registerForActivityResult(
            new ActivityResultContracts.RequestPermission(), granted -> picker.launch(new String[]{"application/pdf"}));

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_main);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(bars.left, bars.top, bars.right, 0);
            return insets;
        });

        library = new ViewModelProvider(this).get(LibraryViewModel.class);
        library.importResult().observe(this, result -> {
            if (result == null) return;
            String msg = result.imported > 0
                    ? getResources().getQuantityString(R.plurals.importados, result.imported, result.imported) : "";
            if (!result.errors.isEmpty()) msg = (msg + "\n" + String.join("\n", result.errors)).trim();
            Snackbar.make(findViewById(R.id.fragment_container), msg, Snackbar.LENGTH_LONG)
                    .setAnchorView(nav).show();
            library.consumeImportResult();
        });

        nav = findViewById(R.id.bottom_nav);
        nav.setOnItemSelectedListener(item -> {
            show(fragmentFor(item.getItemId()));
            return true;
        });
        if (savedInstanceState == null) nav.setSelectedItemId(R.id.nav_inicio);
    }

    public void selectTab(int menuId) {
        nav.setSelectedItemId(menuId);
    }

    // Abre o seletor de PDFs
    public void openImporter() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                && ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
            // Pede permissão de notificação
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS);
        } else {
            picker.launch(new String[]{"application/pdf"});
        }
    }

    private void onPdfsPicked(List<android.net.Uri> uris) {
        if (uris == null || uris.isEmpty()) return;
        Snackbar.make(findViewById(R.id.fragment_container),
                getResources().getQuantityString(R.plurals.importando, uris.size(), uris.size()),
                Snackbar.LENGTH_SHORT).setAnchorView(nav).show();
        library.importBooks(uris);
    }

    private Fragment fragmentFor(int id) {
        if (id == R.id.nav_biblioteca) return new LibraryFragment();
        if (id == R.id.nav_conversas) return new HistoryFragment();
        if (id == R.id.nav_ajustes) return new SettingsFragment();
        return new HomeFragment();
    }

    private void show(Fragment f) {
        getSupportFragmentManager().beginTransaction()
                .setCustomAnimations(android.R.anim.fade_in, android.R.anim.fade_out)
                .replace(R.id.fragment_container, f)
                .commit();
    }
}
