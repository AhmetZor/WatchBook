package com.example.watchbook.ui.search

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import com.example.watchbook.databinding.ItemMovieSearchBinding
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
        val binding = ItemMovieSearchBinding.inflate(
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

    inner class MovieViewHolder(private val binding: ItemMovieSearchBinding) : RecyclerView.ViewHolder(binding.root) {
        private val poster: ImageView = binding.moviePoster
        private val title: TextView = binding.movieTitle
        private val overview: TextView = binding.movieOverview
        private val releaseDate: TextView = binding.movieReleaseDate
        private val watchedIndicator: ImageView = binding.watchedIndicator

        fun bind(movie: Movie) {
            // Enable enhanced long press
            poster.isLongClickable = true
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
            binding.root.setOnClickListener { onMovieClick(movie) }
            watchedIndicator.setOnClickListener { onToggleWatched(movie) }
            poster.setOnLongClickListener { 
                // Enhanced haptic feedback with VibratorManager
                val vibrator: Vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    val vibratorManager = poster.context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager
                    vibratorManager.defaultVibrator
                } else {
                    @Suppress("DEPRECATION")
                    poster.context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
                }
                
                // Much stronger haptic feedback (2x longer)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    vibrator.vibrate(VibrationEffect.createOneShot(400, VibrationEffect.DEFAULT_AMPLITUDE))
                } else {
                    @Suppress("DEPRECATION")
                    vibrator.vibrate(400)
                }
                
                // Dramatic indicator animation with corrected logic
                val currentWatchedState = isWatched(movie.id) // Get fresh state
                val newWatchedState = !currentWatchedState
                
                android.util.Log.d("SearchMoviesAdapter", "Long press on ${movie.title} - current: $currentWatchedState, new: $newWatchedState")
                
                // Always make indicator visible during animation
                watchedIndicator.visibility = View.VISIBLE
                
                watchedIndicator.animate()
                    .scaleX(1.5f)
                    .scaleY(1.5f)
                    .alpha(0.9f)
                    .rotation(12f)
                    .setDuration(200)
                    .withEndAction {
                        watchedIndicator.animate()
                            .scaleX(1f)
                            .scaleY(1f)
                            .alpha(if (newWatchedState) 0.75f else 0f)
                            .rotation(0f)
                            .setDuration(200)
                            .withEndAction {
                                if (!newWatchedState) {
                                    watchedIndicator.visibility = View.GONE
                                }
                            }
                            .start()
                    }
                    .start()
                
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