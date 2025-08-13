// domain/repository/MovieRepository.kt
package com.example.watchbook.domain.repository

import androidx.paging.PagingData
import com.example.watchbook.domain.model.WatchState
import com.example.watchbook.domain.model.*
import kotlinx.coroutines.flow.Flow

interface MovieRepository {
    fun pagedMovies(category: MovieCategory): Flow<PagingData<Movie>>
    
    // Get limited movies for sections (not paged)
    suspend fun getMoviesForSection(category: MovieCategory, limit: Int = 10): List<Movie>
    
    // Watch-state operations
    suspend fun setMovieWatchState(movieId: Int, watchState: WatchState): Boolean
    suspend fun getMovieWatchState(movieId: Int): WatchState
    suspend fun getMovieById(movieId: Int): Movie?
    
    // Unified watch state methods
    fun getMoviesByWatchState(watchState: WatchState): Flow<List<Movie>>
    fun getMoviesCountByWatchState(watchState: WatchState): Flow<Int>
    fun getMovieIdsByWatchState(watchState: WatchState): Flow<List<Int>> // For efficient watch state checking
    fun observeAllWatchStates(): Flow<Map<Int, WatchState>>
    
    // Force refresh watch state collections
    fun refreshWatchStateCollections()
    
    // Movie Details
    suspend fun getMovieDetails(movieId: Int): MovieDetails?
    suspend fun getMovieVideos(movieId: Int): List<Video>
    suspend fun getMovieImages(movieId: Int): MovieImages?
    suspend fun getMovieCredits(movieId: Int): MovieCredits?
    suspend fun getSimilarMovies(movieId: Int): List<Movie>
    suspend fun getMovieReviews(movieId: Int): List<Review>
    
    // Genres moved to GenresRepository
}
