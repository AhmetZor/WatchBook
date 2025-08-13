package com.example.watchbook.domain.repository

import com.example.watchbook.domain.model.Genre

interface GenresRepository {
    suspend fun getAllGenres(): List<Genre>
    suspend fun getGenresByIds(ids: List<Int>): List<Genre>
}




