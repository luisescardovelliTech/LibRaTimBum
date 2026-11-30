package com.luistech.libratimbum.data.database;

import androidx.room.Database;
import androidx.room.RoomDatabase;
import androidx.room.TypeConverters;

import com.luistech.libratimbum.data.database.converters.Converters;
import com.luistech.libratimbum.data.database.dao.BookDao;
import com.luistech.libratimbum.data.database.dao.ChatDao;
import com.luistech.libratimbum.data.database.dao.ChunkDao;
import com.luistech.libratimbum.data.database.entities.BookEntity;
import com.luistech.libratimbum.data.database.entities.ChunkEntity;
import com.luistech.libratimbum.data.database.entities.ChunkFts;
import com.luistech.libratimbum.data.database.entities.ConversationEntity;
import com.luistech.libratimbum.data.database.entities.MessageEntity;
import com.luistech.libratimbum.data.database.entities.MessageSourceEntity;

@Database(entities = {
        BookEntity.class,
        ChunkEntity.class,
        ChunkFts.class,
        ConversationEntity.class,
        MessageEntity.class,
        MessageSourceEntity.class
}, version = 1, exportSchema = false)
@TypeConverters(Converters.class)
public abstract class AppDatabase extends RoomDatabase {
    public static final String NAME = "biblioteca_gato.db";

    public abstract BookDao bookDao();

    public abstract ChunkDao chunkDao();

    public abstract ChatDao chatDao();
}
