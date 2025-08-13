package com.example.watchbook.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.watchbook.domain.model.WatchState

@Entity(tableName = "movie_status")
data class MovieStatusEntity(
    @PrimaryKey
    val movieId: Int,
    val watchState: WatchState = WatchState.WATCHED,
    val watchedAt: Long = System.currentTimeMillis()
)
