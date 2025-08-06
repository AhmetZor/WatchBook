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
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_movie_list, parent, false)
        return MovieViewHolder(view)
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
                
                // Haptic feedback
                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
                    vibrator.vibrate(VibrationEffect.createOneShot(100, VibrationEffect.DEFAULT_AMPLITUDE))
                } else {
                    @Suppress("DEPRECATION")
                    vibrator.vibrate(100)
                }
                
                // Add visual loading feedback
                watchedBadge.alpha = 0.5f // Semi-transparent to show "processing"
                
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