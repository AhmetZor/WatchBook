package com.example.watchbook.ui.common

import android.annotation.SuppressLint
import android.os.Handler
import android.os.Looper
import android.view.View
import com.example.watchbook.R
import com.example.watchbook.databinding.ItemMovieUnifiedBinding
import com.example.watchbook.domain.model.Movie
import com.example.watchbook.domain.model.WatchState
import com.example.watchbook.ui.components.FullScreenMovieCardManager
import com.example.watchbook.utils.HapticUtils
import com.example.watchbook.utils.ImageLoader
import timber.log.Timber
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.sqrt

object MovieCardBinder {

    /**
     * Binds a movie to the unified movie card binding, wiring click and long-press full screen interactions.
     * The [pendingWatchStates] map enables optimistic UI updates.
     */
    @SuppressLint("ClickableViewAccessibility")
    fun bindUnifiedCard(
        binding: ItemMovieUnifiedBinding,
        movie: Movie,
        onClick: (Movie) -> Unit,
        onWatchStateChanged: ((Movie, WatchState) -> Unit)? = null,
        fullScreenManager: FullScreenMovieCardManager? = null,
        pendingWatchStates: MutableMap<Int, WatchState>? = null
    ) {
        // Title and overview
        binding.movieTitle.text = movie.title
        binding.movieOverview.text = movie.overview ?: binding.root.context.getString(R.string.text_no_overview)

        // Year + genres
        val yearText = movie.releaseDate?.take(4) ?: binding.root.context.getString(R.string.text_unknown)
        val genreResolver = try {
            val root = binding.root.rootView.findViewById<android.view.ViewGroup>(android.R.id.content)
            @Suppress("UNCHECKED_CAST")
            root?.getTag(R.id.tag_genre_resolver) as? (List<Int>) -> String
        } catch (_: Exception) { null }
        val genresText = try { genreResolver?.invoke(movie.genreIds).orEmpty() } catch (_: Exception) { "" }
        binding.movieReleaseDate.text = if (genresText.isNotBlank()) "$yearText • $genresText" else yearText

        // Poster
        ImageLoader.loadMoviePoster(binding.moviePoster, movie.posterPath)

        // Watched state badge (with optimistic override if present)
        val derivedState = pendingWatchStates?.get(movie.id) ?: movie.watchState
        updateWatchedIndicator(binding, derivedState)
        if (pendingWatchStates?.get(movie.id) == movie.watchState) {
            pendingWatchStates.remove(movie.id)
        }

        // Click
        binding.root.setOnClickListener { onClick(movie) }

        // Long press -> full screen card
        val longPressHandler = Handler(Looper.getMainLooper())
        var longPressRunnable: Runnable? = null
        var isLongPressActive = false
        var initialTouchX = 0f
        var initialTouchY = 0f

        binding.root.setOnTouchListener { _, event ->
            when (event.action) {
                android.view.MotionEvent.ACTION_DOWN -> {
                    initialTouchX = event.rawX
                    initialTouchY = event.rawY
                    isLongPressActive = false

                    longPressRunnable = Runnable {
                        isLongPressActive = true
                        Timber.d("Long press detected on ${movie.title} - starting seamless interaction")
                        HapticUtils.performStrongVibration(binding.root.context)
                        binding.root.parent?.requestDisallowInterceptTouchEvent(true)
                        fullScreenManager?.startSeamlessInteraction(
                            movie = movie,
                            initialTouchX = initialTouchX,
                            initialTouchY = initialTouchY,
                            sourceView = binding.root,
                            onWatchStateChanged = { clickedMovie, watchState ->
                                onWatchStateChanged?.invoke(clickedMovie, watchState)
                                pendingWatchStates?.set(clickedMovie.id, watchState)
                                updateWatchedIndicator(binding, watchState)
                            },
                            onCardClicked = { onClick(it) }
                        )
                    }
                    longPressHandler.postDelayed(longPressRunnable!!, 600)
                    false
                }
                android.view.MotionEvent.ACTION_MOVE -> {
                    if (isLongPressActive) {
                        binding.root.parent?.requestDisallowInterceptTouchEvent(true)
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
                        binding.root.parent?.requestDisallowInterceptTouchEvent(false)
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
                        binding.root.parent?.requestDisallowInterceptTouchEvent(false)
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

    fun updateWatchedIndicator(binding: ItemMovieUnifiedBinding, watchState: WatchState) {
        when (watchState) {
            WatchState.WATCHED -> {
                binding.watchedIndicator.setImageResource(R.drawable.ic_stamp_watched)
                binding.watchedIndicator.visibility = View.VISIBLE
            }
            WatchState.WILL_WATCH -> {
                binding.watchedIndicator.setImageResource(R.drawable.ic_stamp_willwatch)
                binding.watchedIndicator.visibility = View.VISIBLE
            }
            WatchState.NOT_INTERESTED -> {
                binding.watchedIndicator.setImageResource(R.drawable.ic_stamp_notinterested)
                binding.watchedIndicator.visibility = View.VISIBLE
            }
            WatchState.FAVOURITE -> {
                binding.watchedIndicator.setImageResource(R.drawable.ic_stamp_favourite)
                binding.watchedIndicator.visibility = View.VISIBLE
            }
            WatchState.NONE -> {
                binding.watchedIndicator.visibility = View.GONE
            }
        }
    }
}


