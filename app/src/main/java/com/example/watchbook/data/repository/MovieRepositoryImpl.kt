// data/repository/MovieRepositoryImpl.kt
package com.example.watchbook.data.repository

import androidx.paging.*
import com.example.watchbook.data.local.AppDatabase
import com.example.watchbook.data.local.dao.MovieDao
import com.example.watchbook.data.mapper.toDomain
import com.example.watchbook.data.remote.PagedMovieMediator
import com.example.watchbook.data.remote.api.TmdbApiService
import com.example.watchbook.domain.model.Movie
import com.example.watchbook.domain.model.MovieCategory
import com.example.watchbook.domain.repository.MovieRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class MovieRepositoryImpl @Inject constructor(
    private val api: TmdbApiService,
    private val db: AppDatabase,
    private val movieDao: MovieDao          // you can also get via db.movieDao()
) : MovieRepository {

    @OptIn(ExperimentalPagingApi::class)
    override fun pagedMovies(category: MovieCategory): Flow<PagingData<Movie>> {
        val pagingSourceFactory = { movieDao.pagingSource(category.path) }

        return Pager(
            config = PagingConfig(pageSize = 20),
            remoteMediator = PagedMovieMediator(category, api, db),
            pagingSourceFactory = pagingSourceFactory
        ).flow.map { pagingData ->
            pagingData.map { it.toDomain() }
        }
    }

    // Stamp Collection System Implementation
    override suspend fun toggleWatchedStatus(movieId: Int): Boolean {
        val currentMovie = movieDao.getMovieById(movieId)
        val newWatchedStatus = !(currentMovie?.isWatched ?: false)
        movieDao.updateWatchedStatus(movieId, newWatchedStatus)
        return newWatchedStatus
    }

    override suspend fun getMovieById(movieId: Int): Movie? {
        return movieDao.getMovieById(movieId)?.toDomain()
    }

    override fun getWatchedMovies(): Flow<List<Movie>> {
        return movieDao.getWatchedMovies().map { entities ->
            entities.map { it.toDomain() }
        }
    }

    override fun getWatchedMoviesCount(): Flow<Int> {
        return movieDao.getWatchedMoviesCount()
    }
}
