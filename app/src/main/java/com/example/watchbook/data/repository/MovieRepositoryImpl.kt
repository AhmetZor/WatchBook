// data/repository/MovieRepositoryImpl.kt
package com.example.watchbook.data.repository

import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.PagingData
import com.example.watchbook.data.local.AppDatabase
import com.example.watchbook.data.local.dao.MovieDao
import com.example.watchbook.data.local.dao.WatchedMovieDao
import com.example.watchbook.data.local.entity.WatchedMovieEntity
import com.example.watchbook.data.local.entity.WatchState
import com.example.watchbook.data.mapper.toDomain
import com.example.watchbook.data.remote.HomeMoviesPagingSource
import com.example.watchbook.data.remote.api.TmdbApiService
import com.example.watchbook.domain.model.*
import com.example.watchbook.domain.repository.MovieRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import timber.log.Timber
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class MovieRepositoryImpl @Inject constructor(
    private val api: TmdbApiService,
    private val db: AppDatabase,
    private val movieDao: MovieDao,
    private val watchedMovieDao: WatchedMovieDao
) : MovieRepository {

    // Cache for genres to avoid repeated API calls
    private var genresCache: List<Genre>? = null

    override fun pagedMovies(category: MovieCategory): Flow<PagingData<Movie>> {
        return Pager(
            config = PagingConfig(
                pageSize = 20,
                prefetchDistance = 5,
                initialLoadSize = 20
            ),
            pagingSourceFactory = { HomeMoviesPagingSource(api, category, watchedMovieDao) }
        ).flow
    }

    // Enhanced Stamp Collection System Implementation
    override suspend fun toggleWatchedStatus(movieId: Int): Boolean {
        val currentState = watchedMovieDao.getMovieWatchState(movieId)
        
        return when (currentState) {
            WatchState.WATCHED -> {
                // Remove from watched list
                watchedMovieDao.removeWatchedMovie(movieId)
                false
            }
            else -> {
                // Add to watched list
                watchedMovieDao.insertWatchedMovie(WatchedMovieEntity(movieId, WatchState.WATCHED))
                true
            }
        }
    }

    override suspend fun setMovieWatchState(movieId: Int, watchState: WatchState): Boolean {
        return try {
            when (watchState) {
                WatchState.NONE -> {
                    watchedMovieDao.removeWatchedMovie(movieId)
                    false
                }
                else -> {
                    watchedMovieDao.insertWatchedMovie(WatchedMovieEntity(movieId, watchState))
                    true
                }
            }
        } catch (e: Exception) {
            Timber.e(e, "Failed to set watch state for movie $movieId to $watchState")
            false
        }
    }

    override suspend fun getMovieWatchState(movieId: Int): WatchState {
        return watchedMovieDao.getMovieWatchState(movieId) ?: WatchState.NONE
    }

    override fun getMoviesByWatchState(watchState: WatchState): Flow<List<Movie>> {
        return watchedMovieDao.getMoviesByWatchState(watchState).map { movieEntities ->
            movieEntities.map { it.toDomain(isWatched = true) }
        }
    }

    override fun getMoviesCountByWatchState(watchState: WatchState): Flow<Int> {
        return watchedMovieDao.getMoviesCountByWatchState(watchState)
    }

    override suspend fun getMovieById(movieId: Int): Movie? {
        val movieEntity = movieDao.getMovieById(movieId) ?: return null
        val watchState = watchedMovieDao.getMovieWatchState(movieId)
        val isWatched = watchState == WatchState.WATCHED
        return movieEntity.toDomain(isWatched)
    }

    override fun getWatchedMovies(): Flow<List<Movie>> {
        return watchedMovieDao.getWatchedMoviesWithDetails().map { movieEntities ->
            movieEntities.map { it.toDomain(isWatched = true) }
        }
    }

    override fun getWatchedMoviesCount(): Flow<Int> {
        return watchedMovieDao.getWatchedMoviesCount()
    }
    
    override fun getWatchedMovieIds(): Flow<List<Int>> {
        return watchedMovieDao.getWatchedMovieIds()
    }
    
    override suspend fun getMoviesForSection(category: MovieCategory, limit: Int): List<Movie> {
        try {
            Timber.d("Loading movies for section ${category.displayName} with limit $limit")
            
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
                
                Timber.d("Loaded ${pageMovies.size} movies from page $currentPage for ${category.displayName}")
                currentPage++
            }
            
            val finalMovies = allMovies.take(limit)
            Timber.d("Final result: ${finalMovies.size} movies for section ${category.displayName}")
            return finalMovies
        } catch (e: Exception) {
            Timber.e(e, "Failed to load movies for section ${category.displayName}")
            return emptyList()
        }
    }

    // Movie Details Implementation
    override suspend fun getMovieDetails(movieId: Int): MovieDetails? {
        return try {
            val detailsDto = api.movieDetails(movieId)
            val watchState = watchedMovieDao.getMovieWatchState(movieId)
            val isWatched = watchState == WatchState.WATCHED
            detailsDto.toDomain(isWatched)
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

    override suspend fun getAllGenres(): List<Genre> {
        // Return cached genres if available
        genresCache?.let { 
            Timber.d("🎭 Returning ${it.size} cached genres")
            return it 
        }
        
        return try {
            Timber.d("🎭 Loading genres from API...")
            val genresResponse = api.movieGenres()
            val genres = genresResponse.toDomain()
            genresCache = genres // Cache the result
            Timber.d("🎭 Loaded ${genres.size} genres from API: ${genres.map { "${it.id}:${it.name}" }}")
            genres
        } catch (e: Exception) {
            Timber.e(e, "❌ Failed to load genres from API")
            emptyList()
        }
    }

    override suspend fun getGenresByIds(genreIds: List<Int>): List<Genre> {
        if (genreIds.isEmpty()) {
            Timber.d("🎭 getGenresByIds: Empty genre IDs provided")
            return emptyList()
        }
        
        Timber.d("🎭 getGenresByIds: Looking for genres with IDs: $genreIds")
        val allGenres = getAllGenres()
        val foundGenres = allGenres.filter { genre -> genreIds.contains(genre.id) }
        Timber.d("🎭 getGenresByIds: Found ${foundGenres.size} matching genres: ${foundGenres.map { "${it.id}:${it.name}" }}")
        return foundGenres
    }
}
