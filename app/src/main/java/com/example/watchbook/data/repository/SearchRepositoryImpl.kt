package com.example.watchbook.data.repository

import androidx.paging.*
import com.example.watchbook.data.local.dao.MovieStatusDao
import com.example.watchbook.data.mapper.*
import com.example.watchbook.data.remote.api.TmdbApiService
import com.example.watchbook.data.remote.SearchMoviesPagingSource
import com.example.watchbook.domain.model.*
import com.example.watchbook.domain.repository.SearchRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import timber.log.Timber
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SearchRepositoryImpl @Inject constructor(
    private val api: TmdbApiService,
    private val movieStatusDao: MovieStatusDao
) : SearchRepository {

    override fun searchMovies(query: SearchQuery): Flow<PagingData<Movie>> {
        // If user selected only watch-state filters (no text and no other filters),
        // surface all locally stamped movies matching those states instead of
        // intersecting with TMDB discover results.
        val filters = query.filters
        val onlyWatchStateFiltersSelected = !query.isTextSearch() &&
                filters.selectedWatchStates.isNotEmpty() &&
                filters.yearRange == null &&
                filters.lengthRange == null &&
                filters.streamingProviders.isEmpty() &&
                filters.genres.isEmpty() &&
                filters.countries.isEmpty() &&
                filters.minRating == null &&
                filters.maxRating == null

        if (onlyWatchStateFiltersSelected) {
            val flows = filters.selectedWatchStates.map { state -> movieStatusDao.getMovieIdsByWatchState(state) }
            return combine(flows) { lists ->
                // Flatten and deduplicate ids across multiple selected states
                lists.flatMap { it }.toSet().toList()
            }.map { ids ->
                // Fallback: if above ids empty, return empty PagingData
                if (ids.isEmpty()) {
                    PagingData.from(emptyList())
                } else {
                    // Fetch domain movies using minimal details via API, as done in MovieRepositoryImpl
                    // We cannot call private methods here, so fetch straightforwardly
                    val fetched = ids.mapNotNull { id ->
                        try {
                            val details = api.movieDetails(id)
                            val watchState = movieStatusDao.getMovieWatchState(id) ?: WatchState.NONE
                            Movie(
                                id = details.id,
                                title = details.title,
                                posterPath = details.posterPath,
                                backdropPath = details.backdropPath,
                                overview = details.overview,
                                releaseDate = details.releaseDate,
                                genreIds = details.genres.map { it.id },
                                voteAverage = details.voteAverage,
                                watchState = watchState
                            )
                        } catch (_: Exception) { null }
                    }
                    PagingData.from(fetched)
                }
            }
        }

        return Pager(
            config = PagingConfig(
                pageSize = 20,
                prefetchDistance = 5,
                initialLoadSize = 20
            ),
            pagingSourceFactory = { SearchMoviesPagingSource(api, query, movieStatusDao) }
        ).flow
    }

    // Genres and provider lists are exposed via dedicated repositories or constants in domain

    override suspend fun searchMoviesOnce(query: SearchQuery, page: Int): SearchResult {
        return try {
            val watchedIds = movieStatusDao.getWatchedMovieIds().first().toSet()
            
            val result = if (query.isTextSearch()) {
                // Text search: Get relevant movie IDs, then use discover with sorting
                performTextBasedDiscoverySearch(query, page, watchedIds)
            } else {
                // No text: Pure discovery search with full sorting support
                performDiscoverySearch(query, page, watchedIds)
            }
            
            // Apply client-side filters if needed
            applyClientSideFiltering(result, query.filters) // Removed watchedIds from call
            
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
        @Suppress("UNUSED_PARAMETER") watchedIds: Set<Int>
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
            watchRegion = java.util.Locale.getDefault().country,
            withTextQuery = query.text // Experimental parameter
        )
        return response.discoverToDomain()
    }
    
    private suspend fun performSearchDiscoverIntersection(
        query: SearchQuery,
        page: Int,
        @Suppress("UNUSED_PARAMETER") watchedIds: Set<Int>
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
        @Suppress("UNUSED_PARAMETER") watchedIds: Set<Int>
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
            watchRegion = java.util.Locale.getDefault().country // Use user's region
        )
        return response.discoverToDomain()
    }

    private suspend fun applyClientSideFiltering(
        result: SearchResult,
        filters: SearchFilters
    ): SearchResult {
        val selectedStates = filters.selectedWatchStates

        // If no statuses are selected (empty set), show all movies (no filtering)
        if (selectedStates.isEmpty()) {
            Timber.d("No movie status filters selected, showing all movies")
            return result
        }
        
        // If all watch states are selected, no filtering needed
        if (selectedStates.size >= WatchState.values().size) {
            Timber.d("All movie statuses selected, showing all movies")
            return result
        }

        Timber.d("Filtering movies by selected watch states: $selectedStates")
        
        // Apply filtering using a for loop to handle suspend calls
        val filteredMovies = mutableListOf<Movie>()
        for (movie in result.movies) {
            // Get the actual watch state for this movie
            val watchState = movieStatusDao.getMovieWatchState(movie.id) ?: com.example.watchbook.domain.model.WatchState.NONE
            // Keep the movie if its watch state matches any of the selected states
            if (selectedStates.contains(watchState)) {
                filteredMovies.add(movie)
            }
        }
        
        Timber.d("Filtered ${result.movies.size} movies down to ${filteredMovies.size} movies")
        
        // Runtime filtering is now handled by TMDB API parameters in discovery mode
        // No need for additional client-side runtime filtering
        
        val enriched = filteredMovies.map { movie ->
            movie.copy(watchState = movieStatusDao.getMovieWatchState(movie.id) ?: com.example.watchbook.domain.model.WatchState.NONE)
        }
        return result.copy(
            movies = enriched,
            totalResults = enriched.size // Recalculate based on filtered list
        )
    }

}