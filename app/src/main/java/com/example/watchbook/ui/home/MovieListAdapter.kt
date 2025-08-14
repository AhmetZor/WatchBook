package com.example.watchbook.ui.home


import android.annotation.SuppressLint
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.paging.PagingDataAdapter
import androidx.recyclerview.widget.RecyclerView
import com.example.watchbook.domain.model.WatchState
import com.example.watchbook.databinding.ItemMovieUnifiedBinding
import com.example.watchbook.domain.model.Movie
import com.example.watchbook.ui.components.FullScreenMovieCardManager
import com.example.watchbook.ui.common.MovieCardBinder
import com.example.watchbook.utils.MovieDiffUtil

class MovieListAdapter(
    private val onClick: (Movie) -> Unit,
    private val fullScreenManager: FullScreenMovieCardManager? = null,
    private val onWatchStateChanged: ((Movie, WatchState) -> Unit)? = null
) : PagingDataAdapter<Movie, MovieListAdapter.MovieViewHolder>(MovieDiffUtil) {
    
    private var recyclerView: RecyclerView? = null
    // Optimistic overrides for immediate badge update after swipe
    private val pendingWatchStates: MutableMap<Int, WatchState> = mutableMapOf()
    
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
        val hasWatchStatePayload = payloads.contains(MovieDiffUtil.PAYLOAD_WATCH_STATE)
        if (hasWatchStatePayload) {
            val movie = getItem(position) ?: return
            holder.bindWatchStateOnlyDomain(movie.watchState)
        } else {
            super.onBindViewHolder(holder, position, payloads)
        }
    }

    // Removed unused optimistic update method; watched state is reflected via payloads and dataset updates

    inner class MovieViewHolder(private val binding: ItemMovieUnifiedBinding) : RecyclerView.ViewHolder(binding.root) {
        @SuppressLint("ClickableViewAccessibility")
        fun bind(movie: Movie) {
            MovieCardBinder.bindUnifiedCard(
                binding = binding,
                movie = movie,
                onClick = onClick,
                onWatchStateChanged = onWatchStateChanged,
                fullScreenManager = fullScreenManager,
                pendingWatchStates = pendingWatchStates
            )
        }
        
        fun bindWatchStateOnlyDomain(watchState: WatchState) {
            MovieCardBinder.updateWatchedIndicator(binding, watchState)
        }

    }
}