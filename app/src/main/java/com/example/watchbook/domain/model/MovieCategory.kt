package com.example.watchbook.domain.model

sealed class MovieCategory(val path: String) {
    object Popular     : MovieCategory("movie/popular")
    // we’ll add NowPlaying / Upcoming later
}
