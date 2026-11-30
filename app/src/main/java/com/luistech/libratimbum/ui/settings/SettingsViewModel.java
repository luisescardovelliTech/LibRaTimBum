package com.luistech.libratimbum.ui.settings;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.luistech.libratimbum.GatoApp;
import com.luistech.libratimbum.R;
import com.luistech.libratimbum.data.settings.AppSettings;

public class SettingsViewModel extends ViewModel {
    private final GatoApp app = GatoApp.get();
    private final AppSettings settings = app.settings;
    private final MutableLiveData<Boolean> loading = new MutableLiveData<>(false);
    private final MutableLiveData<String> message = new MutableLiveData<>();
    private final MutableLiveData<Integer> revision = new MutableLiveData<>(0);

    public LiveData<Boolean> loading() {
        return loading;
    }

    public LiveData<String> message() {
        return message;
    }

    // Avisa a tela para recarregar
    public LiveData<Integer> revision() {
        return revision;
    }

    public AppSettings settings() {
        return settings;
    }

    public void consumeMessage() {
        message.setValue(null);
    }

    // Conta Google logada
    public String cloudAccount() {
        return app.cloud.account();
    }

    public void signInWithGoogle(String idToken) {
        loading.setValue(true);
        app.cloud.signIn(idToken).addOnCompleteListener(task -> {
            loading.setValue(false);
            if (task.isSuccessful()) {
                message.setValue(app.getString(R.string.config_login_ok));
            } else {
                String why = task.getException() == null ? "" : task.getException().getLocalizedMessage();
                message.setValue(app.getString(R.string.config_login_falhou, why));
            }
            bump();
        });
    }

    public void signOut() {
        app.cloud.signOut();
        bump();
    }

    public void signInFailed(String reason) {
        message.setValue(app.getString(R.string.config_login_falhou, reason));
    }

    public void saveSearchParams(int chunk, int overlap, int topK) {
        settings.setSearchParams(chunk, overlap, topK);
        message.setValue(app.getString(R.string.config_parametros_ok));
        bump();
    }

    public void deleteConversations() {
        app.io.execute(() -> {
            app.chats.deleteAll();
            message.postValue(app.getString(R.string.config_apagado));
        });
    }

    public void deleteBooks() {
        app.io.execute(() -> {
            app.books.deleteAll();
            message.postValue(app.getString(R.string.config_apagado));
        });
    }

    private void bump() {
        Integer r = revision.getValue();
        revision.setValue(r == null ? 1 : r + 1);
    }
}
