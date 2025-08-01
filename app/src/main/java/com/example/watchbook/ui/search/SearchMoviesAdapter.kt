package com.example.watchbook.ui.search

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.paging.PagingDataAdapter
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.RecyclerView
import coil.load
import com.example.watchbook.R
import com.example.watchbook.domain.model.Movie

class SearchMoviesAdapter(
    private val onMovieClick: (Movie) -> Unit,
    private val onToggleWatched: (Movie) -> Unit,
    private val isWatched: (Int) -> Boolean
) : PagingDataAdapter<Movie, SearchMoviesAdapter.MovieViewHolder>(MOVIE_COMPARATOR) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): MovieViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_movie_search, parent, false)
        return MovieViewHolder(view)
    }

    override fun onBindViewHolder(holder: MovieViewHolder, position: Int) {
        val movie = getItem(position)
        if (movie != null) {
            holder.bind(movie)
        }
    }

    inner class MovieViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val poster: ImageView = itemView.findViewById(R.id.moviePoster)
        private val title: TextView = itemView.findViewById(R.id.movieTitle)
        private val overview: TextView = itemView.findViewById(R.id.movieOverview)
        private val releaseDate: TextView = itemView.findViewById(R.id.movieReleaseDate)
        private val watchedIndicator: ImageView = itemView.findViewById(R.id.watchedIndicator)

        fun bind(movie: Movie) {
            title.text = movie.title
            overview.text = movie.overview ?: "No overview available"
            releaseDate.text = movie.releaseDate?.let { 
                // Extract year from date (format: "YYYY-MM-DD")
                it.take(4)
            } ?: "Unknown"

            // Load poster image
            val imageUrl = movie.posterPath?.let { "https://image.tmdb.org/t/p/w342$it" } ?: ""
            poster.load(imageUrl) {
                placeholder(R.drawable.ic_launcher_foreground)
                error(R.drawable.ic_launcher_foreground)
                crossfade(300)
            }

            // Update watched indicator
            val watched = isWatched(movie.id)
            watchedIndicator.visibility = if (watched) View.VISIBLE else View.GONE
            watchedIndicator.setImageResource(R.drawable.ic_stamp_watched)

            // Click handlers
            itemView.setOnClickListener { onMovieClick(movie) }
            watchedIndicator.setOnClickListener { onToggleWatched(movie) }
            poster.setOnLongClickListener { 
                onToggleWatched(movie)
                true
            }
        }
    }

    companion object {
        private val MOVIE_COMPARATOR = object : DiffUtil.ItemCallback<Movie>() {
            override fun areItemsTheSame(oldItem: Movie, newItem: Movie): Boolean {
                return oldItem.id == newItem.id
            }

            override fun areContentsTheSame(oldItem: Movie, newItem: Movie): Boolean {
                return oldItem == newItem
            }
        }
    }
}