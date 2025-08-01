package com.example.watchbook.data.remote

import androidx.paging.PagingSource
import androidx.paging.PagingState
import com.example.watchbook.data.local.dao.WatchedMovieDao
import com.example.watchbook.data.mapper.*
import com.example.watchbook.data.remote.api.TmdbApiService
import com.example.watchbook.domain.model.Movie
import com.example.watchbook.domain.model.SearchQuery
import kotlinx.coroutines.flow.first
import timber.log.Timber

class SearchMoviesPagingSource(
    private val api: TmdbApiService,
    private val searchQuery: SearchQuery,
    private val watchedMovieDao: WatchedMovieDao
) : PagingSource<Int, Movie>() {

    override suspend fun load(params: LoadParams<Int>): LoadResult<Int, Movie> {
        return try {
            val page = params.key ?: 1
            val watchedIds = watchedMovieDao.getWatchedMovieIds().first().toSet()
            
            Timber.d("Loading search page: $page for query: ${searchQuery.text}")
            
            val result = when {
                // Pure text search with no filters
                searchQuery.isTextSearch() && !searchQuery.hasFilters() -> {
                    performTextSearch(page, watchedIds)
                }
                
                // Pure discovery with filters but no text
                !searchQuery.isTextSearch() && searchQuery.hasFilters() -> {
                    performDiscoverySearch(page, watchedIds)
                }
                
                // Hybrid search: text + filters
                searchQuery.isTextSearch() && searchQuery.hasFilters() -> {
                    performHybridSearch(page, watchedIds)
                }
                
                // Empty query - return popular movies
                else -> {
                    performDiscoverySearch(page, watchedIds, usePopularFallback = true)
                }
            }
            
            // Apply client-side filtering
            val filteredMovies = applyClientSideFiltering(result, watchedIds)
            
            LoadResult.Page(
                data = filteredMovies,
                prevKey = if (page == 1) null else page - 1,
                nextKey = if (result.isEmpty() || page >= 500) null else page + 1 // TMDB limit
            )
            
        } catch (e: Exception) {
            Timber.e(e, "Failed to load search page")
            LoadResult.Error(e)
        }
    }

    override fun getRefreshKey(state: PagingState<Int, Movie>): Int? {
        return state.anchorPosition?.let { anchorPosition ->
            val anchorPage = state.closestPageToPosition(anchorPosition)
            anchorPage?.prevKey?.plus(1) ?: anchorPage?.nextKey?.minus(1)
        }
    }

    private suspend fun performTextSearch(page: Int, watchedIds: Set<Int>): List<Movie> {
        val response = api.searchMovies(
            query = searchQuery.text!!,
            page = page,
            includeAdult = searchQuery.filters.includeAdult,
            region = searchQuery.filters.country
        )
        return response.results.map { it.toDomain(isWatched = watchedIds.contains(it.id)) }
    }

    private suspend fun performDiscoverySearch(
        page: Int, 
        watchedIds: Set<Int>,
        usePopularFallback: Boolean = false
    ): List<Movie> {
        val filters = searchQuery.filters
        val sorting = if (usePopularFallback) {
            searchQuery.sorting.copy(criteria = com.example.watchbook.domain.model.SortCriteria.POPULARITY)
        } else {
            searchQuery.sorting
        }
        
        val response = api.discoverMovies(
            page = page,
            sortBy = sorting.toTmdbSortBy(),
            includeAdult = filters.includeAdult,
            withGenres = filters.toTmdbGenreString(),
            withOriginCountry = filters.country,
            primaryReleaseDateGte = filters.toTmdbReleaseDateGte(),
            primaryReleaseDateLte = filters.toTmdbReleaseDateLte(),
            voteAverageGte = filters.minRating,
            voteAverageLte = filters.maxRating,
            withWatchProviders = filters.toTmdbWatchProvidersString(),
            watchRegion = "US"
        )
        return response.results.map { it.toDomain(isWatched = watchedIds.contains(it.id)) }
    }

    private suspend fun performHybridSearch(page: Int, watchedIds: Set<Int>): List<Movie> {
        // Try experimental with_text_query first
        return try {
            val filters = searchQuery.filters
            val response = api.discoverMovies(
                page = page,
                sortBy = searchQuery.sorting.toTmdbSortBy(),
                includeAdult = filters.includeAdult,
                withGenres = filters.toTmdbGenreString(),
                withOriginCountry = filters.country,
                primaryReleaseDateGte = filters.toTmdbReleaseDateGte(),
                primaryReleaseDateLte = filters.toTmdbReleaseDateLte(),
                voteAverageGte = filters.minRating,
                voteAverageLte = filters.maxRating,
                withWatchProviders = filters.toTmdbWatchProvidersString(),
                watchRegion = "US",
                withTextQuery = searchQuery.text // Experimental parameter
            )
            response.results.map { it.toDomain(isWatched = watchedIds.contains(it.id)) }
        } catch (e: Exception) {
            Timber.w(e, "Experimental with_text_query failed, falling back to intersection method")
            performIntersectionSearch(page, watchedIds)
        }
    }

    private suspend fun performIntersectionSearch(page: Int, watchedIds: Set<Int>): List<Movie> {
        // Fetch both search and discover results for the same page
        val searchResults = performTextSearch(page, watchedIds)
        val discoverResults = performDiscoverySearch(page, watchedIds)
        
        // Find intersection of results by movie ID
        val searchIds = searchResults.map { it.id }.toSet()
        return discoverResults.filter { searchIds.contains(it.id) }
    }

    private fun applyClientSideFiltering(movies: List<Movie>, watchedIds: Set<Int>): List<Movie> {
        var filteredMovies = movies
        
        // Filter watched movies if needed
        if (!searchQuery.filters.includeWatched) {
            filteredMovies = filteredMovies.filterWatched(searchQuery.filters.includeWatched, watchedIds)
        }
        
        // Apply client-side sorting if needed (e.g., by length)
        if (searchQuery.sorting.requiresClientSideSorting()) {
            // This would require additional API calls for movie details
            // For now, we'll keep the TMDB ordering
            Timber.d("Client-side sorting by ${searchQuery.sorting.criteria} not yet implemented")
        }
        
        return filteredMovies
    }
}