package com.luistech.libratimbum.data.database.dao;

import androidx.room.ColumnInfo;
import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.Query;

import com.luistech.libratimbum.data.database.entities.ChunkEntity;

import java.util.List;

@Dao
public interface ChunkDao {

    // Trecho sem o vetor
    class ChunkHit {
        public long id;
        @ColumnInfo(name = "book_id")
        public long bookId;
        @ColumnInfo(name = "chunk_index")
        public int chunkIndex;
        @ColumnInfo(name = "page_start")
        public int pageStart;
        @ColumnInfo(name = "page_end")
        public int pageEnd;
        public String chapter;
        public String content;
    }

    class VectorRow {
        public long id;
        public byte[] embedding;
    }

    @Insert
    void insertAll(List<ChunkEntity> chunks);

    @Query("DELETE FROM book_chunks WHERE book_id = :bookId")
    void deleteForBook(long bookId);

    @Query("SELECT COUNT(*) FROM book_chunks WHERE book_id = :bookId")
    int countForBook(long bookId);

    @Query("SELECT COUNT(*) FROM book_chunks WHERE book_id = :bookId "
            + "AND embedding IS NOT NULL AND embedding_model = :model")
    int countEmbedded(long bookId, String model);

    @Query("SELECT COUNT(*) FROM book_chunks WHERE embedding IS NOT NULL AND embedding_model = :model")
    int countEmbeddedAll(String model);

    @Query("SELECT * FROM book_chunks WHERE book_id = :bookId "
            + "AND (embedding IS NULL OR embedding_model IS NULL OR embedding_model != :model) "
            + "ORDER BY chunk_index LIMIT :limit")
    List<ChunkEntity> pendingEmbedding(long bookId, String model, int limit);

    @Query("UPDATE book_chunks SET embedding = :embedding, embedding_model = :model, "
            + "embedding_dimension = :dimension, embedded_at = :now WHERE id = :id")
    void setEmbedding(long id, byte[] embedding, String model, int dimension, long now);

    @Query("SELECT id, embedding FROM book_chunks WHERE book_id = :bookId "
            + "AND embedding_model = :model AND embedding_dimension = :dimension")
    List<VectorRow> vectors(long bookId, String model, int dimension);

    @Query("SELECT DISTINCT book_id FROM book_chunks")
    List<Long> booksWithChunks();

    @Query("SELECT book_chunks.id, book_chunks.book_id, book_chunks.chunk_index, book_chunks.page_start, "
            + "book_chunks.page_end, book_chunks.chapter, book_chunks.content FROM book_chunks "
            + "JOIN book_chunks_fts ON book_chunks.id = book_chunks_fts.rowid "
            + "WHERE book_chunks_fts MATCH :query LIMIT :limit")
    List<ChunkHit> searchAll(String query, int limit);

    @Query("SELECT book_chunks.id, book_chunks.book_id, book_chunks.chunk_index, book_chunks.page_start, "
            + "book_chunks.page_end, book_chunks.chapter, book_chunks.content FROM book_chunks "
            + "JOIN book_chunks_fts ON book_chunks.id = book_chunks_fts.rowid "
            + "WHERE book_chunks_fts MATCH :query AND book_chunks.book_id = :bookId LIMIT :limit")
    List<ChunkHit> searchInBook(String query, long bookId, int limit);

    @Query("SELECT id, book_id, chunk_index, page_start, page_end, chapter, content "
            + "FROM book_chunks WHERE id IN (:ids)")
    List<ChunkHit> getByIds(List<Long> ids);

    @Query("SELECT id, book_id, chunk_index, page_start, page_end, chapter, content "
            + "FROM book_chunks WHERE book_id = :bookId ORDER BY chunk_index LIMIT :limit")
    List<ChunkHit> firstChunks(long bookId, int limit);
}
