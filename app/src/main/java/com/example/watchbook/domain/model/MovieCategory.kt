package com.example.watchbook.domain.model

sealed class MovieCategory {
    object Popular     : MovieCategory()
    object NowPlaying  : MovieCategory()
    object Upcoming    : MovieCategory()
    object TopRated    : MovieCategory()
    
    companion object {
        fun getAll() = listOf(Popular, NowPlaying, Upcoming, TopRated)
    }
}
