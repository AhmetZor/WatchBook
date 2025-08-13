package com.example.watchbook.ui.home


import android.annotation.SuppressLint
import android.os.Handler
import android.os.Looper
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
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

class MovieListAdapter(
    private val onClick: (Movie) -> Unit,
    private val fullScreenManager: FullScreenMovieCardManager? = null,
    private val onWatchStateChanged: ((Movie, WatchState) -> Unit)? = null
) : PagingDataAdapter<Movie, MovieListAdapter.MovieViewHolder>(MovieDiffUtil) {
    
    private var recyclerView: RecyclerView? = null
    // Optimistic overrides for immediate badge update after swipe
    private val pendingWatchStates: MutableMap<Int, com.example.watchbook.domain.model.WatchState> = mutableMapOf()
    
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
        getItem(position)?.let { holder.bind(it) }
    }

    override fun onBindViewHolder(holder: MovieViewHolder, position: Int, payloads: MutableList<Any>) {
        val hasWatchedPayload = payloads.contains(com.example.watchbook.utils.MovieDiffUtil.PAYLOAD_WATCHED)
        val hasWatchStatePayload = payloads.contains(com.example.watchbook.utils.MovieDiffUtil.PAYLOAD_WATCH_STATE)
        if (hasWatchedPayload || hasWatchStatePayload) {
            val movie = getItem(position) ?: return
            holder.bindWatchStateOnlyDomain(movie.watchState)
        } else {
            super.onBindViewHolder(holder, position, payloads)
        }
    }

    // Removed unused optimistic update method; watched state is reflected via payloads and dataset updates

    inner class MovieViewHolder(private val binding: ItemMovieUnifiedBinding) : RecyclerView.ViewHolder(binding.root) {
        private val poster = binding.moviePoster
        private val movieTitle = binding.movieTitle
        private val movieOverview = binding.movieOverview
        private val movieReleaseDate = binding.movieReleaseDate
        private val watchedBadge = binding.watchedIndicator
        // Long press detection
        private val longPressHandler = Handler(Looper.getMainLooper())
        private var longPressRunnable: Runnable? = null
        private var isLongPressActive = false
        private var initialTouchX = 0f
        private var initialTouchY = 0f

        @SuppressLint("ClickableViewAccessibility")
        fun bind(movie: Movie) {

            // Set movie data
            movieTitle.text = movie.title
            movieOverview.text = movie.overview ?: "No overview available"
            // Show year and genres next to it
            val yearText = if (movie.releaseDate?.length ?: 0 >= 4) movie.releaseDate!!.substring(0, 4) else "Unknown"
            val genreResolver = try {
                val root = itemView.rootView.findViewById<android.view.ViewGroup>(android.R.id.content)
                @Suppress("UNCHECKED_CAST")
                root?.getTag(com.example.watchbook.R.id.tag_genre_resolver) as? (List<Int>) -> String
            } catch (_: Exception) { null }
            val genresText = try { genreResolver?.invoke(movie.genreIds).orEmpty() } catch (_: Exception) { "" }
            movieReleaseDate.text = if (genresText.isNotBlank()) "$yearText • $genresText" else yearText
            // Load poster image using utility
            ImageLoader.loadMoviePoster(poster, movie.posterPath, ImageLoader.SIZE_W500)

            // Click listeners
            itemView.setOnClickListener { onClick(movie) }

            // Update watched badge based on watch state (with optimistic override)
            val derivedState = pendingWatchStates[movie.id] ?: movie.watchState
            updateWatchedBadge(derivedState)
            if (pendingWatchStates[movie.id] == movie.watchState) {
                pendingWatchStates.remove(movie.id)
            }

            // Long press touch handling for full-screen card
            itemView.setOnTouchListener { _, event ->
                when (event.action) {
                    android.view.MotionEvent.ACTION_DOWN -> {
                        initialTouchX = event.rawX
                        initialTouchY = event.rawY
                        isLongPressActive = false

                        longPressRunnable = Runnable {
                            isLongPressActive = true
                            Timber.d("List long press detected on ${movie.title} - starting seamless interaction")
                            HapticUtils.performStrongVibration(itemView.context)
                            itemView.parent?.requestDisallowInterceptTouchEvent(true)
                            fullScreenManager?.startSeamlessInteraction(
                                movie = movie,
                                initialTouchX = initialTouchX,
                                initialTouchY = initialTouchY,
                                sourceView = itemView,
                                onWatchStateChanged = { clickedMovie: Movie, watchState: com.example.watchbook.domain.model.WatchState ->
                                    onWatchStateChanged?.invoke(clickedMovie, watchState)
                                    // Optimistically update UI
                                    pendingWatchStates[clickedMovie.id] = watchState
                                    updateWatchedBadge(watchState)
                                },
                                onCardClicked = { clickedMovie ->
                                    onClick(clickedMovie)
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
        
        fun bindWatchStateOnlyDomain(watchState: com.example.watchbook.domain.model.WatchState) {
            updateWatchedBadge(watchState)
        }

        private fun updateWatchedBadge(watchState: com.example.watchbook.domain.model.WatchState) {
            when (watchState) {
                com.example.watchbook.domain.model.WatchState.WATCHED -> {
                    watchedBadge.setImageResource(com.example.watchbook.R.drawable.ic_stamp_watched)
                    watchedBadge.visibility = View.VISIBLE
                }
                com.example.watchbook.domain.model.WatchState.WILL_WATCH -> {
                    watchedBadge.setImageResource(com.example.watchbook.R.drawable.ic_stamp_willwatch)
                    watchedBadge.visibility = View.VISIBLE
                }
                com.example.watchbook.domain.model.WatchState.NOT_INTERESTED -> {
                    watchedBadge.setImageResource(com.example.watchbook.R.drawable.ic_stamp_notinterested)
                    watchedBadge.visibility = View.VISIBLE
                }
                com.example.watchbook.domain.model.WatchState.FAVOURITE -> {
                    watchedBadge.setImageResource(com.example.watchbook.R.drawable.ic_stamp_favourite)
                    watchedBadge.visibility = View.VISIBLE
                }
                com.example.watchbook.domain.model.WatchState.NONE -> {
                    watchedBadge.visibility = View.GONE
                }
            }
        }
    }
}