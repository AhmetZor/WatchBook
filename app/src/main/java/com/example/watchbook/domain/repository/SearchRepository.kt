package com.example.watchbook.domain.repository

import androidx.paging.PagingData
import com.example.watchbook.domain.model.*
import kotlinx.coroutines.flow.Flow

interface SearchRepository {
    
    /**
     * Search movies with text query and filters using hybrid approach
     * Returns paginated results with infinite scroll support
     */
    fun searchMovies(query: SearchQuery): Flow<PagingData<Movie>>
    
    /**
     * Get available genres for filtering
     */
    suspend fun getAvailableGenres(): List<Genre>
    
    /**
     * Get available streaming providers for filtering
     */
    suspend fun getAvailableStreamingProviders(): List<StreamingProvider>
    
    /**
     * Get watch providers for a specific movie
     */
    suspend fun getMovieWatchProviders(movieId: Int): List<StreamingProvider>
    
    /**
     * Single page search for immediate results (used for search suggestions, etc.)
     */
    suspend fun searchMoviesOnce(
        query: SearchQuery,
        page: Int = 1
    ): SearchResult
}