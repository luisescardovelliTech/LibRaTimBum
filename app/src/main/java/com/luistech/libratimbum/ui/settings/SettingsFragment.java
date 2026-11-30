package com.luistech.libratimbum.ui.settings;

import android.content.pm.PackageManager;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.credentials.Credential;
import androidx.credentials.CredentialManager;
import androidx.credentials.CredentialManagerCallback;
import androidx.credentials.CustomCredential;
import androidx.credentials.GetCredentialRequest;
import androidx.credentials.GetCredentialResponse;
import androidx.credentials.exceptions.GetCredentialCancellationException;
import androidx.credentials.exceptions.GetCredentialException;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;

import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption;
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.snackbar.Snackbar;
import com.luistech.libratimbum.R;
import com.luistech.libratimbum.data.settings.AppSettings;

public class SettingsFragment extends Fragment {
    private SettingsViewModel vm;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_settings, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        vm = new ViewModelProvider(this).get(SettingsViewModel.class);
        AppSettings s = vm.settings();

        EditText chunk = view.findViewById(R.id.chunk);
        EditText overlap = view.findViewById(R.id.overlap);
        EditText topK = view.findViewById(R.id.topk);
        View loading = view.findViewById(R.id.carregando);
        TextView cloudStatus = view.findViewById(R.id.nuvem_status);
        View signIn = view.findViewById(R.id.btn_entrar_google);
        View signOut = view.findViewById(R.id.btn_sair_google);

        vm.revision().observe(getViewLifecycleOwner(), r -> {
            String account = vm.cloudAccount();
            cloudStatus.setText(account == null ? getString(R.string.config_nuvem_desconectado)
                    : getString(R.string.config_nuvem_conectado, account));
            signIn.setVisibility(account == null ? View.VISIBLE : View.GONE);
            signOut.setVisibility(account == null ? View.GONE : View.VISIBLE);
            chunk.setText(String.valueOf(s.getChunkSize()));
            overlap.setText(String.valueOf(s.getChunkOverlap()));
            topK.setText(String.valueOf(s.getTopK()));
        });
        vm.loading().observe(getViewLifecycleOwner(), l ->
                loading.setVisibility(Boolean.TRUE.equals(l) ? View.VISIBLE : View.INVISIBLE));
        vm.message().observe(getViewLifecycleOwner(), m -> {
            if (m == null) return;
            Snackbar.make(view, m, Snackbar.LENGTH_LONG).show();
            vm.consumeMessage();
        });
        signIn.setOnClickListener(v -> signInWithGoogle());
        signOut.setOnClickListener(v -> vm.signOut());
        view.findViewById(R.id.btn_salvar_parametros).setOnClickListener(v ->
                vm.saveSearchParams(number(chunk, AppSettings.DEFAULT_CHUNK_SIZE),
                        number(overlap, AppSettings.DEFAULT_CHUNK_OVERLAP),
                        number(topK, AppSettings.DEFAULT_TOP_K)));
        view.findViewById(R.id.btn_apagar_conversas).setOnClickListener(v ->
                confirm(R.string.config_apagar_conversas, R.string.config_apagar_conversas_msg, vm::deleteConversations));
        view.findViewById(R.id.btn_apagar_livros).setOnClickListener(v ->
                confirm(R.string.config_apagar_livros, R.string.config_apagar_livros_msg, vm::deleteBooks));

        TextView version = view.findViewById(R.id.versao);
        try {
            String name = requireContext().getPackageManager()
                    .getPackageInfo(requireContext().getPackageName(), 0).versionName;
            version.setText(getString(R.string.config_versao, name));
        } catch (PackageManager.NameNotFoundException e) {
            version.setVisibility(View.GONE);
        }
    }

    // Login com Google
    private void signInWithGoogle() {
        GetCredentialRequest request = new GetCredentialRequest.Builder()
                .addCredentialOption(new GetSignInWithGoogleOption.Builder(
                        getString(R.string.default_web_client_id)).build())
                .build();
        CredentialManager.Companion.create(requireContext()).getCredentialAsync(requireActivity(), request, null,
                ContextCompat.getMainExecutor(requireContext()),
                new CredentialManagerCallback<GetCredentialResponse, GetCredentialException>() {
                    @Override
                    public void onResult(GetCredentialResponse response) {
                        Credential c = response.getCredential();
                        if (c instanceof CustomCredential
                                && GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL.equals(c.getType())) {
                            vm.signInWithGoogle(GoogleIdTokenCredential.Companion.createFrom(c.getData()).getIdToken());
                        } else {
                            vm.signInFailed("credencial inesperada");
                        }
                    }

                    @Override
                    public void onError(@NonNull GetCredentialException e) {
                        if (!(e instanceof GetCredentialCancellationException)) {
                            vm.signInFailed(String.valueOf(e.getMessage()));
                        }
                    }
                });
    }

    private void confirm(int title, int message, Runnable action) {
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(title)
                .setMessage(message)
                .setPositiveButton(R.string.apagar, (d, w) -> action.run())
                .setNegativeButton(R.string.cancelar, null)
                .show();
    }

    private static int number(EditText field, int fallback) {
        try {
            return Integer.parseInt(field.getText().toString().trim());
        } catch (NumberFormatException e) {
            return fallback;
        }
    }
}
