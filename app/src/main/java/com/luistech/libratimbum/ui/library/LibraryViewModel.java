package com.luistech.libratimbum.ui.library;

import android.net.Uri;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MediatorLiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.luistech.libratimbum.GatoApp;
import com.luistech.libratimbum.data.database.entities.BookEntity;
import com.luistech.libratimbum.data.repository.BookRepository;
import com.luistech.libratimbum.domain.model.ProcessingStatus;
import com.luistech.libratimbum.utils.TextNormalizer;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

// Lista, filtros e importação
public class LibraryViewModel extends ViewModel {
    public enum Filter {ALL, READY, WORKING, FAILED}

    public enum Sort {RECENT, TITLE, AUTHOR}

    // Resultado da importação
    public static class ImportResult {
        public final int imported;
        public final List<String> errors;

        ImportResult(int imported, List<String> errors) {
            this.imported = imported;
            this.errors = errors;
        }
    }

    private final GatoApp app = GatoApp.get();
    private final BookRepository repo = app.books;
    private final LiveData<List<BookEntity>> books = repo.observeBooks();
    private final MediatorLiveData<List<BookEntity>> filtered = new MediatorLiveData<>();
    private final MutableLiveData<ImportResult> importResult = new MutableLiveData<>();
    private final MutableLiveData<Boolean> gridMode = new MutableLiveData<>(true);

    private String query = "";
    private Filter filter = Filter.ALL;
    private Sort sort = Sort.RECENT;

    public LibraryViewModel() {
        filtered.addSource(books, list -> apply());
    }

    public LiveData<List<BookEntity>> books() {
        return books;
    }

    public LiveData<List<BookEntity>> filteredBooks() {
        return filtered;
    }

    public LiveData<ImportResult> importResult() {
        return importResult;
    }

    public LiveData<Boolean> gridMode() {
        return gridMode;
    }

    public void consumeImportResult() {
        importResult.setValue(null);
    }

    public void toggleLayout() {
        gridMode.setValue(!Boolean.TRUE.equals(gridMode.getValue()));
    }

    public void setQuery(String q) {
        query = TextNormalizer.fold(q).trim();
        apply();
    }

    public void setFilter(Filter f) {
        filter = f;
        apply();
    }

    public Sort cycleSort() {
        sort = Sort.values()[(sort.ordinal() + 1) % Sort.values().length];
        apply();
        return sort;
    }

    public Sort sort() {
        return sort;
    }

    public void importBooks(List<Uri> uris) {
        if (uris == null || uris.isEmpty()) return;
        app.io.execute(() -> {
            int ok = 0;
            List<String> errors = new ArrayList<>();
            for (Uri uri : uris) {
                try {
                    repo.importBook(uri);
                    ok++;
                } catch (BookRepository.ImportException e) {
                    errors.add(e.getMessage());
                }
            }
            importResult.postValue(new ImportResult(ok, errors));
        });
    }

    private void apply() {
        List<BookEntity> all = books.getValue();
        if (all == null) return;
        List<BookEntity> out = new ArrayList<>();
        for (BookEntity b : all) {
            if (!matchesFilter(b)) continue;
            if (!query.isEmpty() && !TextNormalizer.fold(b.title).contains(query)
                    && !TextNormalizer.fold(b.author).contains(query)) continue;
            out.add(b);
        }
        Comparator<BookEntity> cmp;
        switch (sort) {
            case TITLE:
                cmp = (a, b) -> TextNormalizer.fold(a.title).compareTo(TextNormalizer.fold(b.title));
                break;
            case AUTHOR:
                cmp = (a, b) -> TextNormalizer.fold(a.author == null ? "~" : a.author)
                        .compareTo(TextNormalizer.fold(b.author == null ? "~" : b.author));
                break;
            default:
                cmp = (a, b) -> Long.compare(b.createdAt, a.createdAt);
        }
        Collections.sort(out, cmp);
        filtered.setValue(out);
    }

    private boolean matchesFilter(BookEntity b) {
        switch (filter) {
            case READY:
                return b.processingStatus == ProcessingStatus.PROCESSED;
            case WORKING:
                return b.processingStatus.isWorking();
            case FAILED:
                return b.processingStatus == ProcessingStatus.FAILED;
            default:
                return true;
        }
    }
}
