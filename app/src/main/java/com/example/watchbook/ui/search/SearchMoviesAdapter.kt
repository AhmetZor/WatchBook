package com.example.watchbook.ui.search

import android.annotation.SuppressLint
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.paging.PagingDataAdapter
import androidx.recyclerview.widget.RecyclerView
import com.example.watchbook.domain.model.WatchState
import com.example.watchbook.databinding.ItemMovieUnifiedBinding
import com.example.watchbook.domain.model.Movie
import com.example.watchbook.ui.components.FullScreenMovieCardManager
import com.example.watchbook.ui.common.MovieCardBinder
import com.example.watchbook.utils.MovieDiffUtil

class SearchMoviesAdapter(
    private val onMovieClick: (Movie) -> Unit,
    private val onWatchStateChanged: ((Movie, WatchState) -> Unit)? = null,
    private val fullScreenManager: FullScreenMovieCardManager? = null
) : PagingDataAdapter<Movie, SearchMoviesAdapter.MovieViewHolder>(MovieDiffUtil) {

    // Optimistic UI overrides so stamp updates immediately after swipe
    private val pendingWatchStates: MutableMap<Int, WatchState> = mutableMapOf()

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): MovieViewHolder {
        val binding = ItemMovieUnifiedBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return MovieViewHolder(binding)
    }

    override fun onBindViewHolder(holder: MovieViewHolder, position: Int) {
        val movie = getItem(position)
        if (movie != null) {
            holder.bind(movie)
        }
    }

    inner class MovieViewHolder(private val binding: ItemMovieUnifiedBinding) : RecyclerView.ViewHolder(binding.root) {
        @SuppressLint("ClickableViewAccessibility")
        fun bind(movie: Movie) {
            MovieCardBinder.bindUnifiedCard(
                binding = binding,
                movie = movie,
                onClick = onMovieClick,
                onWatchStateChanged = onWatchStateChanged,
                fullScreenManager = fullScreenManager,
                pendingWatchStates = pendingWatchStates
            )
        }

    }
}