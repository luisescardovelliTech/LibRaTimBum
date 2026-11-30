package com.luistech.libratimbum.data.database.entities;

import androidx.room.Entity;
import androidx.room.Fts4;
import androidx.room.FtsOptions;

// Índice de busca por palavras
@Fts4(contentEntity = ChunkEntity.class,
        tokenizer = FtsOptions.TOKENIZER_UNICODE61,
        tokenizerArgs = {"remove_diacritics=1"})
@Entity(tableName = "book_chunks_fts")
public class ChunkFts {
    public String content;
}
