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
import com.example.watchbook.databinding.ItemFeaturedMovieBinding
import androidx.recyclerview.widget.RecyclerView
import coil.load
import com.example.watchbook.R
import com.example.watchbook.domain.model.Movie
import com.example.watchbook.domain.repository.MovieRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import timber.log.Timber

class FeaturedMovieAdapter(
    private val onMovieClick: (Movie) -> Unit,
    private val onToggleWatched: (Movie) -> Unit,
    private val isWatchedChecker: (Int) -> Boolean,
    private val repository: MovieRepository,
    private val coroutineScope: CoroutineScope
) : RecyclerView.Adapter<FeaturedMovieAdapter.FeaturedViewHolder>() {

    private var movies = listOf<Movie>()
    private var recyclerView: RecyclerView? = null

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): FeaturedViewHolder {
        val binding = ItemFeaturedMovieBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return FeaturedViewHolder(binding, onMovieClick, onToggleWatched, isWatchedChecker, ::resolveGenres)
    }

    override fun onBindViewHolder(holder: FeaturedViewHolder, position: Int) {
        holder.bind(movies[position])
    }

    override fun getItemCount(): Int = movies.size

    override fun onAttachedToRecyclerView(recyclerView: RecyclerView) {
        super.onAttachedToRecyclerView(recyclerView)
        this.recyclerView = recyclerView
    }

    override fun onDetachedFromRecyclerView(recyclerView: RecyclerView) {
        super.onDetachedFromRecyclerView(recyclerView)
        this.recyclerView = null
    }

    fun submitMovies(newMovies: List<Movie>) {
        movies = newMovies
        notifyDataSetChanged()
    }

    /**
     * Update only the stamp visibility for a specific movie without causing layout corruption
     */
    fun updateMovieWatchedStatus(movieId: Int) {
        recyclerView?.let { rv ->
            // Find the currently visible ViewHolder for this movie
            for (i in 0 until rv.childCount) {
                val child = rv.getChildAt(i)
                val viewHolder = rv.getChildViewHolder(child) as? FeaturedViewHolder
                if (viewHolder != null) {
                    val position = viewHolder.bindingAdapterPosition
                    if (position != RecyclerView.NO_POSITION && 
                        position < movies.size && 
                        movies[position].id == movieId) {
                        // Update only the stamp visibility without rebinding the entire view
                        viewHolder.updateStampVisibility()
                        return
                    }
                }
            }
        }
    }

    /**
     * Optimistically update stamp visibility with the expected new state
     */
    fun updateMovieWatchedStatusOptimistic(movieId: Int, newWatchedState: Boolean) {
        recyclerView?.let { rv ->
            // Find the currently visible ViewHolder for this movie
            for (i in 0 until rv.childCount) {
                val child = rv.getChildAt(i)
                val viewHolder = rv.getChildViewHolder(child) as? FeaturedViewHolder
                if (viewHolder != null) {
                    val position = viewHolder.bindingAdapterPosition
                    if (position != RecyclerView.NO_POSITION && 
                        position < movies.size && 
                        movies[position].id == movieId) {
                        // Optimistically update the stamp visibility
                        viewHolder.updateStampVisibilityOptimistic(newWatchedState)
                        return
                    }
                }
            }
        }
    }

    private fun resolveGenres(genreIds: List<Int>, callback: (String) -> Unit) {
        Timber.d("🎬 FeaturedMovieAdapter: Resolving genres for IDs: $genreIds")
        
        if (genreIds.isEmpty()) {
            Timber.d("🎬 FeaturedMovieAdapter: No genre IDs provided")
            callback("")
            return
        }
        
        coroutineScope.launch {
            try {
                Timber.d("🎬 FeaturedMovieAdapter: Fetching genres from repository...")
                val movieGenres = repository.getGenresByIds(genreIds)
                Timber.d("🎬 FeaturedMovieAdapter: Got ${movieGenres.size} genres: ${movieGenres.map { "${it.id}:${it.name}" }}")
                
                val genreText = movieGenres.take(3).joinToString(" • ") { it.name }
                Timber.d("🎬 FeaturedMovieAdapter: Final genre text: '$genreText'")
                
                withContext(Dispatchers.Main) {
                    callback(genreText)
                }
            } catch (e: Exception) {
                Timber.e(e, "🎬 FeaturedMovieAdapter: Failed to resolve genres")
                withContext(Dispatchers.Main) {
                    callback("")
                }
            }
        }
    }

    class FeaturedViewHolder(
        private val binding: ItemFeaturedMovieBinding,
        private val onMovieClick: (Movie) -> Unit,
        private val onToggleWatched: (Movie) -> Unit,
        private val isWatchedChecker: (Int) -> Boolean,
        private val resolveGenres: (List<Int>, (String) -> Unit) -> Unit
    ) : RecyclerView.ViewHolder(binding.root) {

        private val poster: ImageView = binding.featuredPoster
        private val title: TextView = binding.featuredTitle
        private val year: TextView = binding.featuredYear
        private val genres: TextView = binding.featuredGenres
        private val stamp: ImageView = binding.featuredStamp
        
        private var currentMovie: Movie? = null
        @Suppress("DEPRECATION")
        private val vibrator: Vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val vibratorManager = binding.root.context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager
            vibratorManager.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            binding.root.context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
        }

        fun bind(movie: Movie) {
            // Enable enhanced long press
            binding.root.isLongClickable = true
            Timber.d("🎬 FeaturedViewHolder: Binding movie: ${movie.title}, genreIds: ${movie.genreIds}")
            
            currentMovie = movie
            title.text = movie.title
            year.text = movie.releaseDate?.take(4) ?: "Unknown"
            
            // Resolve genres through callback
            resolveGenres(movie.genreIds) { genreText ->
                Timber.d("🎬 FeaturedViewHolder: Received genre text: '$genreText' for movie: ${movie.title}")
                if (genreText.isNotEmpty()) {
                    genres.text = genreText
                    genres.visibility = View.VISIBLE
                } else {
                    genres.visibility = View.GONE
                }
            }

            // Load backdrop image for featured carousel (wide format)
            val imageUrl = "https://image.tmdb.org/t/p/w1280${movie.backdropPath ?: movie.posterPath}"
            poster.load(imageUrl) {
                placeholder(R.drawable.placeholder_movie)
                error(R.drawable.placeholder_movie)
                crossfade(true)
            }

            // Show/hide watched stamp
            val isWatched = isWatchedChecker(movie.id)
            stamp.visibility = if (isWatched) View.VISIBLE else View.GONE

            // Set click listeners
            binding.root.setOnClickListener { onMovieClick(movie) }
            
            // Enhanced long press for stamp toggle with animation
            binding.root.setOnLongClickListener {
                // Much stronger haptic feedback (2x longer)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    vibrator.vibrate(VibrationEffect.createOneShot(400, VibrationEffect.DEFAULT_AMPLITUDE))
                } else {
                    @Suppress("DEPRECATION")
                    vibrator.vibrate(400)
                }
                
                // Dramatic stamp animation for featured movies
                stamp.animate()
                    .scaleX(1.4f)
                    .scaleY(1.4f)
                    .alpha(0.2f)
                    .rotation(15f)
                    .setDuration(200)
                    .withEndAction {
                        stamp.animate()
                            .scaleX(1f)
                            .scaleY(1f)
                            .alpha(0.75f)
                            .rotation(0f)
                            .setDuration(200)
                            .start()
                    }
                    .start()
                
                onToggleWatched(movie)
                true // Consume the event
            }
        }

        /**
         * Update only the stamp visibility without rebinding the entire view
         */
        fun updateStampVisibility() {
            currentMovie?.let { movie ->
                val isWatched = isWatchedChecker(movie.id)
                stamp.visibility = if (isWatched) View.VISIBLE else View.GONE
                stamp.alpha = 1.0f // Reset alpha after update
                Timber.d("🎬 FeaturedViewHolder: Updated stamp visibility for ${movie.title}: $isWatched")
            }
        }

        /**
         * Optimistically update the stamp visibility with the new state
         */
        fun updateStampVisibilityOptimistic(newWatchedState: Boolean) {
            val previousVisibility = stamp.visibility
            stamp.visibility = if (newWatchedState) View.VISIBLE else View.GONE
            stamp.alpha = 1.0f // Reset alpha after update
            currentMovie?.let { movie ->
                Timber.d("🎬 FeaturedViewHolder: Optimistically updated stamp for ${movie.title}: $newWatchedState (was ${previousVisibility == View.VISIBLE})")
            }
        }
    }
}