// domain/repository/MovieRepository.kt
package com.example.watchbook.domain.repository

import androidx.paging.PagingData
import com.example.watchbook.data.local.entity.WatchState
import com.example.watchbook.domain.model.*
import kotlinx.coroutines.flow.Flow

interface MovieRepository {
    fun pagedMovies(category: MovieCategory): Flow<PagingData<Movie>>
    
    // Get limited movies for sections (not paged)
    suspend fun getMoviesForSection(category: MovieCategory, limit: Int = 10): List<Movie>
    
    // Enhanced Stamp Collection System
    suspend fun toggleWatchedStatus(movieId: Int): Boolean // Returns new watched status (legacy, consider removing)
    suspend fun setMovieWatchState(movieId: Int, watchState: WatchState): Boolean
    suspend fun getMovieWatchState(movieId: Int): WatchState
    suspend fun getMovieById(movieId: Int): Movie?
    
    // Unified watch state methods
    fun getMoviesByWatchState(watchState: WatchState): Flow<List<Movie>>
    fun getMoviesCountByWatchState(watchState: WatchState): Flow<Int>
    fun getMovieIdsByWatchState(watchState: WatchState): Flow<List<Int>> // For efficient watch state checking
    
    // Force refresh watch state collections
    fun refreshWatchStateCollections()
    
    // Legacy methods - consider removing these in favor of getMoviesByWatchState(WatchState.WATCHED)
    fun getWatchedMovies(): Flow<List<Movie>> // Use getMoviesByWatchState(WatchState.WATCHED) instead
    fun getWatchedMoviesCount(): Flow<Int> // Use getMoviesCountByWatchState(WatchState.WATCHED) instead
    fun getWatchedMovieIds(): Flow<List<Int>> // Use getMovieIdsByWatchState(WatchState.WATCHED) instead
    
    // Movie Details
    suspend fun getMovieDetails(movieId: Int): MovieDetails?
    suspend fun getMovieVideos(movieId: Int): List<Video>
    suspend fun getMovieImages(movieId: Int): MovieImages?
    suspend fun getMovieCredits(movieId: Int): MovieCredits?
    suspend fun getSimilarMovies(movieId: Int): List<Movie>
    suspend fun getMovieReviews(movieId: Int): List<Review>
    
    // Genres
    suspend fun getAllGenres(): List<Genre>
    suspend fun getGenresByIds(genreIds: List<Int>): List<Genre>
}
