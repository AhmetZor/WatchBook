package com.example.watchbook.ui.search

import android.annotation.SuppressLint
import android.os.Handler
import android.os.Looper
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.paging.PagingDataAdapter
import androidx.recyclerview.widget.RecyclerView
import com.example.watchbook.domain.model.WatchState
import com.example.watchbook.databinding.ItemMovieUnifiedBinding
import com.example.watchbook.domain.model.Movie
import com.example.watchbook.ui.components.FullScreenMovieCardManager
import com.example.watchbook.utils.HapticUtils
import com.example.watchbook.utils.ImageLoader
import com.example.watchbook.utils.MovieDiffUtil
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.sqrt
import timber.log.Timber

class SearchMoviesAdapter(
    private val onMovieClick: (Movie) -> Unit,
    private val onWatchStateChanged: ((Movie, WatchState) -> Unit)? = null,
    private val fullScreenManager: FullScreenMovieCardManager? = null
) : PagingDataAdapter<Movie, SearchMoviesAdapter.MovieViewHolder>(MovieDiffUtil) {

    // Optimistic UI overrides so stamp updates immediately after swipe
    private val pendingWatchStates: MutableMap<Int, WatchState> = mutableMapOf()

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): MovieViewHolder {
        val binding = ItemMovieUnifiedBinding.inflate(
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

    inner class MovieViewHolder(private val binding: ItemMovieUnifiedBinding) : RecyclerView.ViewHolder(binding.root) {
        private val poster: ImageView = binding.moviePoster
        private val title: TextView = binding.movieTitle
        private val overview: TextView = binding.movieOverview
        private val releaseDate: TextView = binding.movieReleaseDate
        private val watchedIndicator: ImageView = binding.watchedIndicator
        // Long press detection
        private val longPressHandler = Handler(Looper.getMainLooper())
        private var longPressRunnable: Runnable? = null
        private var isLongPressActive = false
        private var initialTouchX = 0f
        private var initialTouchY = 0f

        @SuppressLint("ClickableViewAccessibility")
        fun bind(movie: Movie) {
            title.text = movie.title
            overview.text = movie.overview ?: "No overview available"
            // Year + genres next to it
            val yearText = movie.releaseDate?.take(4) ?: "Unknown"
            val genreResolver = try {
                val root = itemView.rootView.findViewById<android.view.ViewGroup>(android.R.id.content)
                @Suppress("UNCHECKED_CAST")
                root?.getTag(com.example.watchbook.R.id.tag_genre_resolver) as? (List<Int>) -> String
            } catch (_: Exception) { null }
            val genresText = try { genreResolver?.invoke(movie.genreIds).orEmpty() } catch (_: Exception) { "" }
            releaseDate.text = if (genresText.isNotBlank()) "$yearText • $genresText" else yearText

            // Load poster image using utility
            ImageLoader.loadMoviePoster(poster, movie.posterPath)

            // Update watched indicator based on up-to-date watch state (use optimistic override if present)
            val derivedState = pendingWatchStates[movie.id] ?: movie.watchState
            updateWatchedIndicator(derivedState)
            // If optimistic state converged with item state, drop the override
            if (pendingWatchStates[movie.id] == movie.watchState) {
                pendingWatchStates.remove(movie.id)
            }

            // Click handlers
            binding.root.setOnClickListener { onMovieClick(movie) }
            
            // Handle watched indicator click
            watchedIndicator.setOnClickListener {
                // Propagate to ViewModel
                onWatchStateChanged?.invoke(movie, WatchState.WATCHED)
                // Optimistically update UI immediately
                pendingWatchStates[movie.id] = WatchState.WATCHED
                updateWatchedIndicator(WatchState.WATCHED)
            }

            // Long press touch handling for full-screen card
            binding.root.setOnTouchListener { view, event ->
                when (event.action) {
                    android.view.MotionEvent.ACTION_DOWN -> {
                        initialTouchX = event.rawX
                        initialTouchY = event.rawY
                        isLongPressActive = false

                        longPressRunnable = Runnable {
                            isLongPressActive = true
                            Timber.d("Search long press detected on ${movie.title} - starting seamless interaction")
                            HapticUtils.performStrongVibration(itemView.context)
                            itemView.parent?.requestDisallowInterceptTouchEvent(true)
                            fullScreenManager?.startSeamlessInteraction(
                                movie = movie,
                                initialTouchX = initialTouchX,
                                initialTouchY = initialTouchY,
                                sourceView = itemView,
                                onWatchStateChanged = { clickedMovie, watchState ->
                                    // Propagate to ViewModel
                                    onWatchStateChanged?.invoke(clickedMovie, watchState)
                                    // Optimistically update UI immediately
                                    pendingWatchStates[clickedMovie.id] = watchState
                                    updateWatchedIndicator(watchState)
                                },
                                onCardClicked = { clickedMovie ->
                                    onMovieClick(clickedMovie)
                                }
                            )
                        }
                        longPressHandler.postDelayed(longPressRunnable!!, 600)
                        false
                    }
                    android.view.MotionEvent.ACTION_MOVE -> {
                        if (isLongPressActive) {
                            itemView.parent?.requestDisallowInterceptTouchEvent(true)
                            fullScreenManager?.handleTouchMove(event.rawX, event.rawY)
                            true
                        } else {
                            val deltaX = abs(event.rawX - initialTouchX)
                            val deltaY = abs(event.rawY - initialTouchY)
                            val distance = sqrt(deltaX.pow(2) + deltaY.pow(2))
                            if (distance > 50f) {
                                longPressRunnable?.let { longPressHandler.removeCallbacks(it) }
                                longPressRunnable = null
                            }
                            false
                        }
                    }
                    android.view.MotionEvent.ACTION_UP -> {
                        if (isLongPressActive) {
                            itemView.parent?.requestDisallowInterceptTouchEvent(false)
                            fullScreenManager?.handleTouchUp(event.rawX, event.rawY)
                            isLongPressActive = false
                            true
                        } else {
                            longPressRunnable?.let { longPressHandler.removeCallbacks(it) }
                            longPressRunnable = null
                            false
                        }
                    }
                    android.view.MotionEvent.ACTION_CANCEL -> {
                        if (isLongPressActive) {
                            itemView.parent?.requestDisallowInterceptTouchEvent(false)
                            fullScreenManager?.handleTouchCancel()
                            isLongPressActive = false
                            true
                        } else {
                            longPressRunnable?.let { longPressHandler.removeCallbacks(it) }
                            longPressRunnable = null
                            false
                        }
                    }
                    else -> false
                }
            }
        }

        private fun updateWatchedIndicator(watchState: WatchState) {
            // Update watched indicator based on watch state
            when (watchState) {
                WatchState.WATCHED -> {
                    watchedIndicator.setImageResource(com.example.watchbook.R.drawable.ic_stamp_watched)
                    watchedIndicator.visibility = View.VISIBLE
                }
                WatchState.WILL_WATCH -> {
                    watchedIndicator.setImageResource(com.example.watchbook.R.drawable.ic_stamp_willwatch)
                    watchedIndicator.visibility = View.VISIBLE
                }
                WatchState.NOT_INTERESTED -> {
                    watchedIndicator.setImageResource(com.example.watchbook.R.drawable.ic_stamp_notinterested)
                    watchedIndicator.visibility = View.VISIBLE
                }
                WatchState.FAVOURITE -> {
                    watchedIndicator.setImageResource(com.example.watchbook.R.drawable.ic_stamp_favourite)
                    watchedIndicator.visibility = View.VISIBLE
                }
                WatchState.NONE -> {
                    watchedIndicator.visibility = View.GONE
                }
            }
        }
    }
}