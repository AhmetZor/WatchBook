package com.example.watchbook.data.repository

import com.example.watchbook.data.mapper.toGenreDomain
import com.example.watchbook.data.remote.api.TmdbApiService
import com.example.watchbook.domain.model.Genre
import com.example.watchbook.domain.repository.GenresRepository
import javax.inject.Inject

class GenresRepositoryImpl @Inject constructor(
    private val api: TmdbApiService
) : GenresRepository {

    override suspend fun getAllGenres(): List<Genre> {
        return api.movieGenres().genres.map { it.toGenreDomain() }
    }

    override suspend fun getGenresByIds(ids: List<Int>): List<Genre> {
        if (ids.isEmpty()) return emptyList()
        val all = getAllGenres()
        val idSet = ids.toSet()
        return all.filter { it.id in idSet }
    }
}



















