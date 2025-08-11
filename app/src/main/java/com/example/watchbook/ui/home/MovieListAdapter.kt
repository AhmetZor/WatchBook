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
import com.example.watchbook.utils.ImageLoader

class MovieListAdapter(
    private val onClick: (Movie) -> Unit,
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
        getItem(position)?.let { holder.bind(it) }
    }

    override fun onBindViewHolder(holder: MovieViewHolder, position: Int, payloads: MutableList<Any>) {
        val hasWatchedPayload = payloads.contains(com.example.watchbook.utils.MovieDiffUtil.PAYLOAD_WATCHED)
        val hasWatchStatePayload = payloads.contains(com.example.watchbook.utils.MovieDiffUtil.PAYLOAD_WATCH_STATE)
        if (hasWatchedPayload || hasWatchStatePayload) {
            val movie = getItem(position) ?: return
            holder.bindWatchStateOnly(movie.watchState)
        } else {
            super.onBindViewHolder(holder, position, payloads)
        }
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

            // Set movie data
            movieTitle.text = movie.title
            movieOverview.text = movie.overview ?: "No overview available"
            movieReleaseDate.text = if (movie.releaseDate?.length ?: 0 >= 4) {
                movie.releaseDate!!.substring(0, 4)
            } else {
                "Unknown"
            }
            // Load poster image using utility
            ImageLoader.loadMoviePoster(poster, movie.posterPath, ImageLoader.SIZE_W500)

            // Click listeners
            itemView.setOnClickListener { onClick(movie) }

            // Update watched badge based on watch state
            updateWatchedBadge(movie.watchState)
        }
        
        fun bindWatchStateOnly(watchState: com.example.watchbook.data.local.entity.WatchState) {
            updateWatchedBadge(watchState)
        }

        private fun updateWatchedBadge(watchState: com.example.watchbook.data.local.entity.WatchState) {
            when (watchState) {
                com.example.watchbook.data.local.entity.WatchState.WATCHED -> {
                    watchedBadge.setImageResource(com.example.watchbook.R.drawable.ic_stamp_watched)
                    watchedBadge.visibility = View.VISIBLE
                }
                com.example.watchbook.data.local.entity.WatchState.WILL_WATCH -> {
                    watchedBadge.setImageResource(com.example.watchbook.R.drawable.ic_stamp_willwatch)
                    watchedBadge.visibility = View.VISIBLE
                }
                com.example.watchbook.data.local.entity.WatchState.NOT_INTERESTED -> {
                    watchedBadge.setImageResource(com.example.watchbook.R.drawable.ic_stamp_notinterested)
                    watchedBadge.visibility = View.VISIBLE
                }
                com.example.watchbook.data.local.entity.WatchState.NONE -> {
                    watchedBadge.visibility = View.GONE
                }
            }
        }
    }
}