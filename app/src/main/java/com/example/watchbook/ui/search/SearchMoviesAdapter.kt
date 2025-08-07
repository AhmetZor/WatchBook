package com.example.watchbook.ui.search


import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import com.example.watchbook.databinding.ItemMovieUnifiedBinding
import androidx.paging.PagingDataAdapter
import androidx.recyclerview.widget.RecyclerView
import com.example.watchbook.R
import com.example.watchbook.domain.model.Movie
import com.example.watchbook.utils.MovieDiffUtil
import com.example.watchbook.utils.ImageLoader

class SearchMoviesAdapter(
    private val onMovieClick: (Movie) -> Unit,
    private val onToggleWatched: (Movie) -> Unit,
    private val isWatched: (Int) -> Boolean
) : PagingDataAdapter<Movie, SearchMoviesAdapter.MovieViewHolder>(MovieDiffUtil) {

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
        private val poster: ImageView = binding.moviePoster
        private val title: TextView = binding.movieTitle
        private val overview: TextView = binding.movieOverview
        private val releaseDate: TextView = binding.movieReleaseDate
        private val watchedIndicator: ImageView = binding.watchedIndicator

        fun bind(movie: Movie) {
            title.text = movie.title
            overview.text = movie.overview ?: "No overview available"
            releaseDate.text = movie.releaseDate?.let { 
                // Extract year from date (format: "YYYY-MM-DD")
                it.take(4)
            } ?: "Unknown"

            // Load poster image using utility
            ImageLoader.loadMoviePoster(poster, movie.posterPath)

            // Update watched indicator
            val watched = isWatched(movie.id)
            watchedIndicator.visibility = if (watched) View.VISIBLE else View.GONE
            watchedIndicator.setImageResource(R.drawable.ic_stamp_watched)

            // Click handlers
            binding.root.setOnClickListener { onMovieClick(movie) }
            watchedIndicator.setOnClickListener { onToggleWatched(movie) }
        }
    }


}