package com.example.watchbook.domain.model

data class Movie(
    val id: Int,
    val title: String,
    val posterPath: String?,
    val backdropPath: String?,
    val overview: String?,
    val releaseDate: String?,
    val genreIds: List<Int> = emptyList(),
    val isWatched: Boolean = false
)
