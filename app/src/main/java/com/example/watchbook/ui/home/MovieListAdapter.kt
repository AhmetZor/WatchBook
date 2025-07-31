package com.example.watchbook.ui.home

import android.content.Context
import android.os.VibrationEffect
import android.os.Vibrator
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
    
    init {
        timber.log.Timber.d("MovieListAdapter created")
    }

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
        timber.log.Timber.d("MovieListAdapter onBindViewHolder - position: $position, movie: ${movie?.title}")
        if (movie != null) {
            holder.bind(movie)
        } else {
            timber.log.Timber.w("MovieListAdapter - movie at position $position is null")
        }
    }

    inner class MovieViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        private val poster = view.findViewById<ImageView>(R.id.poster)
        private val movieTitle = view.findViewById<TextView>(R.id.movieTitle)
        private val movieOverview = view.findViewById<TextView>(R.id.movieOverview)
        private val movieReleaseDate = view.findViewById<TextView>(R.id.movieReleaseDate)
        private val watchedBadge = view.findViewById<androidx.cardview.widget.CardView>(R.id.watchedBadge)
        private val vibrator = view.context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator

        fun bind(movie: Movie) {
            val imageUrl = "https://image.tmdb.org/t/p/w500${movie.posterPath}"
            val movieIsWatched = isWatched(movie.id)

            timber.log.Timber.d("=== LIST ADAPTER BINDING: ${movie.title} ===")
            timber.log.Timber.d("Movie ID: ${movie.id}, Overview: ${movie.overview?.take(50)}")
            timber.log.Timber.d("Poster URL: $imageUrl")

            // Set movie data
            movieTitle.text = movie.title
            movieOverview.text = movie.overview ?: "No overview available"
            movieReleaseDate.text = movie.releaseDate?.substring(0, 4) ?: "Unknown"

            // Show/hide watched badge
            watchedBadge.isVisible = movieIsWatched

            // Load poster image with better placeholders
            poster.load(imageUrl) {
                placeholder(R.drawable.ic_launcher_foreground)
                error(R.drawable.ic_launcher_foreground)
                crossfade(300)
                listener(
                    onSuccess = { _, _ -> 
                        timber.log.Timber.d("List image loaded successfully for ${movie.title}")
                    },
                    onError = { _, error -> 
                        timber.log.Timber.e("List image failed for ${movie.title}: ${error.throwable.message}")
                    }
                )
            }

            // Click listeners
            itemView.setOnClickListener { onClick(movie) }
            itemView.setOnLongClickListener {
                val currentWatchedState = isWatched(movie.id)
                timber.log.Timber.d("Long press detected for ${movie.title}, current isWatched: $currentWatchedState")
                
                // Immediate visual feedback - toggle watched badge instantly
                val newWatchedState = !currentWatchedState
                watchedBadge.isVisible = newWatchedState
                
                // Haptic feedback
                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
                    vibrator.vibrate(VibrationEffect.createOneShot(100, VibrationEffect.DEFAULT_AMPLITUDE))
                } else {
                    @Suppress("DEPRECATION")
                    vibrator.vibrate(100)
                }
                
                // Update database in background
                onToggleWatched(movie)
                true // Consume the event
            }
        }
    }
}