package com.example.watchbook.data.remote.api

import com.example.watchbook.data.remote.dto.MovieDto
import com.example.watchbook.data.remote.dto.PagedResponseDto
import retrofit2.http.GET
import retrofit2.http.Query

interface TmdbApiService {

    @GET("movie/popular")
    suspend fun popularMovies(
        @Query("page") page: Int = 1,
        @Query("language") language: String = "en-US"
    ): PagedResponseDto<MovieDto>

    // Endpoints for now_playing / upcoming / detail etc. will come later
}
