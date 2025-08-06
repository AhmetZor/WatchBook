package com.example.watchbook.ui.home


import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import com.example.watchbook.databinding.ItemMovieUnifiedBinding
import androidx.core.view.isVisible
import androidx.paging.PagingDataAdapter
import androidx.recyclerview.widget.RecyclerView
import com.example.watchbook.domain.model.Movie
import com.example.watchbook.utils.MovieDiffUtil
import com.example.watchbook.utils.HapticUtils
import com.example.watchbook.utils.ImageLoader

class MovieListAdapter(
    private val onClick: (Movie) -> Unit,
    private val onToggleWatched: (Movie) -> Unit,
    private val isWatched: (Int) -> Boolean
) : PagingDataAdapter<Movie, MovieListAdapter.MovieViewHolder>(MovieDiffUtil) {
    
    private var recyclerView: RecyclerView? = null
    
    init {
        timber.log.Timber.d("MovieListAdapter created")
    }



    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): MovieViewHolder {
        val binding = ItemMovieUnifiedBinding.inflate(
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

    inner class MovieViewHolder(private val binding: ItemMovieUnifiedBinding) : RecyclerView.ViewHolder(binding.root) {
        private val poster = binding.moviePoster
        private val movieTitle = binding.movieTitle
        private val movieOverview = binding.movieOverview
        private val movieReleaseDate = binding.movieReleaseDate
        private val watchedBadge = binding.watchedIndicator


        fun bind(movie: Movie) {
            // Enable enhanced long press
            itemView.isLongClickable = true
            val movieIsWatched = isWatched(movie.id)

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

            // Load poster image using utility
            ImageLoader.loadMoviePoster(poster, movie.posterPath, ImageLoader.SIZE_W500)

            // Click listeners
            itemView.setOnClickListener { onClick(movie) }
            itemView.setOnLongClickListener {
                timber.log.Timber.d("Long press detected for ${movie.title}")
                
                // Strong haptic feedback using utility
                HapticUtils.performStrongVibration(itemView.context)
                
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