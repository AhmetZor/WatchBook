package com.example.watchbook.data.remote.dto

import com.google.gson.annotations.SerializedName

/**
 * DTOs for search and discovery API responses
 */

data class SearchMovieDto(
    val id: Int,
    val title: String,
    @SerializedName("poster_path") val posterPath: String?,
    @SerializedName("backdrop_path") val backdropPath: String?,
    val overview: String?,
    @SerializedName("release_date") val releaseDate: String?,
    @SerializedName("vote_average") val voteAverage: Double,
    @SerializedName("vote_count") val voteCount: Int,
    @SerializedName("popularity") val popularity: Double,
    @SerializedName("genre_ids") val genreIds: List<Int>?,
    @SerializedName("original_language") val originalLanguage: String,
    @SerializedName("original_title") val originalTitle: String,
    val adult: Boolean,
    val video: Boolean
)

data class DiscoverMovieDto(
    val id: Int,
    val title: String,
    @SerializedName("poster_path") val posterPath: String?,
    @SerializedName("backdrop_path") val backdropPath: String?,
    val overview: String?,
    @SerializedName("release_date") val releaseDate: String?,
    @SerializedName("vote_average") val voteAverage: Double,
    @SerializedName("vote_count") val voteCount: Int,
    @SerializedName("popularity") val popularity: Double,
    @SerializedName("genre_ids") val genreIds: List<Int>?,
    @SerializedName("original_language") val originalLanguage: String,
    @SerializedName("original_title") val originalTitle: String,
    val adult: Boolean,
    val video: Boolean,
    // Additional fields available in discover
    val runtime: Int? = null,
    val revenue: Long = 0,
    val budget: Long = 0
)

data class WatchProvidersResponseDto(
    val id: Int,
    val results: Map<String, CountryProvidersDto> // Country code to providers
)

data class CountryProvidersDto(
    val link: String?,
    @SerializedName("flatrate") val flatrate: List<ProviderDto>? = null,
    @SerializedName("rent") val rent: List<ProviderDto>? = null,
    @SerializedName("buy") val buy: List<ProviderDto>? = null
) {
    fun getAllProviders(): List<ProviderDto> {
        return (flatrate.orEmpty() + rent.orEmpty() + buy.orEmpty()).distinctBy { it.providerId }
    }
}

data class ProviderDto(
    @SerializedName("logo_path") val logoPath: String,
    @SerializedName("provider_id") val providerId: Int,
    @SerializedName("provider_name") val providerName: String,
    @SerializedName("display_priority") val displayPriority: Int
)

data class GenresResponseDto(
    val genres: List<GenreDto>
)