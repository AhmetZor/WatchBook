package com.example.watchbook.ui.stampbook

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.example.watchbook.databinding.ItemMovieStampGridBinding
import com.example.watchbook.domain.model.Movie
import com.example.watchbook.domain.model.WatchState
import com.example.watchbook.utils.ImageLoader
import timber.log.Timber

class StampGridAdapter(
    private val onMovieClick: (Movie) -> Unit,
    private val onWatchStateChanged: ((Movie, WatchState) -> Unit)? = null,
    private val onItemLongPress: ((Movie) -> Unit)? = null,
    private val onItemToggleSelection: ((Movie) -> Unit)? = null,
    private val isItemSelected: ((Int) -> Boolean)? = null
) : ListAdapter<Movie, StampGridAdapter.StampGridViewHolder>(StampDiffCallback()) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): StampGridViewHolder {
        val binding = ItemMovieStampGridBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return StampGridViewHolder(binding)
    }

    override fun onBindViewHolder(holder: StampGridViewHolder, position: Int) {
        holder.bind(getItem(position))
    }
    
    /**
     * Force refresh a specific movie in the adapter
     * This is useful when a movie's watch state changes and we need to update its display immediately
     */
    fun refreshMovie(movieId: Int) {
        val currentList = currentList.toMutableList()
        val index = currentList.indexOfFirst { it.id == movieId }
        if (index != -1) {
            Timber.d("StampGridAdapter: Refreshing movie at position $index")
            notifyItemChanged(index)
        } else {
            Timber.d("StampGridAdapter: Movie with ID $movieId not found in current list")
        }
    }
    
    /**
     * Force refresh all items in the adapter
     * This ensures that all stamps are displayed correctly
     */
    fun refreshAll() {
        Timber.d("StampGridAdapter: Refreshing all items")
        notifyDataSetChanged()
    }
    
    /**
     * Safely clear and refresh the adapter list
     * This ensures proper handling of list updates and stamp visibility
     */
    fun safeRefreshList(newList: List<Movie>?) {
        Timber.d("StampGridAdapter: Safe refreshing list with ${newList?.size ?: 0} movies")
        if (newList == null) {
            submitList(emptyList())
        } else {
            submitList(newList)
        }
    }
    
    /**
     * Update a specific movie's watch state in the adapter
     * This is useful when a movie's watch state changes and we need to update its display immediately
     */
    fun updateMovieWatchState(movieId: Int, newWatchState: WatchState) {
        val currentList = currentList.toMutableList()
        val index = currentList.indexOfFirst { it.id == movieId }
        if (index != -1) {
            val movie = currentList[index]
            val updatedMovie = movie.copy(watchState = newWatchState, isWatched = (newWatchState == WatchState.WATCHED))
            currentList[index] = updatedMovie
            Timber.d("StampGridAdapter: Updated movie ${movie.title} watch state to $newWatchState at position $index")
            submitList(currentList)
        } else {
            Timber.d("StampGridAdapter: Movie with ID $movieId not found in current list")
        }
    }

    inner class StampGridViewHolder(
        private val binding: ItemMovieStampGridBinding
    ) : RecyclerView.ViewHolder(binding.root) {

        fun bind(movie: Movie) {
            Timber.d("StampGridAdapter: Binding movie ${movie.title} (ID: ${movie.id}) with watch state: ${movie.watchState}")
            
            // Load movie poster
            ImageLoader.loadMoviePoster(binding.poster, movie.posterPath)
            
            // Show appropriate stamp based on watch state
            updateStampVisibility(movie.watchState)
            
            // Selection indicator: alpha + corner checkmark
            val isSelected = isItemSelected?.invoke(movie.id) == true
            binding.root.alpha = if (isSelected) 0.7f else 1.0f
            val checkView = binding.root.findViewById<View>(com.example.watchbook.R.id.selectionCheck)
            checkView?.visibility = if (isSelected) View.VISIBLE else View.GONE

            // Set click listeners
            binding.root.setOnClickListener {
                if (isItemSelected != null && onItemToggleSelection != null && onItemLongPress != null) {
                    // If selection mode may be active, toggle selection via callback
                    onItemToggleSelection.invoke(movie)
                } else {
                    onMovieClick(movie)
                }
            }

            binding.root.setOnLongClickListener {
                onItemLongPress?.invoke(movie)
                true
            }
            
            Timber.d("StampGridAdapter: Finished binding ${movie.title}, stamp visibility: ${binding.stampOverlay.visibility}, watch state: ${movie.watchState}")
        }
        
        private fun updateStampVisibility(watchState: WatchState) {
            val stampOverlay = binding.stampOverlay
            
            Timber.d("StampGridAdapter: Updating stamp visibility for watch state: $watchState")
            
            when (watchState) {
                WatchState.WATCHED -> {
                    Timber.d("StampGridAdapter: Setting WATCHED stamp")
                    stampOverlay.setImageResource(com.example.watchbook.R.drawable.ic_stamp_watched)
                    stampOverlay.visibility = View.VISIBLE
                }
                WatchState.WILL_WATCH -> {
                    Timber.d("StampGridAdapter: Setting WILL_WATCH stamp")
                    stampOverlay.setImageResource(com.example.watchbook.R.drawable.ic_stamp_willwatch)
                    stampOverlay.visibility = View.VISIBLE
                }
                WatchState.NOT_INTERESTED -> {
                    Timber.d("StampGridAdapter: Setting NOT_INTERESTED stamp")
                    stampOverlay.setImageResource(com.example.watchbook.R.drawable.ic_stamp_notinterested)
                    stampOverlay.visibility = View.VISIBLE
                }
                WatchState.NONE -> {
                    Timber.d("StampGridAdapter: Setting NONE stamp (hiding)")
                    stampOverlay.visibility = View.GONE
                }
            }
            
            Timber.d("StampGridAdapter: Stamp overlay visibility set to: ${stampOverlay.visibility}, watch state: $watchState")
        }
    }

    private class StampDiffCallback : DiffUtil.ItemCallback<Movie>() {
        override fun areItemsTheSame(oldItem: Movie, newItem: Movie): Boolean {
            val same = oldItem.id == newItem.id
            Timber.d("StampDiffCallback: areItemsTheSame - ${oldItem.title} (${oldItem.id}) vs ${newItem.title} (${newItem.id}): $same")
            return same
        }

        override fun areContentsTheSame(oldItem: Movie, newItem: Movie): Boolean {
            val same = oldItem == newItem
            Timber.d("StampDiffCallback: areContentsTheSame - ${oldItem.title} (${oldItem.watchState}) vs ${newItem.title} (${newItem.watchState}): $same")
            return same
        }
    }
}



