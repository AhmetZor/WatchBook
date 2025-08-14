// data/repository/MovieRepositoryImpl.kt
package com.example.watchbook.data.repository

import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.PagingData
import com.example.watchbook.data.local.dao.MovieStatusDao
import com.example.watchbook.data.local.entity.MovieStatusEntity
import com.example.watchbook.domain.model.WatchState
import com.example.watchbook.data.mapper.*
import com.example.watchbook.data.remote.HomeMoviesPagingSource
import com.example.watchbook.data.remote.api.TmdbApiService
import com.example.watchbook.domain.model.*
import com.example.watchbook.domain.repository.MovieRepository
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.coroutineScope
import timber.log.Timber
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class MovieRepositoryImpl @Inject constructor(
    private val api: TmdbApiService,
    private val movieStatusDao: MovieStatusDao
) : MovieRepository {

    // Refresh trigger for watch state collections
    private val _refreshTrigger = MutableStateFlow(0L)

    // Simple in-memory cache of minimal Movie by id to speed up WatchBook retrievals
    private val movieCacheById = mutableMapOf<Int, Movie>()

    override fun pagedMovies(category: MovieCategory): Flow<PagingData<Movie>> {
        // Create a fresh Pager instance each time to ensure complete isolation
        return Pager(
            config = PagingConfig(
                pageSize = 20,
                prefetchDistance = 5,
                initialLoadSize = 20
            ),
            pagingSourceFactory = { 
                // Create a completely new PagingSource instance each time
                HomeMoviesPagingSource(api, category, movieStatusDao) 
            }
        ).flow
    }

    // Legacy toggle method removed from domain

    override suspend fun setMovieWatchState(movieId: Int, watchState: WatchState): Boolean {
        return try {
            Timber.d("Repository: Setting watch state for movie $movieId to $watchState")
            val result = when (watchState) {
                WatchState.NONE -> {
                    Timber.d("Repository: Removing movie $movieId from watched list")
                    movieStatusDao.removeWatchedMovie(movieId)
                    Timber.d("Repository: Successfully removed movie $movieId from watched list")
                    false
                }
                else -> {
                    Timber.d("Repository: Adding movie $movieId to watched list with state $watchState")
                    val entity = MovieStatusEntity(movieId, watchState)
                    Timber.d("Repository: Created entity: $entity")
                    movieStatusDao.insertWatchedMovie(entity)
                    Timber.d("Repository: Successfully inserted movie $movieId with state $watchState")
                    true
                }
            }
            
            // Trigger refresh of watch state collections for any change, including NONE
            _refreshTrigger.value = System.currentTimeMillis()
            Timber.d("Repository: Triggered refresh of watch state collections")
            
            result
        } catch (e: Exception) {
            Timber.e(e, "Repository: Failed to set watch state for movie $movieId to $watchState")
            false
        }
    }

    override suspend fun getMovieWatchState(movieId: Int): WatchState {
        return movieStatusDao.getMovieWatchState(movieId) ?: WatchState.NONE
    }

    override fun getMoviesByWatchState(watchState: WatchState): Flow<List<Movie>> {
        return combine(
            movieStatusDao.getMovieIdsByWatchState(watchState),
            _refreshTrigger
        ) { movieIds, _ ->
            if (movieIds.isEmpty()) return@combine emptyList()

            // Fetch only missing movies by ID using details endpoint; reuse cache for known ones
            val missingIds = movieIds.filterNot { movieCacheById.containsKey(it) }
            if (missingIds.isNotEmpty()) {
                try {
                    val fetched = fetchMinimalMoviesByIds(missingIds)
                    fetched.forEach { movie -> movieCacheById[movie.id] = movie }
                } catch (e: Exception) {
                    Timber.w(e, "Failed to fetch some movies for WatchBook state $watchState")
                }
            }
            // Build the list in the order of IDs; stamp with current state without extra DB hits
            movieIds.mapNotNull { id ->
                movieCacheById[id]?.copy(watchState = watchState)
            }
        }
    }

    private suspend fun fetchMinimalMoviesByIds(ids: List<Int>): List<Movie> = coroutineScope {
        // Limit concurrency by chunking to avoid hammering the API
        val chunkSize = 6
        val results = mutableListOf<Movie>()
        ids.chunked(chunkSize).forEach { chunk ->
            val deferred = chunk.map { movieId ->
                async {
                    try {
                        val details = api.movieDetails(movieId)
                        // Map details to minimal Movie used by grids/lists
                        Movie(
                            id = details.id,
                            title = details.title,
                            posterPath = details.posterPath,
                            backdropPath = details.backdropPath,
                            overview = details.overview,
                            releaseDate = details.releaseDate,
                            genreIds = details.genres.map { it.id },
                            voteAverage = details.voteAverage,
                            watchState = WatchState.NONE
                        )
                    } catch (_: Exception) {
                        null
                    }
                }
            }
            results += deferred.awaitAll().filterNotNull()
        }
        results
    }

    override fun getMoviesCountByWatchState(watchState: WatchState): Flow<Int> {
        return movieStatusDao.getMoviesCountByWatchState(watchState)
    }
    
    override fun getMovieIdsByWatchState(watchState: WatchState): Flow<List<Int>> {
        return movieStatusDao.getMovieIdsByWatchState(watchState)
    }
    
    /**
     * Force refresh of watch state collections
     * This ensures that getMoviesByWatchState flows emit new data immediately
     */
    override fun refreshWatchStateCollections() {
        _refreshTrigger.value = System.currentTimeMillis()
        Timber.d("Repository: Manually triggered refresh of watch state collections")
    }

    override suspend fun getMovieById(movieId: Int): Movie? {
        // This method can't work without MovieDao, so we'll return null for now
        // In a real implementation, you'd either fetch from API or store movies locally
        Timber.w("getMovieById not implemented - MovieDao was removed")
        return null
    }

    // Legacy watched* methods removed from domain
    
    override suspend fun getMoviesForSection(category: MovieCategory, limit: Int): List<Movie> {
        try {
            Timber.d("Loading movies for section ${category::class.simpleName} with limit $limit")
            
            val allMovies = mutableListOf<Movie>()
            var currentPage = 1
            
            // TMDB returns 20 movies per page, so calculate how many pages we need
            while (allMovies.size < limit && currentPage <= 5) { // Max 5 pages to avoid excessive API calls
                val response = when (category) {
                    MovieCategory.Popular -> api.popularMovies(page = currentPage)
                    MovieCategory.NowPlaying -> api.nowPlayingMovies(page = currentPage)
                    MovieCategory.Upcoming -> api.upcomingMovies(page = currentPage)
                    MovieCategory.TopRated -> api.topRatedMovies(page = currentPage)
                }
                
                if (response.results.isEmpty()) break // No more results
                
                val pageMovies = response.results.map { movieDto -> movieDto.toDomain() }
                allMovies.addAll(pageMovies)
                
                Timber.d("Loaded ${pageMovies.size} movies from page $currentPage for ${category::class.simpleName}")
                currentPage++
            }
            
            val finalMovies = allMovies.take(limit)
            Timber.d("Final result: ${finalMovies.size} movies for section ${category::class.simpleName}")
            return finalMovies
        } catch (e: Exception) {
            Timber.e(e, "Failed to load movies for section ${category::class.simpleName}")
            return emptyList()
        }
    }

    // Movie Details Implementation
    override suspend fun getMovieDetails(movieId: Int): MovieDetails? {
        return try {
            val detailsDto = api.movieDetails(movieId)
            val watchState = movieStatusDao.getMovieWatchState(movieId) ?: WatchState.NONE
            val isWatched = watchState == WatchState.WATCHED
            val base = detailsDto.toDomain(isWatched, watchState)
            // Attach region-specific watch providers if available
            val providersResponse = try { api.movieWatchProviders(movieId) } catch (_: Exception) { null }
            val userRegion = java.util.Locale.getDefault().country
            val regionDto = providersResponse?.results?.get(userRegion)
            val providers = regionDto?.toWatchProviders()
            base.copy(userRegionProviders = providers)
        } catch (e: Exception) {
            Timber.e(e, "Failed to load movie details for ID: $movieId")
            null
        }
    }

    override suspend fun getMovieVideos(movieId: Int): List<Video> {
        return try {
            val videosResponse = api.movieVideos(movieId)
            videosResponse.toDomain()
        } catch (e: Exception) {
            Timber.e(e, "Failed to load movie videos for ID: $movieId")
            emptyList()
        }
    }

    override suspend fun getMovieImages(movieId: Int): MovieImages? {
        return try {
            val imagesResponse = api.movieImages(movieId)
            imagesResponse.toDomain()
        } catch (e: Exception) {
            Timber.e(e, "Failed to load movie images for ID: $movieId")
            null
        }
    }

    override suspend fun getMovieCredits(movieId: Int): MovieCredits? {
        return try {
            val creditsResponse = api.movieCredits(movieId)
            creditsResponse.toDomain()
        } catch (e: Exception) {
            Timber.e(e, "Failed to load movie credits for ID: $movieId")
            null
        }
    }

    override suspend fun getSimilarMovies(movieId: Int): List<Movie> {
        return try {
            val response = api.similarMovies(movieId)
            response.results.map { it.toDomain() }
        } catch (e: Exception) {
            Timber.e(e, "Failed to load similar movies for ID: $movieId")
            emptyList()
        }
    }

    override suspend fun getMovieReviews(movieId: Int): List<Review> {
        return try {
            val reviewsResponse = api.movieReviews(movieId)
            reviewsResponse.toDomain()
        } catch (e: Exception) {
            Timber.e(e, "Failed to load movie reviews for ID: $movieId")
            emptyList()
        }
    }

    override fun observeAllWatchStates(): Flow<Map<Int, WatchState>> {
        return movieStatusDao.getAllWatchedMovies().map { list ->
            list.associate { it.movieId to it.watchState }
        }
    }
}
