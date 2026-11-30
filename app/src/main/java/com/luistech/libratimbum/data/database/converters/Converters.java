package com.luistech.libratimbum.data.database.converters;

import androidx.room.TypeConverter;

import com.luistech.libratimbum.domain.model.ProcessingStatus;

public class Converters {

    @TypeConverter
    public static String fromStatus(ProcessingStatus status) {
        return status == null ? null : status.name();
    }

    @TypeConverter
    public static ProcessingStatus toStatus(String value) {
        if (value == null) return null;
        try {
            return ProcessingStatus.valueOf(value);
        } catch (IllegalArgumentException e) {
            return ProcessingStatus.FAILED;
        }
    }
}
