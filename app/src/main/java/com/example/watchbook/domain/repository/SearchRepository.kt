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
    
    // Genres are now provided by a dedicated GenresRepository
    
    // Streaming providers for filtering are domain-level constants in StreamingProvider companion.
    
    /**
     * Single page search for immediate results (used for search suggestions, etc.)
     */
    suspend fun searchMoviesOnce(
        query: SearchQuery,
        page: Int = 1
    ): SearchResult
}