package com.example.watchbook.ui.home

import android.content.Context
import android.os.VibrationEffect
import android.os.Vibrator
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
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
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_featured_movie, parent, false)
        return FeaturedViewHolder(view, onMovieClick, onToggleWatched, isWatchedChecker, ::resolveGenres)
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
        itemView: View,
        private val onMovieClick: (Movie) -> Unit,
        private val onToggleWatched: (Movie) -> Unit,
        private val isWatchedChecker: (Int) -> Boolean,
        private val resolveGenres: (List<Int>, (String) -> Unit) -> Unit
    ) : RecyclerView.ViewHolder(itemView) {

        private val poster: ImageView = itemView.findViewById(R.id.featuredPoster)
        private val title: TextView = itemView.findViewById(R.id.featuredTitle)
        private val year: TextView = itemView.findViewById(R.id.featuredYear)
        private val genres: TextView = itemView.findViewById(R.id.featuredGenres)
        private val stamp: ImageView = itemView.findViewById(R.id.featuredStamp)
        
        private var currentMovie: Movie? = null
        @Suppress("DEPRECATION")
        private val vibrator = itemView.context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator

        fun bind(movie: Movie) {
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
            itemView.setOnClickListener { onMovieClick(movie) }
            
            // Use long press for stamp toggle (consistent with other adapters)
            itemView.setOnLongClickListener {
                // Haptic feedback
                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
                    vibrator.vibrate(VibrationEffect.createOneShot(100, VibrationEffect.DEFAULT_AMPLITUDE))
                } else {
                    @Suppress("DEPRECATION")
                    vibrator.vibrate(100)
                }
                
                // Add visual feedback for stamp toggle
                stamp.alpha = 0.5f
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