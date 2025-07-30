package com.example.watchbook.data.local      // ← match your other local‑layer files

import androidx.room.Database
import androidx.room.RoomDatabase
import com.example.watchbook.data.local.dao.MovieDao
import com.example.watchbook.data.local.dao.RemoteKeysDao
import com.example.watchbook.data.local.dao.WatchedMovieDao
import com.example.watchbook.data.local.entity.MovieEntity
import com.example.watchbook.data.local.entity.RemoteKeys
import com.example.watchbook.data.local.entity.WatchedMovieEntity

@Database(
    entities = [MovieEntity::class, RemoteKeys::class, WatchedMovieEntity::class],
    version = 3, // Bumped version due to new WatchedMovieEntity table
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun movieDao(): MovieDao
    abstract fun remoteKeysDao(): RemoteKeysDao
    abstract fun watchedMovieDao(): WatchedMovieDao
}
