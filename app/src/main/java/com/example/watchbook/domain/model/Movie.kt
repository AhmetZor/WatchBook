package com.example.watchbook.domain.model

import com.example.watchbook.domain.model.WatchState

data class Movie(
    val id: Int,
    val title: String,
    val posterPath: String?,
    val backdropPath: String?,
    val overview: String?,
    val releaseDate: String?,
    val genreIds: List<Int> = emptyList(),
    val voteAverage: Double? = null,
    val watchState: WatchState = WatchState.NONE
)
