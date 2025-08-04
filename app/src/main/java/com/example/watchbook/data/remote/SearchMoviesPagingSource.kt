package com.example.watchbook.data.remote

import androidx.paging.PagingSource
import androidx.paging.PagingState
import com.example.watchbook.data.local.dao.WatchedMovieDao
import com.example.watchbook.data.mapper.*
import com.example.watchbook.data.remote.api.TmdbApiService
import com.example.watchbook.domain.model.Movie
import com.example.watchbook.domain.model.SearchQuery
import com.example.watchbook.domain.model.WatchedFilter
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
            
            val result = if (searchQuery.isTextSearch()) {
                // Text search: Always use discover with proper sorting
                performTextBasedDiscoverySearch(page, watchedIds)
            } else {
                // No text: Pure discovery search with full sorting support  
                performDiscoverySearch(page, watchedIds)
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

    private suspend fun performTextBasedDiscoverySearch(page: Int, watchedIds: Set<Int>): List<Movie> {
        return try {
            // First, try the experimental with_text_query parameter on discover
            performDiscoverySearchWithText(page, watchedIds)
        } catch (e: Exception) {
            Timber.w(e, "with_text_query failed, falling back to search+discover intersection method")
            // Fallback: Get text relevance from search, then apply discover sorting/filtering
            performSearchDiscoverIntersection(page, watchedIds)
        }
    }
    
    private suspend fun performDiscoverySearchWithText(page: Int, watchedIds: Set<Int>): List<Movie> {
        val filters = searchQuery.filters
        val response = api.discoverMovies(
            page = page,
            sortBy = searchQuery.sorting.toTmdbSortBy(),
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
            withTextQuery = searchQuery.text // Experimental parameter
        )
        return response.results.map { it.toDomain(isWatched = watchedIds.contains(it.id)) }
    }
    
    private suspend fun performSearchDiscoverIntersection(page: Int, watchedIds: Set<Int>): List<Movie> {
        // Get relevant movie IDs from text search
        val relevantMovieIds = mutableSetOf<Int>()
        
        // Fetch first few pages of search results to get relevant movies
        for (searchPage in 1..2) {
            try {
                val searchResponse = api.searchMovies(
                    query = searchQuery.text!!,
                    page = searchPage,
                    includeAdult = searchQuery.filters.includeAdult,
                    region = searchQuery.filters.countries.firstOrNull()?.code
                )
                relevantMovieIds.addAll(searchResponse.results.map { it.id })
                
                if (relevantMovieIds.size >= 40 || searchResponse.results.size < 10) break
            } catch (e: Exception) {
                Timber.w(e, "Failed to fetch search page $searchPage")
                break
            }
        }
        
        // Get discover results with proper sorting and filtering
        val discoverResults = performDiscoverySearch(page, watchedIds)
        
        // Filter to only include movies that appeared in search results
        return discoverResults.filter { movie ->
            relevantMovieIds.contains(movie.id)
        }
    }

    private suspend fun performDiscoverySearch(
        page: Int, 
        watchedIds: Set<Int>
    ): List<Movie> {
        val filters = searchQuery.filters
        val sorting = searchQuery.sorting // Always respect user's sorting choice
        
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
        return response.results.map { it.toDomain(isWatched = watchedIds.contains(it.id)) }
    }

    private suspend fun applyClientSideFiltering(movies: List<Movie>, watchedIds: Set<Int>): List<Movie> {
        var filteredMovies = movies
        
        // Filter watched movies if needed
        if (searchQuery.filters.watchedFilter != WatchedFilter.ALL_MOVIES) {
            filteredMovies = filteredMovies.filterWatched(searchQuery.filters.watchedFilter, watchedIds)
        }
        
        // Runtime filtering is now handled by TMDB API parameters in discovery mode
        // For text search, runtime filtering would require additional API calls per movie
        
        // Apply client-side sorting if needed (e.g., by length)
        if (searchQuery.sorting.requiresClientSideSorting()) {
            // This would require additional API calls for movie details
            // For now, we'll keep the TMDB ordering
            Timber.d("Client-side sorting by ${searchQuery.sorting.criteria} not yet implemented")
        }
        
        return filteredMovies
    }

}