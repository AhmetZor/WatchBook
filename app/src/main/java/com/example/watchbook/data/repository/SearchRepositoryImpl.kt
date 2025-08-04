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
            
            val result = if (query.isTextSearch()) {
                // Text search: Get relevant movie IDs, then use discover with sorting
                performTextBasedDiscoverySearch(query, page, watchedIds)
            } else {
                // No text: Pure discovery search with full sorting support
                performDiscoverySearch(query, page, watchedIds)
            }
            
            // Apply client-side filters if needed
            applyClientSideFiltering(result, query.filters, watchedIds)
            
        } catch (e: Exception) {
            Timber.e(e, "Search failed for query: $query")
            SearchResult(emptyList(), 0, page, 0)
        }
    }

    /**
     * Performs text-based search using discover endpoint for consistent sorting.
     * This ensures all searches support full sorting capabilities regardless of text input.
     */
    private suspend fun performTextBasedDiscoverySearch(
        query: SearchQuery,
        page: Int,
        watchedIds: Set<Int>
    ): SearchResult {
        try {
            // First, try the experimental with_text_query parameter on discover
            return performDiscoverySearchWithText(query, page, watchedIds)
        } catch (e: Exception) {
            Timber.w(e, "with_text_query failed, falling back to search+discover intersection method")
            // Fallback: Get text relevance from search, then apply discover sorting/filtering
            return performSearchDiscoverIntersection(query, page, watchedIds)
        }
    }
    
    private suspend fun performDiscoverySearchWithText(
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
            withOriginCountry = filters.toTmdbCountriesString(),
            primaryReleaseDateGte = filters.toTmdbReleaseDateGte(),
            primaryReleaseDateLte = filters.toTmdbReleaseDateLte(),
            voteAverageGte = filters.minRating,
            voteAverageLte = filters.maxRating,
            withRuntimeGte = filters.lengthRange?.first,
            withRuntimeLte = filters.lengthRange?.last,
            withWatchProviders = filters.toTmdbWatchProvidersString(),
            watchRegion = "US",
            withTextQuery = query.text // Experimental parameter
        )
        return response.discoverToDomain(watchedIds)
    }
    
    private suspend fun performSearchDiscoverIntersection(
        query: SearchQuery,
        page: Int,
        watchedIds: Set<Int>
    ): SearchResult {
        // Get relevant movie IDs from text search (multiple pages for better coverage)
        val relevantMovieIds = mutableSetOf<Int>()
        
        // Fetch first 3 pages of search results to get a good pool of relevant movies
        for (searchPage in 1..3) {
            try {
                val searchResponse = api.searchMovies(
                    query = query.text!!,
                    page = searchPage,
                    includeAdult = query.filters.includeAdult,
                    region = query.filters.countries.firstOrNull()?.code
                )
                relevantMovieIds.addAll(searchResponse.results.map { it.id })
                
                // Stop if we have enough results or if this page had few results
                if (relevantMovieIds.size >= 60 || searchResponse.results.size < 10) break
            } catch (e: Exception) {
                Timber.w(e, "Failed to fetch search page $searchPage")
                break
            }
        }
        
        // Now get discover results with proper sorting and filtering
        val discoverResult = performDiscoverySearch(query, page, watchedIds)
        
        // Filter discover results to only include movies that appeared in search results
        val relevantMovies = discoverResult.movies.filter { movie ->
            relevantMovieIds.contains(movie.id)
        }
        
        return discoverResult.copy(
            movies = relevantMovies,
            totalResults = relevantMovies.size
        )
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
            withOriginCountry = filters.toTmdbCountriesString(),
            primaryReleaseDateGte = filters.toTmdbReleaseDateGte(),
            primaryReleaseDateLte = filters.toTmdbReleaseDateLte(),
            voteAverageGte = filters.minRating,
            voteAverageLte = filters.maxRating,
            withRuntimeGte = filters.lengthRange?.first,
            withRuntimeLte = filters.lengthRange?.last,
            withWatchProviders = filters.toTmdbWatchProvidersString(),
            watchRegion = "US" // Could be made configurable
        )
        return response.discoverToDomain(watchedIds)
    }

    private suspend fun applyClientSideFiltering(
        result: SearchResult,
        filters: SearchFilters,
        watchedIds: Set<Int>
    ): SearchResult {
        var filteredMovies = result.movies
        
        // Filter watched movies if needed
        if (filters.watchedFilter != WatchedFilter.ALL_MOVIES) {
            filteredMovies = filteredMovies.filterWatched(filters.watchedFilter, watchedIds)
        }
        
        // Runtime filtering is now handled by TMDB API parameters in discovery mode
        // No need for additional client-side runtime filtering
        
        return result.copy(
            movies = filteredMovies,
            totalResults = filteredMovies.size
        )
    }

}