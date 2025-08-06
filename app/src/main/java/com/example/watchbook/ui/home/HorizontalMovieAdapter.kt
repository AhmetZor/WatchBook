package com.example.watchbook.ui.home


import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import com.example.watchbook.databinding.ItemMovieStampGridBinding
import androidx.core.view.isVisible
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.example.watchbook.domain.model.Movie
import com.example.watchbook.utils.MovieDiffUtil
import com.example.watchbook.utils.HapticUtils
import com.example.watchbook.utils.ImageLoader
import timber.log.Timber

class HorizontalMovieAdapter(
    private val onClick: (Movie) -> Unit,
    private val onToggleWatched: (Movie) -> Unit,
    private val isWatched: (Int) -> Boolean
) : ListAdapter<Movie, HorizontalMovieAdapter.MovieViewHolder>(MovieDiffUtil) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): MovieViewHolder {
        val binding = ItemMovieStampGridBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return MovieViewHolder(binding)
    }

    override fun onBindViewHolder(holder: MovieViewHolder, position: Int) {
        val movie = getItem(position)
        Timber.d("HorizontalMovieAdapter onBindViewHolder - position: $position, movie: ${movie.title}")
        holder.bind(movie)
    }

    inner class MovieViewHolder(private val binding: ItemMovieStampGridBinding) : RecyclerView.ViewHolder(binding.root) {
        private val poster = binding.poster
        private val stampOverlay = binding.stampOverlay
        private val movieTitle = binding.movieTitle


        fun bind(movie: Movie) {
            // Enable enhanced long press
            itemView.isLongClickable = true
            val movieIsWatched = isWatched(movie.id)

            // Set movie title
            movieTitle.text = movie.title
            Timber.d("HorizontalMovieAdapter binding: ${movie.title}")

            // Show/hide stamp overlay based on watched status
            stampOverlay.isVisible = movieIsWatched
            stampOverlay.alpha = 1.0f // Reset to full opacity for proper binding

            // Load poster image using utility
            ImageLoader.loadMoviePoster(poster, movie.posterPath, ImageLoader.SIZE_W500)

            // Click listeners
            itemView.setOnClickListener { onClick(movie) }
            
            itemView.setOnLongClickListener {
                // Strong haptic feedback using utility
                HapticUtils.performStrongVibration(itemView.context)

                // Dramatic stamp animation with corrected logic
                val currentWatchedState = isWatched(movie.id) // Get fresh state
                val newWatchedState = !currentWatchedState
                
                Timber.d("HorizontalMovieAdapter: Long press on ${movie.title} - current: $currentWatchedState, new: $newWatchedState")
                
                // Always make stamp visible during animation
                stampOverlay.visibility = View.VISIBLE
                
                stampOverlay.animate()
                    .scaleX(1.5f)
                    .scaleY(1.5f)
                    .alpha(0.9f)
                    .rotation(15f)
                    .setDuration(200)
                    .withEndAction {
                        stampOverlay.animate()
                            .scaleX(1f)
                            .scaleY(1f)
                            .alpha(if (newWatchedState) 0.75f else 0f)
                            .rotation(0f)
                            .setDuration(200)
                            .withEndAction {
                                if (!newWatchedState) {
                                    stampOverlay.visibility = View.GONE
                                }
                            }
                            .start()
                    }
                    .start()
                
                // Trigger the database update - visual state will update via observer
                onToggleWatched(movie)
                true
            }
        }
    }
    
    /** Update watched status optimistically for a specific movie */
    fun updateMovieWatchedStatusOptimistic(movieId: Int, newWatchedState: Boolean) {
        Timber.d("HorizontalMovieAdapter: Optimistically updating movie $movieId to watched=$newWatchedState")
        
        // Find the movie in current list and update the UI
        val currentList = currentList
        val position = currentList.indexOfFirst { it.id == movieId }
        if (position != -1) {
            // Update just this item
            notifyItemChanged(position)
            Timber.d("HorizontalMovieAdapter: Updated item at position $position for movie $movieId")
        } else {
            Timber.d("HorizontalMovieAdapter: Movie $movieId not found in current list")
        }
    }
}