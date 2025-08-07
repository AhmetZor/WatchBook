package com.example.watchbook.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

enum class WatchState {
    WATCHED,        // User has watched the movie
    WILL_WATCH,     // User wants to watch the movie
    NOT_INTERESTED, // User is not interested in the movie
    NONE           // No state set (default)
}

@Entity(tableName = "watched_movies")
data class WatchedMovieEntity(
    @PrimaryKey
    val movieId: Int,
    val watchState: WatchState = WatchState.WATCHED, // Default to WATCHED for backward compatibility
    val watchedAt: Long = System.currentTimeMillis() // Track when the movie was marked
)