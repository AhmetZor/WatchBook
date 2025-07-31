package com.example.watchbook.data.remote.api

import com.example.watchbook.data.remote.dto.MovieDto
import com.example.watchbook.data.remote.dto.PagedResponseDto
import com.example.watchbook.data.remote.dto.MovieDetailsDto
import com.example.watchbook.data.remote.dto.VideosResponseDto
import com.example.watchbook.data.remote.dto.ImagesResponseDto
import com.example.watchbook.data.remote.dto.CreditsResponseDto
import com.example.watchbook.data.remote.dto.ReviewsResponseDto
import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query

interface TmdbApiService {

    // Movie Lists
    @GET("movie/popular")
    suspend fun popularMovies(
        @Query("page") page: Int = 1,
        @Query("language") language: String = "en-US"
    ): PagedResponseDto<MovieDto>

    @GET("movie/now_playing")
    suspend fun nowPlayingMovies(
        @Query("page") page: Int = 1,
        @Query("language") language: String = "en-US"
    ): PagedResponseDto<MovieDto>

    @GET("movie/upcoming")
    suspend fun upcomingMovies(
        @Query("page") page: Int = 1,
        @Query("language") language: String = "en-US"
    ): PagedResponseDto<MovieDto>

    @GET("movie/top_rated")
    suspend fun topRatedMovies(
        @Query("page") page: Int = 1,
        @Query("language") language: String = "en-US"
    ): PagedResponseDto<MovieDto>

    // Movie Details
    @GET("movie/{movie_id}")
    suspend fun movieDetails(
        @Path("movie_id") movieId: Int,
        @Query("language") language: String = "en-US"
    ): MovieDetailsDto

    @GET("movie/{movie_id}/videos")
    suspend fun movieVideos(
        @Path("movie_id") movieId: Int,
        @Query("language") language: String = "en-US"
    ): VideosResponseDto

    @GET("movie/{movie_id}/images")
    suspend fun movieImages(
        @Path("movie_id") movieId: Int,
        @Query("include_image_language") includeImageLanguage: String = "en,null"
    ): ImagesResponseDto

    @GET("movie/{movie_id}/credits")
    suspend fun movieCredits(
        @Path("movie_id") movieId: Int,
        @Query("language") language: String = "en-US"
    ): CreditsResponseDto

    @GET("movie/{movie_id}/similar")
    suspend fun similarMovies(
        @Path("movie_id") movieId: Int,
        @Query("page") page: Int = 1,
        @Query("language") language: String = "en-US"
    ): PagedResponseDto<MovieDto>

    @GET("movie/{movie_id}/reviews")
    suspend fun movieReviews(
        @Path("movie_id") movieId: Int,
        @Query("page") page: Int = 1,
        @Query("language") language: String = "en-US"
    ): ReviewsResponseDto
}
