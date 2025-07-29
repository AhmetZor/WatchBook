package com.example.watchbook.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(
    tableName = "movies",
    primaryKeys = ["id", "category"]      // composite key
)
data class MovieEntity(
    val id: Int,                          // ← no @PrimaryKey annotation
    val category: String,
    val title: String,
    val posterPath: String?,
    val overview: String?,
    val releaseDate: String?,
    val pageOrder: Long = System.currentTimeMillis(), // Track insertion order for proper pagination
    val isWatched: Boolean = false        // Track if user has marked this movie as watched (stamp collected)
)
