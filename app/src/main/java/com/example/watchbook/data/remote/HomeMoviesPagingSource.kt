package com.example.watchbook.data.remote

import androidx.paging.PagingSource
import androidx.paging.PagingState
import com.example.watchbook.data.local.dao.MovieStatusDao
import com.example.watchbook.domain.model.WatchState
import com.example.watchbook.data.mapper.toDomain
import com.example.watchbook.data.remote.api.TmdbApiService
import com.example.watchbook.data.remote.dto.PagedResponseDto
import com.example.watchbook.domain.model.Movie
import com.example.watchbook.domain.model.MovieCategory
import kotlinx.coroutines.flow.first
import timber.log.Timber
import java.io.IOException

class HomeMoviesPagingSource(
    private val api: TmdbApiService,
    private val category: MovieCategory,
    private val movieStatusDao: MovieStatusDao
) : PagingSource<Int, Movie>() {
    
    // Add a unique identifier to ensure each PagingSource is completely isolated
    private val uniqueId = System.currentTimeMillis() + category.hashCode() + this.hashCode()
    
    init {
        Timber.d("Created HomeMoviesPagingSource for ${category.displayName} with unique ID: $uniqueId")
    }

    override suspend fun load(params: LoadParams<Int>): LoadResult<Int, Movie> {
        return try {
            val page = params.key ?: 1
            val watchedIds = movieStatusDao.getMovieIdsByWatchState(WatchState.WATCHED).first().toSet()
            val willWatchIds = movieStatusDao.getMovieIdsByWatchState(WatchState.WILL_WATCH).first().toSet()
            val notInterestedIds = movieStatusDao.getMovieIdsByWatchState(WatchState.NOT_INTERESTED).first().toSet()
            val favouriteIds = movieStatusDao.getMovieIdsByWatchState(WatchState.FAVOURITE).first().toSet()
            
            Timber.d("Loading home page: $page for category: ${category.displayName} with PagingSource ID: $uniqueId")
            
            val response = when (category) {
                MovieCategory.Popular -> api.popularMovies(page)
                MovieCategory.NowPlaying -> api.nowPlayingMovies(page)
                MovieCategory.Upcoming -> api.upcomingMovies(page)
                MovieCategory.TopRated -> api.topRatedMovies(page)
            }
            
            val movies = response.results.map { movieDto ->
                val movie = movieDto.toDomain()
                val watchState = when (movieDto.id) {
                    in watchedIds -> WatchState.WATCHED
                    in willWatchIds -> WatchState.WILL_WATCH
                    in notInterestedIds -> WatchState.NOT_INTERESTED
                    in favouriteIds -> WatchState.FAVOURITE
                    else -> WatchState.NONE
                }
                movie.copy(
                    isWatched = (watchState == WatchState.WATCHED),
                    watchState = watchState
                )
            }
            
            Timber.d("Loaded ${movies.size} movies from API for ${category.displayName} page $page")
            
            LoadResult.Page(
                data = movies,
                prevKey = if (page == 1) null else page - 1,
                nextKey = if (response.results.isEmpty() || page >= response.total_pages) null else page + 1
            )
            
        } catch (e: Exception) {
            Timber.e(e, "Failed to load home page for category: ${category.displayName}")
            LoadResult.Error(e)
        }
    }

    override fun getRefreshKey(state: PagingState<Int, Movie>): Int? {
        return state.anchorPosition?.let { anchorPosition ->
            val anchorPage = state.closestPageToPosition(anchorPosition)
            anchorPage?.prevKey?.plus(1) ?: anchorPage?.nextKey?.minus(1)
        }
    }
}