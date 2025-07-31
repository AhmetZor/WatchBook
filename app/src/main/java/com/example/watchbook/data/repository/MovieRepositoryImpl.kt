// data/repository/MovieRepositoryImpl.kt
package com.example.watchbook.data.repository

import androidx.paging.*
import com.example.watchbook.data.local.AppDatabase
import com.example.watchbook.data.local.dao.MovieDao
import com.example.watchbook.data.local.dao.WatchedMovieDao
import com.example.watchbook.data.local.entity.WatchedMovieEntity
import com.example.watchbook.data.mapper.toDomain
import com.example.watchbook.data.mapper.*
import com.example.watchbook.data.remote.PagedMovieMediator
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

    @OptIn(ExperimentalPagingApi::class)
    override fun pagedMovies(category: MovieCategory): Flow<PagingData<Movie>> {
        val pagingSourceFactory = { movieDao.pagingSource(category.path) }

        return Pager(
            config = PagingConfig(pageSize = 20),
            remoteMediator = PagedMovieMediator(category, api, db),
            pagingSourceFactory = pagingSourceFactory
        ).flow.map { pagingData ->
            pagingData.map { movieEntity ->
                movieEntity.toDomain(isWatched = false) // Default to false, UI will handle watched status separately
            }
        }
    }

    // Stamp Collection System Implementation
    override suspend fun toggleWatchedStatus(movieId: Int): Boolean {
        val isCurrentlyWatched = watchedMovieDao.isMovieWatched(movieId)
        
        if (isCurrentlyWatched) {
            // Remove from watched list
            watchedMovieDao.removeWatchedMovie(movieId)
        } else {
            // Add to watched list
            watchedMovieDao.insertWatchedMovie(WatchedMovieEntity(movieId))
        }
        
        return !isCurrentlyWatched
    }

    override suspend fun getMovieById(movieId: Int): Movie? {
        val movieEntity = movieDao.getMovieById(movieId) ?: return null
        val isWatched = watchedMovieDao.isMovieWatched(movieId)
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
            // Fetch movies from API based on category
            val response = when (category) {
                MovieCategory.Popular -> api.popularMovies(page = 1)
                MovieCategory.NowPlaying -> api.nowPlayingMovies(page = 1)
                MovieCategory.Upcoming -> api.upcomingMovies(page = 1)
                MovieCategory.TopRated -> api.topRatedMovies(page = 1)
            }
            
            val movies = response.results.take(limit).map { movieDto -> movieDto.toDomain() }
            Timber.d("Loaded ${movies.size} movies for section ${category.displayName}")
            return movies
        } catch (e: Exception) {
            Timber.e(e, "Failed to load movies for section ${category.displayName}")
            return emptyList()
        }
    }

    // Movie Details Implementation
    override suspend fun getMovieDetails(movieId: Int): MovieDetails? {
        return try {
            val detailsDto = api.movieDetails(movieId)
            val isWatched = watchedMovieDao.isMovieWatched(movieId)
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
}
