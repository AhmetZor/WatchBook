package com.example.watchbook.utils

import androidx.recyclerview.widget.DiffUtil
import com.example.watchbook.domain.model.Movie

/**
 * Shared DiffUtil callback for Movie objects.
 * Used across all movie adapters to ensure consistent behavior.
 */
object MovieDiffUtil : DiffUtil.ItemCallback<Movie>() {
    const val PAYLOAD_WATCHED: String = "MOVIE_PAYLOAD_WATCHED"
    const val PAYLOAD_WATCH_STATE: String = "MOVIE_PAYLOAD_WATCH_STATE"
    
    override fun areItemsTheSame(oldItem: Movie, newItem: Movie): Boolean {
        return oldItem.id == newItem.id
    }

    override fun areContentsTheSame(oldItem: Movie, newItem: Movie): Boolean {
        return oldItem == newItem
    }

    override fun getChangePayload(oldItem: Movie, newItem: Movie): Any? {
        if (oldItem.id != newItem.id) return null
        if (oldItem.watchState != newItem.watchState) return PAYLOAD_WATCH_STATE
        if (oldItem.isWatched != newItem.isWatched) return PAYLOAD_WATCHED
        return null
    }
}



