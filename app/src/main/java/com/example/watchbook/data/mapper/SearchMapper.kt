package com.example.watchbook.data.mapper

import com.example.watchbook.data.remote.dto.*
import com.example.watchbook.domain.model.*

/**
 * Mappers for search-related DTOs to domain models
 */

fun SearchMovieDto.toDomain(isWatched: Boolean = false): Movie {
    return Movie(
        id = id,
        title = title,
        posterPath = posterPath,
        overview = overview,
        releaseDate = releaseDate,
        isWatched = isWatched
    )
}

fun DiscoverMovieDto.toDomain(isWatched: Boolean = false): Movie {
    return Movie(
        id = id,
        title = title,
        posterPath = posterPath,
        overview = overview,
        releaseDate = releaseDate,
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
    return genres.map { it.toDomain() }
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
 */
fun List<Movie>.filterByRuntime(lengthRange: IntRange, getMovieDetails: suspend (Int) -> MovieDetails?): suspend List<Movie>.() -> List<Movie> = {
    // This would need to be implemented with additional API calls for runtime data
    // For now, return the original list
    this
}

fun List<Movie>.sortByLength(order: SortOrder, getMovieDetails: suspend (Int) -> MovieDetails?): suspend List<Movie>.() -> List<Movie> = {
    // This would need to be implemented with additional API calls for runtime data
    // For now, return the original list
    this
}

fun List<Movie>.filterWatched(includeWatched: Boolean, watchedMovieIds: Set<Int>): List<Movie> {
    return if (includeWatched) {
        this
    } else {
        this.filter { !watchedMovieIds.contains(it.id) }
    }
}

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