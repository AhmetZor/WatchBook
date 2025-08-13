package com.example.watchbook.ui.home

import android.annotation.SuppressLint
import android.os.Handler
import android.os.Looper
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.example.watchbook.databinding.ItemMovieStampGridBinding
import com.example.watchbook.domain.model.Movie
import com.example.watchbook.domain.model.WatchState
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
    private val fullScreenManager: FullScreenMovieCardManager? = null,
    private val onWatchStateChanged: ((Movie, WatchState) -> Unit)? = null,
    private val getWatchState: (Int) -> WatchState
) : ListAdapter<Movie, HorizontalMovieAdapter.MovieViewHolder>(MovieDiffUtil) {

    // Optimistic UI overrides so stamp updates immediately after swipe
    private val pendingWatchStates: MutableMap<Int, WatchState> = mutableMapOf()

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

    override fun onBindViewHolder(holder: MovieViewHolder, position: Int, payloads: MutableList<Any>) {
        super.onBindViewHolder(holder, position, payloads)
    }

    inner class MovieViewHolder(private val binding: ItemMovieStampGridBinding) : RecyclerView.ViewHolder(binding.root) {
        private val poster = binding.poster
        private val movieTitle = binding.movieTitle
        private val stampOverlay = binding.stampOverlay
        
        // Long press detection
        private val longPressHandler = Handler(Looper.getMainLooper())
        private var longPressRunnable: Runnable? = null
        private var isLongPressActive = false
        private var initialTouchX = 0f
        private var initialTouchY = 0f

        @SuppressLint("ClickableViewAccessibility")
        fun bind(movie: Movie) {

            // Set movie title
            movieTitle.text = movie.title
            Timber.d("HorizontalMovieAdapter binding: ${movie.title}")

            // Load poster image using utility
            ImageLoader.loadMoviePoster(poster, movie.posterPath, ImageLoader.SIZE_W500)

            // Click listeners
            itemView.setOnClickListener {
                // Ask parent to preserve scroll before navigation
                (itemView.parent as? RecyclerView)?.let { rv ->
                    (rv.parent as? RecyclerView)?.let { outer ->
                        outer.post {
                            // Try to find HomeFragment via context tag if available
                        }
                    }
                }
                onClick(movie)
            }

            // Show/hide stamp overlay based on up-to-date watch state (use optimistic override if present)
            val flowState = getWatchState(movie.id)
            val derivedState = pendingWatchStates[movie.id] ?: flowState
            updateStampVisibility(derivedState)
            // If optimistic state converged with flow, drop the override
            if (pendingWatchStates[movie.id] == flowState) {
                pendingWatchStates.remove(movie.id)
            }
            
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
                                        // Propagate the watch state change to the ViewModel
                                        onWatchStateChanged?.invoke(clickedMovie, watchState)
                                        // Optimistically update UI immediately
                                        pendingWatchStates[clickedMovie.id] = watchState
                                        updateStampVisibility(watchState)
                                        when (watchState) {
                                            WatchState.WATCHED -> { Timber.d("Movie ${clickedMovie.title} marked as Watched") }
                                            WatchState.WILL_WATCH -> { Timber.d("Movie ${clickedMovie.title} marked as Will Watch") }
                                            WatchState.NOT_INTERESTED -> { Timber.d("Movie ${clickedMovie.title} marked as Not Interested") }
                                            WatchState.FAVOURITE -> { Timber.d("Movie ${clickedMovie.title} marked as Favourite") }
                                            WatchState.NONE -> { /* no-op */ }
                                        }
                                    },
                                    onCardClicked = { clickedMovie ->
                                        Timber.d("FullScreenMovieCardManager: Card clicked: ${clickedMovie.title}")
                                        onClick(clickedMovie)
                                    }
                                )
                        }
                        
                        // Schedule long press detection (reduced delay)
                        longPressHandler.postDelayed(longPressRunnable!!, 600)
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
        
        private fun updateStampVisibility(watchState: WatchState) {
            Timber.d("HorizontalMovieAdapter: Updating stamp visibility for watch state: $watchState")
            
            when (watchState) {
                WatchState.WATCHED -> {
                    Timber.d("HorizontalMovieAdapter: Setting WATCHED stamp")
                    stampOverlay.setImageResource(com.example.watchbook.R.drawable.ic_stamp_watched)
                    stampOverlay.visibility = View.VISIBLE
                }
                WatchState.WILL_WATCH -> {
                    Timber.d("HorizontalMovieAdapter: Setting WILL_WATCH stamp")
                    stampOverlay.setImageResource(com.example.watchbook.R.drawable.ic_stamp_willwatch)
                    stampOverlay.visibility = View.VISIBLE
                }
                WatchState.NOT_INTERESTED -> {
                    Timber.d("HorizontalMovieAdapter: Setting NOT_INTERESTED stamp")
                    stampOverlay.setImageResource(com.example.watchbook.R.drawable.ic_stamp_notinterested)
                    stampOverlay.visibility = View.VISIBLE
                }
                WatchState.FAVOURITE -> {
                    Timber.d("HorizontalMovieAdapter: Setting FAVOURITE stamp")
                    stampOverlay.setImageResource(com.example.watchbook.R.drawable.ic_stamp_favourite)
                    stampOverlay.visibility = View.VISIBLE
                }
                WatchState.NONE -> {
                    Timber.d("HorizontalMovieAdapter: Setting NONE stamp (hiding)")
                    stampOverlay.visibility = View.GONE
                }
            }
            
            Timber.d("HorizontalMovieAdapter: Stamp overlay visibility set to: ${stampOverlay.visibility}")
        }
    }
}