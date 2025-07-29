package com.example.watchbook.domain.model

sealed class MovieCategory(val path: String) {
    object Popular     : MovieCategory("movie/popular")
    object NowPlaying  : MovieCategory("movie/now_playing")
    object Upcoming    : MovieCategory("movie/upcoming")
}
