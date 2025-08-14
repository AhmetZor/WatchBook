package com.example.watchbook.ui.home

import android.content.Context
import com.example.watchbook.R
import com.example.watchbook.domain.model.MovieCategory

object MovieCategoryUi {
    fun label(category: MovieCategory): String = when (category) {
        MovieCategory.Popular -> "Popular"
        MovieCategory.NowPlaying -> "Now Playing"
        MovieCategory.Upcoming -> "Upcoming"
        MovieCategory.TopRated -> "Top Rated"
    }

    fun labelRes(category: MovieCategory): Int = when (category) {
        MovieCategory.Popular -> R.string.category_label_popular
        MovieCategory.NowPlaying -> R.string.category_label_now_playing
        MovieCategory.Upcoming -> R.string.category_label_upcoming
        MovieCategory.TopRated -> R.string.category_label_top_rated
    }

    fun label(context: Context, category: MovieCategory): String = context.getString(labelRes(category))
}


