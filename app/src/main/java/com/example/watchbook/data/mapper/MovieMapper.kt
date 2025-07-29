package com.example.watchbook.data.mapper

import com.example.watchbook.data.remote.dto.MovieDto
import com.example.watchbook.domain.model.Movie

fun MovieDto.toDomain(): Movie =
    Movie(
        id = id,
        title = title,
        posterPath = posterPath,
        overview = overview,
        releaseDate = releaseDate
    )
