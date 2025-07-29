package com.example.watchbook.data.remote

import androidx.paging.ExperimentalPagingApi
import androidx.paging.LoadType
import androidx.paging.PagingState
import androidx.paging.RemoteMediator
import androidx.room.withTransaction
import com.example.watchbook.data.local.AppDatabase
import com.example.watchbook.data.remote.api.TmdbApiService
import com.example.watchbook.domain.model.MovieCategory
import com.example.watchbook.data.local.entity.MovieEntity
import com.example.watchbook.data.local.entity.RemoteKeys
import com.example.watchbook.data.mapper.toEntity
import timber.log.Timber

@OptIn(ExperimentalPagingApi::class)
class PagedMovieMediator(
    private val category: MovieCategory,
    private val api: TmdbApiService,
    private val db: AppDatabase
) : RemoteMediator<Int, MovieEntity>() {

    private val movieDao = db.movieDao()
    private val keysDao  = db.remoteKeysDao()

    @OptIn(ExperimentalPagingApi::class)
    override suspend fun load(
        loadType: LoadType,
        state: PagingState<Int, MovieEntity>
    ): MediatorResult {

        return try {
            val page = when (loadType) {
                LoadType.REFRESH -> {
                    Timber.d("REFRESH - starting from page 1")
                    1
                }
                LoadType.PREPEND -> {
                    Timber.d("PREPEND - no prepending needed")
                    return MediatorResult.Success(endOfPaginationReached = true)
                }
                LoadType.APPEND -> {
                    Timber.d("APPEND - getting next page")
                    
                    // Get last few items for debugging
                    val allItems = state.pages.flatMap { it.data }
                    Timber.d("APPEND - total items in state: ${allItems.size}")
                    if (allItems.isNotEmpty()) {
                        val last5 = allItems.takeLast(5)
                        Timber.d("APPEND - last 5 items: ${last5.map { "${it.id}" }}")
                    }
                    
                    val lastItem = state.lastItemOrNull()
                    if (lastItem == null) {
                        Timber.w("APPEND - no last item found")
                        return MediatorResult.Success(endOfPaginationReached = false)
                    }
                    
                    Timber.d("APPEND - last item ID: ${lastItem.id}, category: ${lastItem.category}")
                    val remoteKey = keysDao.remoteKeysById(lastItem.id, category.path)
                    
                    if (remoteKey == null) {
                        Timber.w("APPEND - no remote key found for item ${lastItem.id}")
                        return MediatorResult.Success(endOfPaginationReached = false)
                    }
                    
                    val nextKey = remoteKey.nextKey
                    if (nextKey == null) {
                        Timber.d("APPEND - reached end of pagination (nextKey is null)")
                        return MediatorResult.Success(endOfPaginationReached = true)
                    }
                    
                    Timber.d("APPEND - next page: $nextKey")
                    nextKey
                }
            }

            Timber.d("Loading page: $page for category: ${category.path}")

            val response = when (category) {
                MovieCategory.Popular    -> api.popularMovies(page)
                MovieCategory.NowPlaying -> api.nowPlayingMovies(page)
                MovieCategory.Upcoming   -> api.upcomingMovies(page)
                MovieCategory.TopRated   -> api.topRatedMovies(page)
            }

            Timber.d("API Response - page: ${response.page}, total_pages: ${response.total_pages}, results: ${response.results.size}")
            if (response.results.isNotEmpty()) {
                val movieIds = response.results.map { it.id }
                Timber.d("API Response - movie IDs: ${movieIds.take(5)}")
            }

            val endOfPaginationReached = page >= response.total_pages
            
            db.withTransaction {
                if (loadType == LoadType.REFRESH) {
                    Timber.d("Clearing existing data for category: ${category.path}")
                    movieDao.clearCategory(category.path)
                    keysDao.clearCategory(category.path)
                }

                val prevKey = if (page == 1) null else page - 1
                val nextKey = if (endOfPaginationReached) null else page + 1

                Timber.d("Saving keys - prevKey: $prevKey, nextKey: $nextKey")

                // Use consistent ordering based on page and position within page
                val baseOrder = (page - 1) * 20L * 1000L // Space out pages significantly
                
                val keys = response.results.map { movieDto ->
                    RemoteKeys(movieDto.id, category.path, prevKey, nextKey)
                }
                
                val movies = response.results.mapIndexed { index, movieDto ->
                    val pageOrder = baseOrder + index
                    movieDto.toEntity(category, pageOrder)
                }
                
                keysDao.insertAll(keys)
                movieDao.insertAll(movies)
                
                Timber.d("Saved ${keys.size} remote keys and ${movies.size} movies with pageOrder starting at $baseOrder")
            }
            
            Timber.d("Load complete - endOfPaginationReached: $endOfPaginationReached")
            MediatorResult.Success(endOfPaginationReached = endOfPaginationReached)
            
        } catch (e: Exception) {
            Timber.e(e, "Error loading page for category: ${category.path}")
            MediatorResult.Error(e)
        }
    }
}
