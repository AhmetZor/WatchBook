package com.example.watchbook.ui.detail

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import com.example.watchbook.databinding.ItemMoviePosterBinding
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.example.watchbook.domain.model.Movie
import com.example.watchbook.utils.MovieDiffUtil
import com.example.watchbook.utils.ImageLoader

class RelatedMoviesAdapter(
    private val onMovieClick: (Movie) -> Unit,
    private val isWatched: (Int) -> Boolean
) : ListAdapter<Movie, RelatedMoviesAdapter.MovieViewHolder>(MovieDiffUtil) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): MovieViewHolder {
        val binding = ItemMoviePosterBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return MovieViewHolder(binding)
    }

    override fun onBindViewHolder(holder: MovieViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    inner class MovieViewHolder(private val binding: ItemMoviePosterBinding) : RecyclerView.ViewHolder(binding.root) {
        private val moviePoster = binding.moviePoster
        private val watchedBadge = binding.watchedBadge

        fun bind(movie: Movie) {
            val movieIsWatched = isWatched(movie.id)
            watchedBadge.visibility = if (movieIsWatched) View.VISIBLE else View.GONE
            
            ImageLoader.loadMoviePoster(moviePoster, movie.posterPath)
            
            binding.root.setOnClickListener {
                onMovieClick(movie)
            }
        }
    }


}