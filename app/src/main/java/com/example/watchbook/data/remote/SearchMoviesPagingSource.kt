package com.example.watchbook.data.remote

import androidx.paging.PagingSource
import androidx.paging.PagingState
import com.example.watchbook.data.local.dao.MovieStatusDao
import com.example.watchbook.domain.model.WatchState
import com.example.watchbook.data.mapper.toDomain
import com.example.watchbook.data.mapper.*
import com.example.watchbook.data.remote.api.TmdbApiService
import com.example.watchbook.data.remote.dto.SearchMovieDto
import com.example.watchbook.data.remote.dto.DiscoverMovieDto
import com.example.watchbook.domain.model.Movie
import com.example.watchbook.domain.model.SearchQuery
import kotlinx.coroutines.flow.first
import timber.log.Timber
import java.io.IOException

class SearchMoviesPagingSource(
    private val api: TmdbApiService,
    private val query: SearchQuery,
    private val movieStatusDao: MovieStatusDao
) : PagingSource<Int, Movie>() {

    override suspend fun load(params: LoadParams<Int>): LoadResult<Int, Movie> {
        val page = params.key ?: 1
        return try {
            Timber.d("Loading search page: $page for query: ${query.text}")
            
            // Fetch watch state IDs sequentially for now (we can optimize this later)
            val watchedIds = movieStatusDao.getMovieIdsByWatchState(WatchState.WATCHED).first().toSet()
            val willWatchIds = movieStatusDao.getMovieIdsByWatchState(WatchState.WILL_WATCH).first().toSet()
            val notInterestedIds = movieStatusDao.getMovieIdsByWatchState(WatchState.NOT_INTERESTED).first().toSet()
            val favouriteIds = movieStatusDao.getMovieIdsByWatchState(WatchState.FAVOURITE).first().toSet()
            
            val result = if (query.isTextSearch()) {
                // Text search: Always use discover with proper sorting
                performTextBasedDiscoverySearch(page, watchedIds, willWatchIds, notInterestedIds, favouriteIds)
            } else {
                // No text: Pure discovery search with full sorting support  
                performDiscoverySearch(page, watchedIds, willWatchIds, notInterestedIds, favouriteIds)
            }
            
            // Apply client-side filtering
            val filteredMovies = applyClientSideFiltering(result)
            
            if (filteredMovies.isEmpty()) {
                Timber.d("No movies found after filtering for page $page")
                return LoadResult.Page(
                    data = emptyList(),
                    prevKey = if (page == 1) null else page - 1,
                    nextKey = null // No more pages if no results
                )
            }
            
            LoadResult.Page(
                data = filteredMovies,
                prevKey = if (page == 1) null else page - 1,
                nextKey = if (page >= 500) null else page + 1 // TMDB limit
            )
            
        } catch (e: Exception) {
            Timber.e(e, "Failed to load search page $page: ${e.message}")
            LoadResult.Error(e)
        }
    }

    override fun getRefreshKey(state: PagingState<Int, Movie>): Int? {
        return state.anchorPosition?.let { anchorPosition ->
            val anchorPage = state.closestPageToPosition(anchorPosition)
            anchorPage?.prevKey?.plus(1) ?: anchorPage?.nextKey?.minus(1)
        }
    }

    private suspend fun performTextBasedDiscoverySearch(
        page: Int,
        watchedIds: Set<Int>,
        willWatchIds: Set<Int>,
        notInterestedIds: Set<Int>,
        favouriteIds: Set<Int>
    ): List<Movie> {
        return try {
            // First, try the experimental with_text_query parameter on discover
            performDiscoverySearchWithText(page, watchedIds, willWatchIds, notInterestedIds, favouriteIds)
        } catch (e: Exception) {
            Timber.w(e, "with_text_query failed, falling back to search+discover intersection method")
            // Fallback: Get text relevance from search, then apply discover sorting/filtering
            performSearchDiscoverIntersection(page, watchedIds, willWatchIds, notInterestedIds, favouriteIds)
        }
    }
    
    private suspend fun performDiscoverySearchWithText(
        page: Int,
        watchedIds: Set<Int>,
        willWatchIds: Set<Int>,
        notInterestedIds: Set<Int>,
        favouriteIds: Set<Int>
    ): List<Movie> {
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
        return response.results.map { dto ->
            val watchState = when (dto.id) {
                in watchedIds -> WatchState.WATCHED
                in willWatchIds -> WatchState.WILL_WATCH
                in notInterestedIds -> WatchState.NOT_INTERESTED
                in favouriteIds -> WatchState.FAVOURITE
                else -> WatchState.NONE
            }
            dto.toDomain(isWatched = (watchState == WatchState.WATCHED)).copy(watchState = watchState)
        }
    }
    
    private suspend fun performSearchDiscoverIntersection(
        page: Int,
        watchedIds: Set<Int>,
        willWatchIds: Set<Int>,
        notInterestedIds: Set<Int>,
        favouriteIds: Set<Int>
    ): List<Movie> {
        // Get relevant movie IDs from text search
        val relevantMovieIds = mutableSetOf<Int>()
        
        // Fetch first few pages of search results to get relevant movies
        for (searchPage in 1..2) {
            try {
                val searchResponse = api.searchMovies(
                    query = query.text!!,
                    page = searchPage,
                    includeAdult = query.filters.includeAdult,
                    region = query.filters.countries.firstOrNull()?.code
                )
                relevantMovieIds.addAll(searchResponse.results.map { it.id })
                
                if (relevantMovieIds.size >= 40 || searchResponse.results.size < 10) break
            } catch (e: Exception) {
                Timber.w(e, "Failed to fetch search page $searchPage")
                break
            }
        }
        
        // Get discover results with proper sorting and filtering
        val discoverResults = performDiscoverySearch(page, watchedIds, willWatchIds, notInterestedIds, favouriteIds)
        
        // Filter to only include movies that appeared in search results
        return discoverResults.filter { movie ->
            relevantMovieIds.contains(movie.id)
        }
    }

    private suspend fun performDiscoverySearch(
        page: Int, 
        watchedIds: Set<Int>,
        willWatchIds: Set<Int>,
        notInterestedIds: Set<Int>,
        favouriteIds: Set<Int>
    ): List<Movie> {
        val filters = query.filters
        val sorting = query.sorting // Always respect user's sorting choice
        
        val response = api.discoverMovies(
            page = page,
            sortBy = sorting.toTmdbSortBy(),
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
            watchRegion = "US"
        )
        return response.results.map { dto ->
            val watchState = when (dto.id) {
                in watchedIds -> WatchState.WATCHED
                in willWatchIds -> WatchState.WILL_WATCH
                in notInterestedIds -> WatchState.NOT_INTERESTED
                in favouriteIds -> WatchState.FAVOURITE
                else -> WatchState.NONE
            }
            dto.toDomain(isWatched = (watchState == WatchState.WATCHED)).copy(watchState = watchState)
        }
    }

    private suspend fun applyClientSideFiltering(movies: List<Movie>): List<Movie> {
        val selectedStatuses = query.filters.selectedMovieStatuses

        // If no statuses are selected (empty set), show all movies (no filtering)
        if (selectedStatuses.isEmpty()) {
            Timber.d("No movie status filters selected, showing all movies")
            return movies
        }
        
        // If all statuses are selected, no filtering needed
        if (selectedStatuses.size >= com.example.watchbook.domain.model.MovieStatus.values().size) {
            Timber.d("All movie statuses selected, showing all movies")
            return movies
        }

        Timber.d("Filtering movies by selected statuses: $selectedStatuses")
        
        // Use the watch states that were already fetched and applied to the movies
        // No need to make additional database calls since we already have the watch states
            val filteredMovies = movies.filter { movie ->
            // Map WatchState to MovieStatus for filtering
            val movieStatus = when (movie.watchState) {
                WatchState.WATCHED -> com.example.watchbook.domain.model.MovieStatus.WATCHED
                WatchState.WILL_WATCH -> com.example.watchbook.domain.model.MovieStatus.WILL_WATCH
                WatchState.NOT_INTERESTED -> com.example.watchbook.domain.model.MovieStatus.NOT_INTERESTED
                    WatchState.FAVOURITE -> com.example.watchbook.domain.model.MovieStatus.FAVOURITE
                WatchState.NONE -> com.example.watchbook.domain.model.MovieStatus.NOT_MARKED
            }
            
            // Keep the movie if its status matches any of the selected statuses
            selectedStatuses.contains(movieStatus)
        }
        
        Timber.d("Filtered ${movies.size} movies down to ${filteredMovies.size} movies")
        
        // Runtime filtering is now handled by TMDB API parameters in discovery mode
        // For text search, runtime filtering would require additional API calls per movie
        
        // Apply client-side sorting if needed (e.g., by length)
        if (query.sorting.requiresClientSideSorting()) {
            // This would require additional API calls for movie details
            // For now, we'll keep the TMDB ordering
            Timber.d("Client-side sorting by ${query.sorting.criteria} not yet implemented")
        }
        
        return filteredMovies
    }

}
