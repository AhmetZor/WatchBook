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
        isWatched = false  // New movies from API are not watched yet
    )

fun MovieEntity.toDomain() = Movie(
    id = id,
    title = title, 
    posterPath = posterPath, 
    overview = overview, 
    releaseDate = releaseDate,
    isWatched = isWatched  // Preserve watched status from database
)

fun Movie.toEntity(category: MovieCategory, pageOrder: Long = System.currentTimeMillis()) = MovieEntity(
    id = id,
    category = category.path,
    title = title,
    posterPath = posterPath,
    overview = overview,
    releaseDate = releaseDate,
    pageOrder = pageOrder,
    isWatched = isWatched  // Preserve watched status when converting to entity
)

fun MovieDto.toEntity(category: MovieCategory, pageOrder: Long = System.currentTimeMillis()) = MovieEntity(
    id          = id,
    category    = category.path,
    title       = title,
    posterPath  = posterPath,
    overview    = overview,
    releaseDate = releaseDate,
    pageOrder   = pageOrder,
    isWatched   = false     // New movies from API are not watched yet
)
