package com.example.watchbook.data.mapper

import com.example.watchbook.data.local.entity.MovieEntity
import com.example.watchbook.data.remote.dto.MovieDto
import com.example.watchbook.domain.model.Movie
import com.example.watchbook.domain.model.MovieCategory

fun MovieDto.toDomain(): Movie =
    Movie(
        id = id,
        title = title,
        posterPath = posterPath,
        overview = overview,
        releaseDate = releaseDate,
        isWatched = false // New movies from API are not watched by default
    )

fun MovieEntity.toDomain(isWatched: Boolean = false) = Movie(
    id = id,
    title = title,
    posterPath = posterPath,
    overview = overview,
    releaseDate = releaseDate,
    isWatched = isWatched
)

fun Movie.toEntity(category: MovieCategory, pageOrder: Long = System.currentTimeMillis()) = MovieEntity(
    id, category.path, title, posterPath, overview, releaseDate, pageOrder
)

fun MovieDto.toEntity(category: MovieCategory, pageOrder: Long = System.currentTimeMillis()) = MovieEntity(
    id          = id,
    category    = category.path,
    title       = title,
    posterPath  = posterPath,
    overview    = overview,
    releaseDate = releaseDate,
    pageOrder   = pageOrder
)
