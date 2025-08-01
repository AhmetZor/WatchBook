package com.example.watchbook.data.repository

import androidx.paging.*
import com.example.watchbook.data.local.AppDatabase
import com.example.watchbook.data.local.dao.WatchedMovieDao
import com.example.watchbook.data.mapper.*
import com.example.watchbook.data.remote.api.TmdbApiService
import com.example.watchbook.data.remote.SearchMoviesPagingSource
import com.example.watchbook.domain.model.*
import com.example.watchbook.domain.repository.SearchRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import timber.log.Timber
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SearchRepositoryImpl @Inject constructor(
    private val api: TmdbApiService,
    private val watchedMovieDao: WatchedMovieDao,
    private val db: AppDatabase
) : SearchRepository {

    override fun searchMovies(query: SearchQuery): Flow<PagingData<Movie>> {
        return Pager(
            config = PagingConfig(
                pageSize = 20,
                prefetchDistance = 5,
                initialLoadSize = 20
            ),
            pagingSourceFactory = { SearchMoviesPagingSource(api, query, watchedMovieDao) }
        ).flow
    }

    override suspend fun getAvailableGenres(): List<Genre> {
        return try {
            val response = api.movieGenres()
            response.toDomain()
        } catch (e: Exception) {
            Timber.e(e, "Failed to load genres")
            emptyList()
        }
    }

    override suspend fun getAvailableStreamingProviders(): List<StreamingProvider> {
        // Return predefined popular providers for now
        // In a more sophisticated implementation, we could fetch this from TMDB
        return StreamingProvider.getPopularProviders()
    }

    override suspend fun getMovieWatchProviders(movieId: Int): List<StreamingProvider> {
        return try {
            val response = api.movieWatchProviders(movieId)
            response.toDomain("US") // Default to US, could be made configurable
        } catch (e: Exception) {
            Timber.e(e, "Failed to load watch providers for movie $movieId")
            emptyList()
        }
    }

    override suspend fun searchMoviesOnce(query: SearchQuery, page: Int): SearchResult {
        return try {
            val watchedIds = watchedMovieDao.getWatchedMovieIds().first().toSet()
            
            val result = when {
                // Pure text search with no filters
                query.isTextSearch() && !query.hasFilters() -> {
                    performTextSearch(query, page, watchedIds)
                }
                
                // Pure discovery with filters but no text
                !query.isTextSearch() && query.hasFilters() -> {
                    performDiscoverySearch(query, page, watchedIds)
                }
                
                // Hybrid search: text + filters
                query.isTextSearch() && query.hasFilters() -> {
                    performHybridSearch(query, page, watchedIds)
                }
                
                // Empty query - return popular movies
                else -> {
                    performDiscoverySearch(
                        query.copy(sorting = SearchSorting(SortCriteria.POPULARITY)),
                        page,
                        watchedIds
                    )
                }
            }
            
            // Apply client-side filters if needed
            applyClientSideFiltering(result, query.filters, watchedIds)
            
        } catch (e: Exception) {
            Timber.e(e, "Search failed for query: $query")
            SearchResult(emptyList(), 0, page, 0)
        }
    }

    private suspend fun performTextSearch(
        query: SearchQuery,
        page: Int,
        watchedIds: Set<Int>
    ): SearchResult {
        val response = api.searchMovies(
            query = query.text!!,
            page = page,
            includeAdult = query.filters.includeAdult,
            region = query.filters.country
        )
        return response.searchToDomain(watchedIds)
    }

    private suspend fun performDiscoverySearch(
        query: SearchQuery,
        page: Int,
        watchedIds: Set<Int>
    ): SearchResult {
        val filters = query.filters
        
        val response = api.discoverMovies(
            page = page,
            sortBy = query.sorting.toTmdbSortBy(),
            includeAdult = filters.includeAdult,
            withGenres = filters.toTmdbGenreString(),
            withOriginCountry = filters.country,
            primaryReleaseDateGte = filters.toTmdbReleaseDateGte(),
            primaryReleaseDateLte = filters.toTmdbReleaseDateLte(),
            voteAverageGte = filters.minRating,
            voteAverageLte = filters.maxRating,
            withWatchProviders = filters.toTmdbWatchProvidersString(),
            watchRegion = "US" // Could be made configurable
        )
        return response.discoverToDomain(watchedIds)
    }

    private suspend fun performHybridSearch(
        query: SearchQuery,
        page: Int,
        watchedIds: Set<Int>
    ): SearchResult {
        // Try experimental with_text_query first
        return try {
            val filters = query.filters
            val response = api.discoverMovies(
                page = page,
                sortBy = query.sorting.toTmdbSortBy(),
                includeAdult = filters.includeAdult,
                withGenres = filters.toTmdbGenreString(),
                withOriginCountry = filters.country,
                primaryReleaseDateGte = filters.toTmdbReleaseDateGte(),
                primaryReleaseDateLte = filters.toTmdbReleaseDateLte(),
                voteAverageGte = filters.minRating,
                voteAverageLte = filters.maxRating,
                withWatchProviders = filters.toTmdbWatchProvidersString(),
                watchRegion = "US",
                withTextQuery = query.text // Experimental parameter
            )
            response.discoverToDomain(watchedIds)
        } catch (e: Exception) {
            Timber.w(e, "Experimental with_text_query failed, falling back to intersection method")
            performIntersectionSearch(query, page, watchedIds)
        }
    }

    private suspend fun performIntersectionSearch(
        query: SearchQuery,
        page: Int,
        watchedIds: Set<Int>
    ): SearchResult {
        // Fetch both search and discover results
        val searchResults = performTextSearch(query, page, watchedIds)
        val discoverResults = performDiscoverySearch(query, page, watchedIds)
        
        // Find intersection of results by movie ID
        val searchIds = searchResults.movies.map { it.id }.toSet()
        val intersectedMovies = discoverResults.movies.filter { searchIds.contains(it.id) }
        
        return SearchResult(
            movies = intersectedMovies,
            totalResults = minOf(searchResults.totalResults, discoverResults.totalResults),
            currentPage = page,
            totalPages = minOf(searchResults.totalPages, discoverResults.totalPages)
        )
    }

    private fun applyClientSideFiltering(
        result: SearchResult,
        filters: SearchFilters,
        watchedIds: Set<Int>
    ): SearchResult {
        var filteredMovies = result.movies
        
        // Filter watched movies if needed
        if (!filters.includeWatched) {
            filteredMovies = filteredMovies.filterWatched(filters.includeWatched, watchedIds)
        }
        
        // Apply client-side sorting if needed
        // Note: Runtime filtering would require additional API calls for movie details
        // This is left as a placeholder for now
        
        return result.copy(
            movies = filteredMovies,
            totalResults = filteredMovies.size
        )
    }
}