package com.example.watchbook.ui.components

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.example.watchbook.databinding.ItemMovieCardBinding
import com.example.watchbook.domain.model.Movie
import com.example.watchbook.data.local.entity.WatchState
import timber.log.Timber

class MovieCardAdapter(
    private val onMovieClick: (Movie) -> Unit,
    private val onWatchStateChanged: ((Movie, WatchState) -> Unit)? = null
) : ListAdapter<Movie, MovieCardAdapter.MovieCardViewHolder>(MovieCardDiffCallback()) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): MovieCardViewHolder {
        val binding = ItemMovieCardBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return MovieCardViewHolder(binding)
    }

    override fun onBindViewHolder(holder: MovieCardViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    inner class MovieCardViewHolder(
        private val binding: ItemMovieCardBinding
    ) : RecyclerView.ViewHolder(binding.root) {

        fun bind(movie: Movie) {
            // Set to non-interactive mode for grid/list views
            binding.movieCard.setInteractive(false)
            
            // Bind movie data
            binding.movieCard.bind(movie)
            
            // Set click listeners
            binding.movieCard.setOnCardClicked { clickedMovie ->
                Timber.d("Movie card clicked: ${clickedMovie.title}")
                onMovieClick(clickedMovie)
            }
            
            // Set watch state listener if provided
            onWatchStateChanged?.let { listener ->
                binding.movieCard.setOnWatchStateChanged { movie, watchState ->
                    listener(movie, watchState)
                }
            }
        }
    }

    private class MovieCardDiffCallback : DiffUtil.ItemCallback<Movie>() {
        override fun areItemsTheSame(oldItem: Movie, newItem: Movie): Boolean {
            return oldItem.id == newItem.id
        }

        override fun areContentsTheSame(oldItem: Movie, newItem: Movie): Boolean {
            return oldItem == newItem
        }
    }
}

