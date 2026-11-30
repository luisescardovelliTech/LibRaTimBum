package com.luistech.libratimbum.ui.bookdetails;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.luistech.libratimbum.GatoApp;
import com.luistech.libratimbum.data.database.entities.BookEntity;
import com.luistech.libratimbum.data.repository.BookRepository;

import java.util.List;

public class BookDetailViewModel extends ViewModel {

    public static class SearchResult {
        public final String query;
        public final List<BookRepository.SearchHit> hits;

        SearchResult(String query, List<BookRepository.SearchHit> hits) {
            this.query = query;
            this.hits = hits;
        }
    }

    private final GatoApp app = GatoApp.get();
    private final MutableLiveData<int[]> stats = new MutableLiveData<>();
    private final MutableLiveData<SearchResult> search = new MutableLiveData<>();
    private LiveData<BookEntity> book;
    private long bookId;

    public LiveData<BookEntity> book(long id) {
        if (book == null) {
            bookId = id;
            book = app.books.observeBook(id);
        }
        return book;
    }

    public LiveData<int[]> stats() {
        return stats;
    }

    public LiveData<SearchResult> searchResult() {
        return search;
    }

    public void consumeSearch() {
        search.setValue(null);
    }

    public void refreshStats() {
        app.io.execute(() -> stats.postValue(app.books.indexStats(bookId)));
    }

    public void search(String query) {
        app.io.execute(() -> search.postValue(new SearchResult(query, app.books.searchInBook(bookId, query))));
    }

    public void reprocess() {
        app.io.execute(() -> app.books.reprocess(bookId));
    }

    public void delete(Runnable onDone) {
        app.io.execute(() -> {
            app.books.delete(bookId);
            onDone.run();
        });
    }
}
