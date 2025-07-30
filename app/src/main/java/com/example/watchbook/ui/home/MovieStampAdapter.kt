package com.example.watchbook.ui.home

import android.content.Context
import android.os.VibrationEffect
import android.os.Vibrator
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.core.view.isVisible
import androidx.paging.PagingDataAdapter
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.RecyclerView
import coil.load
import com.example.watchbook.R
import com.example.watchbook.domain.model.Movie
import timber.log.Timber

class MovieStampAdapter(
    private val onClick: (Movie) -> Unit,
    private val onToggleWatched: (Movie) -> Unit,  // Callback for stamp toggle
    private val isWatched: (Int) -> Boolean  // Function to check if movie is watched
) : PagingDataAdapter<Movie, MovieStampAdapter.VH>(DIFF) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_movie_stamp_grid, parent, false)
        return VH(view)
    }

    override fun onBindViewHolder(holder: VH, position: Int) {
        val movie = getItem(position)
        if (movie != null) {
            Timber.d("Binding movie at position $position: ${movie.title} (ID: ${movie.id}) - Watched: ${movie.isWatched}")
            holder.bind(movie)
        } else {
            Timber.w("Movie at position $position is null")
        }
    }

    inner class VH(view: View) : RecyclerView.ViewHolder(view) {
        private val poster = view.findViewById<ImageView>(R.id.poster)
        private val stampOverlay = view.findViewById<ImageView>(R.id.stampOverlay)
        private val movieTitle = view.findViewById<TextView>(R.id.movieTitle)
        private val vibrator = view.context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator

        fun bind(item: Movie) {
            val imageUrl = "https://image.tmdb.org/t/p/w500${item.posterPath}"
            val movieIsWatched = isWatched(item.id)
            Timber.d("Loading image: $imageUrl for ${item.title}, isWatched: $movieIsWatched")
            
            // Set movie title
            movieTitle.text = item.title
            
            // Show/hide stamp overlay based on watched status
            stampOverlay.isVisible = movieIsWatched
            
            // Coil load with error handling
            poster.load(imageUrl) {
                placeholder(R.drawable.ic_launcher_foreground) // Temporary placeholder
                error(R.drawable.ic_launcher_foreground) // Error placeholder
                listener(
                    onSuccess = { _, _ -> 
                        Timber.d("Image loaded successfully for ${item.title}")
                    },
                    onError = { _, error -> 
                        Timber.e("Failed to load image for ${item.title}: ${error.throwable?.message}")
                    }
                )
            }
            
            // Regular click for detail navigation
            itemView.setOnClickListener { onClick(item) }
            
            // Long press for stamp toggle with haptic feedback
            itemView.setOnLongClickListener {
                val currentWatchedState = isWatched(item.id)
                Timber.d("Long press detected for ${item.title}, current isWatched: $currentWatchedState")
                
                // Immediate visual feedback - toggle stamp overlay instantly
                val newWatchedState = !currentWatchedState
                stampOverlay.isVisible = newWatchedState
                
                // Haptic feedback
                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
                    vibrator.vibrate(VibrationEffect.createOneShot(100, VibrationEffect.DEFAULT_AMPLITUDE))
                } else {
                    @Suppress("DEPRECATION")
                    vibrator.vibrate(100)
                }
                
                // Update database in background
                onToggleWatched(item)
                true // Consume the event
            }
        }
    }

    companion object {
        private val DIFF = object : DiffUtil.ItemCallback<Movie>() {
            override fun areItemsTheSame(a: Movie, b: Movie) = a.id == b.id
            override fun areContentsTheSame(a: Movie, b: Movie) = a == b // This will catch watched status changes
        }
    }
}
