// domain/repository/MovieRepository.kt
package com.example.watchbook.domain.repository

import androidx.paging.PagingData
import com.example.watchbook.domain.model.*
import kotlinx.coroutines.flow.Flow

interface MovieRepository {
    fun pagedMovies(category: MovieCategory): Flow<PagingData<Movie>>
    
    // Get limited movies for sections (not paged)
    suspend fun getMoviesForSection(category: MovieCategory, limit: Int = 10): List<Movie>
    
    // Stamp Collection System
    suspend fun toggleWatchedStatus(movieId: Int): Boolean // Returns new watched status
    suspend fun getMovieById(movieId: Int): Movie?
    fun getWatchedMovies(): Flow<List<Movie>>
    fun getWatchedMoviesCount(): Flow<Int>
    fun getWatchedMovieIds(): Flow<List<Int>> // For efficient watched status checking
    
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
