package com.example.watchbook.domain.model

import com.example.watchbook.data.local.entity.WatchState

data class MovieDetails(
    val id: Int,
    val title: String,
    val posterPath: String?,
    val backdropPath: String?,
    val overview: String?,
    val releaseDate: String?,
    val runtime: Int?,
    val genres: List<Genre>,
    val voteAverage: Double,
    val voteCount: Int,
    val tagline: String?,
    val budget: Long,
    val revenue: Long,
    val status: String,
    val originalLanguage: String,
    val originalTitle: String,
    val adult: Boolean,
    val video: Boolean,
    val homepage: String?,
    val imdbId: String?,
    val productionCompanies: List<ProductionCompany>,
    val isWatched: Boolean = false,
    val watchState: WatchState = WatchState.NONE,
    val originalLanguageCode: String = originalLanguage,
    val userRegionProviders: WatchProviders? = null
)

data class Genre(
    val id: Int,
    val name: String
)

data class ProductionCompany(
    val id: Int,
    val name: String,
    val logoPath: String?,
    val originCountry: String
)

data class WatchProviders(
    val link: String?,
    val flatrate: List<WatchProvider>,
    val rent: List<WatchProvider>,
    val buy: List<WatchProvider>
)

data class WatchProvider(
    val id: Int,
    val name: String,
    val logoPath: String?,
    val displayPriority: Int
)