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
        backdropPath = backdropPath,
        overview = overview,
        releaseDate = releaseDate,
        genreIds = emptyList(), // MovieDto doesn't have genre IDs, only MovieDetails does
        isWatched = false // New movies from API are not watched by default
    )

fun MovieEntity.toDomain(isWatched: Boolean = false) = Movie(
    id = id,
    title = title,
    posterPath = posterPath,
    backdropPath = backdropPath,
    overview = overview,
    releaseDate = releaseDate,
    genreIds = emptyList(), // Entity doesn't store genre IDs yet
    isWatched = isWatched
)

fun Movie.toEntity(category: MovieCategory, pageOrder: Long = System.currentTimeMillis()) = MovieEntity(
    id, category.path, title, posterPath, backdropPath, overview, releaseDate, pageOrder
)

fun MovieDto.toEntity(category: MovieCategory, pageOrder: Long = System.currentTimeMillis()) = MovieEntity(
    id          = id,
    category    = category.path,
    title       = title,
    posterPath  = posterPath,
    backdropPath = backdropPath,
    overview    = overview,
    releaseDate = releaseDate,
    pageOrder   = pageOrder
)
