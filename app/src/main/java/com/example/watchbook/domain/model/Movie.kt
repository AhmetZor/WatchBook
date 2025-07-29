package com.example.watchbook.domain.model

data class Movie(
    val id: Int,
    val title: String,
    val posterPath: String?,
    val overview: String?,
    val releaseDate: String?,
    val isWatched: Boolean = false  // Track if user has marked this movie as watched
)
