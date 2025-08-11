package com.example.watchbook.data.mapper

import com.example.watchbook.data.local.entity.WatchState
import com.example.watchbook.data.remote.dto.MovieDto
import com.example.watchbook.domain.model.Movie

fun MovieDto.toDomain(): Movie =
    Movie(
        id = id,
        title = title,
        posterPath = posterPath,
        backdropPath = backdropPath,
        overview = overview,
        releaseDate = releaseDate,
        genreIds = genreIds ?: emptyList(),
        voteAverage = voteAverage,
        isWatched = false, // default
        watchState = WatchState.NONE
    )
