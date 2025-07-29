package com.example.watchbook.domain.repository

import com.example.watchbook.domain.model.Movie
import com.example.watchbook.domain.model.MovieCategory
import kotlinx.coroutines.flow.Flow

interface MovieRepository {
    fun getMovies(category: MovieCategory): Flow<List<Movie>>
}
