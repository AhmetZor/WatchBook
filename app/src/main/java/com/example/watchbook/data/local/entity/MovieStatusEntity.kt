package com.example.watchbook.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

enum class WatchState {
    WATCHED,        // User has watched the movie
    WILL_WATCH,     // User wants to watch the movie
    NOT_INTERESTED, // User is not interested in the movie
    NONE           // No state set (default)
}

@Entity(tableName = "movie_status")
data class MovieStatusEntity(
    @PrimaryKey
    val movieId: Int,
    val watchState: WatchState = WatchState.WATCHED, // Requires TypeConverter
    val watchedAt: Long = System.currentTimeMillis() // Track when the movie was marked
)
