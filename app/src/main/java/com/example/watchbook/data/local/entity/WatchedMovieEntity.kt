package com.example.watchbook.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "watched_movies")
data class WatchedMovieEntity(
    @PrimaryKey
    val movieId: Int,
    val watchedAt: Long = System.currentTimeMillis() // Track when the movie was marked as watched
)