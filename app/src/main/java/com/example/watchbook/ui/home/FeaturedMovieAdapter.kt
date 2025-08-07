package com.example.watchbook.ui.home


import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import com.example.watchbook.databinding.ItemFeaturedMovieBinding
import androidx.recyclerview.widget.RecyclerView
import com.example.watchbook.domain.model.Movie
import com.example.watchbook.domain.repository.MovieRepository
import com.example.watchbook.utils.ImageLoader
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
                        viewHolder.updateStampVisibility()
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

    inner class FeaturedViewHolder(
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

        fun updateStampVisibility() {
            currentMovie?.let { movie ->
                val isWatched = isWatchedChecker(movie.id)
                stamp.visibility = if (isWatched) View.VISIBLE else View.GONE
                stamp.alpha = 1.0f // Reset alpha after update
                Timber.d("🎬 FeaturedViewHolder: Updated stamp visibility for ${movie.title}: $isWatched")
            }
        }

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

            // Load backdrop image for featured carousel using utility
            ImageLoader.loadBackdropImage(poster, movie.backdropPath, movie.posterPath)

            // Update stamp visibility
            updateStampVisibility()

            // Set click listeners
            binding.root.setOnClickListener { onMovieClick(movie) }
        }
    }
}