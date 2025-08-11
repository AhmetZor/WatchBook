package com.example.watchbook.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import com.example.watchbook.data.local.dao.MovieStatusDao
import com.example.watchbook.data.local.entity.MovieStatusEntity

@Database(
    entities = [MovieStatusEntity::class],
    version = 8,
    exportSchema = false
)
@TypeConverters(WatchStateConverters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun movieStatusDao(): MovieStatusDao
}
