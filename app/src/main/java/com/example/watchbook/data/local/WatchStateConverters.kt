package com.example.watchbook.data.local

import androidx.room.TypeConverter
import com.example.watchbook.data.local.entity.WatchState

/**
 * Room type converters for persisting [WatchState] enum as TEXT.
 */
object WatchStateConverters {
    @TypeConverter
    @JvmStatic
    fun fromString(value: String?): WatchState {
        if (value.isNullOrBlank()) return WatchState.NONE
        return try {
            WatchState.valueOf(value)
        } catch (_: Exception) {
            WatchState.NONE
        }
    }

    @TypeConverter
    @JvmStatic
    fun toString(state: WatchState?): String {
        return (state ?: WatchState.NONE).name
    }
}



