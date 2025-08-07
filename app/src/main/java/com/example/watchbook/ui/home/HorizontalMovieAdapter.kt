package com.example.watchbook.ui.home

import android.os.Handler
import android.os.Looper
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.example.watchbook.databinding.ItemMovieStampGridBinding
import com.example.watchbook.domain.model.Movie
import com.example.watchbook.data.local.entity.WatchState
import com.example.watchbook.utils.MovieDiffUtil
import com.example.watchbook.utils.HapticUtils
import com.example.watchbook.utils.ImageLoader
import com.example.watchbook.ui.components.FullScreenMovieCardManager
import kotlin.math.pow
import kotlin.math.sqrt
import kotlin.math.abs
import timber.log.Timber

class HorizontalMovieAdapter(
    private val onClick: (Movie) -> Unit,
    private val onToggleWatched: (Movie) -> Unit,
    private val isWatched: (Int) -> Boolean,
    private val fullScreenManager: FullScreenMovieCardManager? = null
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
        
        // Long press detection
        private val longPressHandler = Handler(Looper.getMainLooper())
        private var longPressRunnable: Runnable? = null
        private var isLongPressActive = false
        private var initialTouchX = 0f
        private var initialTouchY = 0f

        fun bind(movie: Movie) {
            val movieIsWatched = isWatched(movie.id)

            // Set movie title
            movieTitle.text = movie.title
            Timber.d("HorizontalMovieAdapter binding: ${movie.title}")

            // Show/hide stamp overlay based on watched status
            stampOverlay.isVisible = movieIsWatched
            stampOverlay.alpha = if (movieIsWatched) 0.75f else 0f

            // Load poster image using utility
            ImageLoader.loadMoviePoster(poster, movie.posterPath, ImageLoader.SIZE_W500)

            // Click listeners
            itemView.setOnClickListener { onClick(movie) }
            
            // Long press touch handling
            itemView.setOnTouchListener { _, event ->
                when (event.action) {
                    android.view.MotionEvent.ACTION_DOWN -> {
                        initialTouchX = event.rawX
                        initialTouchY = event.rawY
                        isLongPressActive = false
                        
                        // Start long press detection
                        longPressRunnable = Runnable {
                            isLongPressActive = true
                            Timber.d("Long press detected on ${movie.title} - starting seamless interaction")
                            HapticUtils.performStrongVibration(itemView.context)
                            
                            // Prevent parent from intercepting touch events
                            itemView.parent?.requestDisallowInterceptTouchEvent(true)
                            
                            // Start the full-screen interaction
                            fullScreenManager?.startSeamlessInteraction(
                                movie = movie,
                                initialTouchX = initialTouchX,
                                initialTouchY = initialTouchY,
                                sourceView = itemView,
                                onWatchStateChanged = { clickedMovie, watchState ->
                                    Timber.d("FullScreenMovieCardManager: ${clickedMovie.title} marked as $watchState")
                                    when (watchState) {
                                        WatchState.WATCHED -> { if (!isWatched(clickedMovie.id)) { onToggleWatched(clickedMovie) } }
                                        WatchState.WILL_WATCH -> { Timber.d("Movie ${clickedMovie.title} marked as Will Watch") }
                                        WatchState.NOT_INTERESTED -> { Timber.d("Movie ${clickedMovie.title} marked as Not Interested") }
                                        WatchState.NONE -> { if (isWatched(clickedMovie.id)) { onToggleWatched(clickedMovie) } }
                                    }
                                },
                                onCardClicked = { clickedMovie ->
                                    Timber.d("FullScreenMovieCardManager: Card clicked: ${clickedMovie.title}")
                                    onClick(clickedMovie)
                                }
                            )
                        }
                        
                        // Schedule long press detection (1 second delay)
                        longPressHandler.postDelayed(longPressRunnable!!, 1000)
                        false // Don't consume the event yet
                    }
                    android.view.MotionEvent.ACTION_MOVE -> {
                        if (isLongPressActive) {
                            // Full-screen interaction is active, handle movement
                            itemView.parent?.requestDisallowInterceptTouchEvent(true)
                            fullScreenManager?.handleTouchMove(event.rawX, event.rawY)
                            true
                        } else {
                            // Check if finger moved too far from initial position
                            val deltaX = abs(event.rawX - initialTouchX)
                            val deltaY = abs(event.rawY - initialTouchY)
                            val distance = sqrt(deltaX.pow(2) + deltaY.pow(2))
                            
                            if (distance > 50f) {
                                // Finger moved too far, cancel long press
                                longPressRunnable?.let { longPressHandler.removeCallbacks(it) }
                                longPressRunnable = null
                            }
                            false // Don't consume the event
                        }
                    }
                    android.view.MotionEvent.ACTION_UP -> {
                        if (isLongPressActive) {
                            // Full-screen interaction is active, end it
                            itemView.parent?.requestDisallowInterceptTouchEvent(false)
                            fullScreenManager?.handleTouchUp(event.rawX, event.rawY)
                            isLongPressActive = false
                            true
                        } else {
                            // Cancel long press detection
                            longPressRunnable?.let { longPressHandler.removeCallbacks(it) }
                            longPressRunnable = null
                            false
                        }
                    }
                    android.view.MotionEvent.ACTION_CANCEL -> {
                        if (isLongPressActive) {
                            // Full-screen interaction is active, cancel it
                            itemView.parent?.requestDisallowInterceptTouchEvent(false)
                            fullScreenManager?.handleTouchCancel()
                            isLongPressActive = false
                            true
                        } else {
                            // Cancel long press detection
                            longPressRunnable?.let { longPressHandler.removeCallbacks(it) }
                            longPressRunnable = null
                            false
                        }
                    }
                    else -> false
                }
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