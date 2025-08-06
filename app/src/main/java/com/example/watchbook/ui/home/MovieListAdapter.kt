package com.example.watchbook.ui.home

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
import com.example.watchbook.databinding.ItemMovieListBinding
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
    
    private var recyclerView: RecyclerView? = null
    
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
        val binding = ItemMovieListBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return MovieViewHolder(binding)
    }

    override fun onAttachedToRecyclerView(recyclerView: RecyclerView) {
        super.onAttachedToRecyclerView(recyclerView)
        this.recyclerView = recyclerView
    }

    override fun onDetachedFromRecyclerView(recyclerView: RecyclerView) {
        super.onDetachedFromRecyclerView(recyclerView)
        this.recyclerView = null
    }

    override fun onBindViewHolder(holder: MovieViewHolder, position: Int) {
        val movie = getItem(position)
        // PERFORMANCE FIX: Remove excessive logging that was spamming logcat and slowing UI
        if (movie != null) {
            holder.bind(movie)
        }
        // Note: With enablePlaceholders = false, we shouldn't get null items anymore
    }

    /**
     * Optimistically update the watched badge for a specific movie
     */
    fun updateMovieWatchedStatusOptimistic(movieId: Int, newWatchedState: Boolean) {
        recyclerView?.let { rv ->
            // Find the currently visible ViewHolder for this movie
            for (i in 0 until rv.childCount) {
                val child = rv.getChildAt(i)
                val viewHolder = rv.getChildViewHolder(child) as? MovieViewHolder
                if (viewHolder != null) {
                    val position = viewHolder.bindingAdapterPosition
                    val movie = getItem(position)
                    if (position != RecyclerView.NO_POSITION && 
                        movie != null && 
                        movie.id == movieId) {
                        // Optimistically update the badge visibility
                        viewHolder.updateWatchedBadgeOptimistic(newWatchedState)
                        return
                    }
                }
            }
        }
    }

    inner class MovieViewHolder(private val binding: ItemMovieListBinding) : RecyclerView.ViewHolder(binding.root) {
        private val poster = binding.poster
        private val movieTitle = binding.movieTitle
        private val movieOverview = binding.movieOverview
        private val movieReleaseDate = binding.movieReleaseDate
        private val watchedBadge = binding.watchedBadge
        private val vibrator: Vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val vibratorManager = binding.root.context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager
            vibratorManager.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            binding.root.context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
        }

        fun bind(movie: Movie) {
            // Enable enhanced long press
            itemView.isLongClickable = true
            val imageUrl = "https://image.tmdb.org/t/p/w500${movie.posterPath}"
            val movieIsWatched = isWatched(movie.id)

            // PERFORMANCE FIX: Removed excessive debug logging that was spamming logcat

            // Set movie data
            movieTitle.text = movie.title
            movieOverview.text = movie.overview ?: "No overview available"
            movieReleaseDate.text = if (movie.releaseDate?.length ?: 0 >= 4) {
                movie.releaseDate!!.substring(0, 4)
            } else {
                "Unknown"
            }

            // Show/hide watched badge
            watchedBadge.isVisible = movieIsWatched
            watchedBadge.alpha = 1.0f // Reset to full opacity for proper binding

            // Load poster image with better placeholders
            poster.load(imageUrl) {
                placeholder(R.drawable.ic_launcher_foreground)
                error(R.drawable.ic_launcher_foreground)
                crossfade(300)
                listener(
                    onSuccess = { _, _ -> 
                        // Image loaded successfully
                    },
                    onError = { _, error -> 
                        timber.log.Timber.e("List image failed for ${movie.title}: ${error.throwable.message}")
                    }
                )
            }

            // Click listeners
            itemView.setOnClickListener { onClick(movie) }
            itemView.setOnLongClickListener {
                timber.log.Timber.d("Long press detected for ${movie.title}")
                
                // Much stronger haptic feedback (2x longer)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    vibrator.vibrate(VibrationEffect.createOneShot(400, VibrationEffect.DEFAULT_AMPLITUDE))
                } else {
                    @Suppress("DEPRECATION")
                    vibrator.vibrate(400)
                }
                
                // Dramatic badge animation with corrected logic
                val currentWatchedState = isWatched(movie.id) // Get fresh state
                val newWatchedState = !currentWatchedState
                
                timber.log.Timber.d("MovieListAdapter: Long press on ${movie.title} - current: $currentWatchedState, new: $newWatchedState")
                
                // Always make badge visible during animation
                watchedBadge.visibility = View.VISIBLE
                
                watchedBadge.animate()
                    .scaleX(1.4f)
                    .scaleY(1.4f)
                    .alpha(0.9f)
                    .rotation(10f)
                    .setDuration(200)
                    .withEndAction {
                        watchedBadge.animate()
                            .scaleX(1f)
                            .scaleY(1f)
                            .alpha(if (newWatchedState) 0.75f else 0f)
                            .rotation(0f)
                            .setDuration(200)
                            .withEndAction {
                                if (!newWatchedState) {
                                    watchedBadge.visibility = View.GONE
                                }
                            }
                            .start()
                    }
                    .start()
                
                // Trigger the database update - visual state will update via observer
                onToggleWatched(movie)
                true // Consume the event
            }
        }

        /**
         * Optimistically update the watched badge visibility
         */
        fun updateWatchedBadgeOptimistic(newWatchedState: Boolean) {
            watchedBadge.isVisible = newWatchedState
            watchedBadge.alpha = 1.0f // Reset alpha after update
            timber.log.Timber.d("Updated list watched badge: $newWatchedState")
        }
    }
}