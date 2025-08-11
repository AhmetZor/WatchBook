package com.example.watchbook.domain.model

import com.example.watchbook.data.local.entity.WatchState

data class Movie(
    val id: Int,
    val title: String,
    val posterPath: String?,
    val backdropPath: String?,
    val overview: String?,
    val releaseDate: String?,
    val genreIds: List<Int> = emptyList(),
    val voteAverage: Double? = null,
    val isWatched: Boolean = false,
    val watchState: WatchState = WatchState.NONE
)
