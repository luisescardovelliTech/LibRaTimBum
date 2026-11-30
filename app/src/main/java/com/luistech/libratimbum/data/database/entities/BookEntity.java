package com.luistech.libratimbum.data.database.entities;

import androidx.annotation.NonNull;
import androidx.room.ColumnInfo;
import androidx.room.Entity;
import androidx.room.Index;
import androidx.room.PrimaryKey;

import com.luistech.libratimbum.domain.model.ProcessingStatus;

@Entity(tableName = "books", indices = {@Index("processing_status")})
public class BookEntity {

    @PrimaryKey(autoGenerate = true)
    public long id;

    @NonNull
    public String title = "";

    public String author;

    public String description;

    @ColumnInfo(name = "file_name")
    public String fileName;

    @ColumnInfo(name = "file_path")
    public String filePath;

    @ColumnInfo(name = "file_size")
    public long fileSize;

    @ColumnInfo(name = "page_count")
    public int pageCount;

    @ColumnInfo(name = "cover_path")
    public String coverPath;

    @NonNull
    @ColumnInfo(name = "processing_status")
    public ProcessingStatus processingStatus = ProcessingStatus.PENDING;

    @ColumnInfo(name = "processing_error")
    public String processingError;

    // Progresso de 0 a 100
    public int progress;

    @ColumnInfo(name = "created_at")
    public long createdAt;

    @ColumnInfo(name = "updated_at")
    public long updatedAt;
}
