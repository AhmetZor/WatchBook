package com.example.watchbook.ui.home

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import com.example.watchbook.databinding.ItemMovieStampGridBinding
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
        val binding = ItemMovieStampGridBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return VH(binding)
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

    inner class VH(private val binding: ItemMovieStampGridBinding) : RecyclerView.ViewHolder(binding.root) {
        private val poster = binding.poster
        private val stampOverlay = binding.stampOverlay
        private val movieTitle = binding.movieTitle
        private val vibrator: Vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val vibratorManager = binding.root.context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager
            vibratorManager.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            binding.root.context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
        }

        fun bind(item: Movie) {
            // Set longer long press timeout for better UX
            itemView.isLongClickable = true
            val imageUrl = "https://image.tmdb.org/t/p/w500${item.posterPath}"
            val movieIsWatched = isWatched(item.id)
            Timber.d("Loading image: $imageUrl for ${item.title}, isWatched: $movieIsWatched")
            
            // Set movie title
            movieTitle.text = item.title
            
            // Show/hide stamp overlay based on watched status
            stampOverlay.isVisible = movieIsWatched
            stampOverlay.alpha = 1.0f // Reset to full opacity for proper binding
            
            // Coil load with error handling
            poster.load(imageUrl) {
                placeholder(R.drawable.ic_launcher_foreground) // Temporary placeholder
                error(R.drawable.ic_launcher_foreground) // Error placeholder
                listener(
                    onSuccess = { _, _ -> 
                        Timber.d("Image loaded successfully for ${item.title}")
                    },
                    onError = { _, error -> 
                        Timber.e("Failed to load image for ${item.title}: ${error.throwable.message}")
                    }
                )
            }
            
            // Regular click for detail navigation
            itemView.setOnClickListener { onClick(item) }
            
            // Enhanced long press for stamp toggle with animation and haptic feedback
            itemView.setOnLongClickListener {
                Timber.d("Long press detected for ${item.title}")
                
                // Much stronger haptic feedback (2x longer)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    vibrator.vibrate(VibrationEffect.createOneShot(400, VibrationEffect.DEFAULT_AMPLITUDE))
                } else {
                    @Suppress("DEPRECATION")
                    vibrator.vibrate(400)
                }
                
                // Dramatic stamp animation with corrected logic
                val currentWatchedState = isWatched(item.id) // Get fresh state
                val newWatchedState = !currentWatchedState
                
                Timber.d("MovieStampAdapter: Long press on ${item.title} - current: $currentWatchedState, new: $newWatchedState")
                
                // Always make stamp visible during animation
                stampOverlay.visibility = View.VISIBLE
                
                stampOverlay.animate()
                    .scaleX(1.4f)
                    .scaleY(1.4f)
                    .alpha(0.9f)
                    .rotation(10f)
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
