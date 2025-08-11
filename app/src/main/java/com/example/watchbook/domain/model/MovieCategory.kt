package com.example.watchbook.domain.model

sealed class MovieCategory(val path: String, val displayName: String) {
    object Popular     : MovieCategory("movie/popular", "Popular")
    object NowPlaying  : MovieCategory("movie/now_playing", "In Theaters")
    object Upcoming    : MovieCategory("movie/upcoming", "Upcoming")
    object TopRated    : MovieCategory("movie/top_rated", "Top Rated")
    
    companion object {
        fun getAll() = listOf(Popular, NowPlaying, Upcoming, TopRated)

        fun fromPath(path: String): MovieCategory = when (path) {
            Popular.path -> Popular
            NowPlaying.path -> NowPlaying
            Upcoming.path -> Upcoming
            TopRated.path -> TopRated
            else -> Popular
        }
    }
}
