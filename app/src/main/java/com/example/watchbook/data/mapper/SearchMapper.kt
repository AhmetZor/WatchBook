package com.example.watchbook.data.mapper

import com.example.watchbook.data.remote.dto.DiscoverMovieDto
import com.example.watchbook.data.remote.dto.GenresResponseDto
import com.example.watchbook.data.remote.dto.PagedResponseDto
import com.example.watchbook.data.remote.dto.ProviderDto
import com.example.watchbook.data.remote.dto.SearchMovieDto
import com.example.watchbook.data.remote.dto.WatchProvidersResponseDto
import com.example.watchbook.domain.model.Genre
import com.example.watchbook.domain.model.Movie
import com.example.watchbook.domain.model.SearchFilters
import com.example.watchbook.domain.model.SearchResult
import com.example.watchbook.domain.model.StreamingProvider

/**
 * Mappers for search-related DTOs to domain models
 */

fun SearchMovieDto.toDomain(isWatched: Boolean = false): Movie {
    return Movie(
        id = id,
        title = title,
        posterPath = posterPath,
        backdropPath = backdropPath,
        overview = overview,
        releaseDate = releaseDate,
        genreIds = genreIds ?: emptyList(),
        voteAverage = voteAverage,
        isWatched = isWatched
    )
}

fun DiscoverMovieDto.toDomain(isWatched: Boolean = false): Movie {
    return Movie(
        id = id,
        title = title,
        posterPath = posterPath,
        backdropPath = backdropPath,
        overview = overview,
        releaseDate = releaseDate,
        genreIds = genreIds ?: emptyList(),
        voteAverage = voteAverage,
        isWatched = isWatched
    )
}

fun WatchProvidersResponseDto.toDomain(countryCode: String = "US"): List<StreamingProvider> {
    val countryProviders = results[countryCode] ?: return emptyList()
    return countryProviders.getAllProviders().map { it.toDomain() }
}

fun ProviderDto.toDomain(): StreamingProvider {
    return StreamingProvider(
        id = providerId,
        name = providerName,
        logoPath = logoPath
    )
}

fun GenresResponseDto.toDomain(): List<Genre> {
    return genres.map { Genre(it.id, it.name) }
}

/**
 * Extension functions for converting search results to domain models
 */
fun PagedResponseDto<SearchMovieDto>.searchToDomain(watchedMovieIds: Set<Int> = emptySet()): SearchResult {
    return SearchResult(
        movies = results.map { it.toDomain(isWatched = watchedMovieIds.contains(it.id)) },
        totalResults = total_pages * results.size, // Approximate
        currentPage = page,
        totalPages = total_pages
    )
}

fun PagedResponseDto<DiscoverMovieDto>.discoverToDomain(watchedMovieIds: Set<Int> = emptySet()): SearchResult {
    return SearchResult(
        movies = results.map { it.toDomain(isWatched = watchedMovieIds.contains(it.id)) },
        totalResults = total_pages * results.size, // Approximate
        currentPage = page,
        totalPages = total_pages
    )
}

/**
 * Helper functions for search filtering and sorting
 * Note: Runtime filtering is now implemented in the repository and paging source layers
 * where movie details can be fetched as needed.
 */

/**
 * Helper functions for building TMDB query parameters
 */
fun SearchFilters.toTmdbGenreString(): String? {
    return if (genres.isNotEmpty()) {
        genres.joinToString(",") { it.toString() }
    } else null
}

fun SearchFilters.toTmdbReleaseDateGte(): String? {
    return yearRange?.let { "${it.first}-01-01" }
}

fun SearchFilters.toTmdbReleaseDateLte(): String? {
    return yearRange?.let { "${it.last}-12-31" }
}

fun SearchFilters.toTmdbWatchProvidersString(): String? {
    return if (streamingProviders.isNotEmpty()) {
        streamingProviders.joinToString("|") { it.id.toString() }
    } else null
}

fun SearchFilters.toTmdbCountriesString(): String? {
    return if (countries.isNotEmpty()) {
        countries.joinToString("|") { it.code }
    } else null
}