// domain/repository/MovieRepository.kt
package com.example.watchbook.domain.repository

import androidx.paging.PagingData
import com.example.watchbook.domain.model.Movie
import com.example.watchbook.domain.model.MovieCategory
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
}
