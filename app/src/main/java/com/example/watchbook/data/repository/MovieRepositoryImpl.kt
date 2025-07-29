package com.example.watchbook.data.repository

import com.example.watchbook.data.mapper.toDomain
import com.example.watchbook.data.remote.api.TmdbApiService
import com.example.watchbook.domain.model.Movie
import com.example.watchbook.domain.model.MovieCategory
import com.example.watchbook.domain.repository.MovieRepository
import com.example.watchbook.utils.Resource
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import javax.inject.Inject

class MovieRepositoryImpl @Inject constructor(
    private val api: TmdbApiService
) : MovieRepository {

    override fun getMovies(category: MovieCategory): Flow<List<Movie>> = flow {
        val movies = when (category) {
            MovieCategory.Popular -> api.popularMovies().results
            // NowPlaying / Upcoming later
        }.map { it.toDomain() }
        emit(movies)
    }
}
