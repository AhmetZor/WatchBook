package com.example.watchbook.data.remote

import androidx.paging.PagingSource
import androidx.paging.PagingState
import com.example.watchbook.data.local.dao.WatchedMovieDao
import com.example.watchbook.data.mapper.toDomain
import com.example.watchbook.data.remote.api.TmdbApiService
import com.example.watchbook.domain.model.Movie
import com.example.watchbook.domain.model.MovieCategory
import kotlinx.coroutines.flow.first
import timber.log.Timber

class HomeMoviesPagingSource(
    private val api: TmdbApiService,
    private val category: MovieCategory,
    private val watchedMovieDao: WatchedMovieDao
) : PagingSource<Int, Movie>() {

    override suspend fun load(params: LoadParams<Int>): LoadResult<Int, Movie> {
        return try {
            val page = params.key ?: 1
            val watchedIds = watchedMovieDao.getWatchedMovieIds().first().toSet()
            
            Timber.d("Loading home page: $page for category: ${category.displayName}")
            
            val response = when (category) {
                MovieCategory.Popular -> api.popularMovies(page)
                MovieCategory.NowPlaying -> api.nowPlayingMovies(page)
                MovieCategory.Upcoming -> api.upcomingMovies(page)
                MovieCategory.TopRated -> api.topRatedMovies(page)
            }
            
            val movies = response.results.map { movieDto ->
                val movie = movieDto.toDomain()
                movie.copy(isWatched = watchedIds.contains(movieDto.id))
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