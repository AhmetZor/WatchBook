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
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import coil.load
import com.example.watchbook.R
import com.example.watchbook.domain.model.Movie
import timber.log.Timber

class HorizontalMovieAdapter(
    private val onClick: (Movie) -> Unit,
    private val onToggleWatched: (Movie) -> Unit,
    private val isWatched: (Int) -> Boolean
) : ListAdapter<Movie, HorizontalMovieAdapter.MovieViewHolder>(DIFF_CALLBACK) {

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
            .inflate(R.layout.item_movie_stamp_grid, parent, false)
        return MovieViewHolder(view)
    }

    override fun onBindViewHolder(holder: MovieViewHolder, position: Int) {
        val movie = getItem(position)
        Timber.d("HorizontalMovieAdapter onBindViewHolder - position: $position, movie: ${movie.title}")
        holder.bind(movie)
    }

    inner class MovieViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        private val poster = view.findViewById<ImageView>(R.id.poster)
        private val stampOverlay = view.findViewById<ImageView>(R.id.stampOverlay)
        private val movieTitle = view.findViewById<TextView>(R.id.movieTitle)
        @Suppress("DEPRECATION")
        private val vibrator = view.context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator

        fun bind(movie: Movie) {
            val imageUrl = "https://image.tmdb.org/t/p/w500${movie.posterPath}"
            val movieIsWatched = isWatched(movie.id)

            // Set movie title
            movieTitle.text = movie.title
            Timber.d("HorizontalMovieAdapter binding: ${movie.title}")

            // Show/hide stamp overlay based on watched status
            stampOverlay.isVisible = movieIsWatched
            stampOverlay.alpha = 1.0f // Reset to full opacity for proper binding

            // Load poster image
            poster.load(imageUrl) {
                placeholder(R.drawable.ic_launcher_foreground)
                error(R.drawable.ic_launcher_foreground)
                listener(
                    onSuccess = { _, _ -> 
                        Timber.d("Image loaded successfully for ${movie.title}")
                    },
                    onError = { _, error -> 
                        Timber.e("Failed to load image for ${movie.title}: ${error.throwable.message}")
                    }
                )
            }

            // Click listeners
            itemView.setOnClickListener { onClick(movie) }
            
            itemView.setOnLongClickListener {
                // Haptic feedback
                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
                    vibrator.vibrate(VibrationEffect.createOneShot(100, VibrationEffect.DEFAULT_AMPLITUDE))
                } else {
                    @Suppress("DEPRECATION")
                    vibrator.vibrate(100)
                }

                // Add visual loading feedback
                stampOverlay.alpha = 0.5f // Semi-transparent to show "processing"
                
                // Trigger the database update - visual state will update via observer
                onToggleWatched(movie)
                true
            }
        }
    }
}