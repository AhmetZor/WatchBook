package com.example.watchbook.ui.home

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.core.view.isVisible
import androidx.paging.PagingDataAdapter
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.RecyclerView
import coil.load
import com.example.watchbook.R
import com.example.watchbook.domain.model.Movie

class MovieListAdapter(
    private val onClick: (Movie) -> Unit,
    private val onToggleWatched: (Movie) -> Unit,
    private val isWatched: (Int) -> Boolean
) : PagingDataAdapter<Movie, MovieListAdapter.MovieViewHolder>(DIFF_CALLBACK) {

    companion object {
        private val DIFF_CALLBACK = object : DiffUtil.ItemCallback<Movie>() {
            override fun areItemsTheSame(oldItem: Movie, newItem: Movie): Boolean {
                return oldItem.id == newItem.id
            }

            override fun areContentsTheSame(oldItem: Movie, newItem: Movie): Boolean {
                return oldItem == newItem
            }
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): MovieViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_movie_list, parent, false)
        return MovieViewHolder(view)
    }

    override fun onBindViewHolder(holder: MovieViewHolder, position: Int) {
        val movie = getItem(position)
        if (movie != null) {
            holder.bind(movie)
        }
    }

    inner class MovieViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        private val poster = view.findViewById<ImageView>(R.id.poster)
        private val movieTitle = view.findViewById<TextView>(R.id.movieTitle)
        private val movieOverview = view.findViewById<TextView>(R.id.movieOverview)
        private val movieReleaseDate = view.findViewById<TextView>(R.id.movieReleaseDate)
        private val watchedIcon = view.findViewById<ImageView>(R.id.watchedIcon)

        fun bind(movie: Movie) {
            val imageUrl = "https://image.tmdb.org/t/p/w500${movie.posterPath}"
            val movieIsWatched = isWatched(movie.id)

            // Set movie data
            movieTitle.text = movie.title
            movieOverview.text = movie.overview ?: "No overview available"
            movieReleaseDate.text = movie.releaseDate?.substring(0, 4) ?: "Unknown"

            // Show/hide watched icon
            watchedIcon.isVisible = movieIsWatched

            // Load poster image
            poster.load(imageUrl) {
                placeholder(R.drawable.ic_launcher_foreground)
                error(R.drawable.ic_launcher_foreground)
            }

            // Click listeners
            itemView.setOnClickListener { onClick(movie) }
            itemView.setOnLongClickListener {
                onToggleWatched(movie)
                true
            }
        }
    }
}