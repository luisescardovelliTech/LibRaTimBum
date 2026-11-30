package com.luistech.libratimbum.data.database.dao;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.Query;
import androidx.room.Update;

import com.luistech.libratimbum.data.database.entities.BookEntity;
import com.luistech.libratimbum.domain.model.ProcessingStatus;

import java.util.List;

@Dao
public interface BookDao {

    @Insert
    long insert(BookEntity book);

    @Update
    void update(BookEntity book);

    @Query("SELECT * FROM books ORDER BY created_at DESC")
    LiveData<List<BookEntity>> observeAll();

    @Query("SELECT * FROM books WHERE id = :id")
    LiveData<BookEntity> observe(long id);

    @Query("SELECT * FROM books WHERE id = :id")
    BookEntity get(long id);

    @Query("SELECT * FROM books ORDER BY title COLLATE NOCASE")
    List<BookEntity> getAll();

    @Query("SELECT * FROM books WHERE id IN (:ids)")
    List<BookEntity> getByIds(List<Long> ids);

    @Query("SELECT * FROM books WHERE processing_status NOT IN ('PROCESSED', 'FAILED')")
    List<BookEntity> getUnfinished();

    @Query("UPDATE books SET processing_status = :status, progress = :progress, "
            + "processing_error = :error, updated_at = :now WHERE id = :id")
    void setStatus(long id, ProcessingStatus status, int progress, String error, long now);

    @Query("DELETE FROM books WHERE id = :id")
    void delete(long id);

    @Query("DELETE FROM books")
    void deleteAll();
}
