package com.example.watchbook.ui.home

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

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): FeaturedViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_featured_movie, parent, false)
        return FeaturedViewHolder(view, onMovieClick, onToggleWatched, isWatchedChecker, ::resolveGenres)
    }

    override fun onBindViewHolder(holder: FeaturedViewHolder, position: Int) {
        holder.bind(movies[position])
    }

    override fun getItemCount(): Int = movies.size

    fun submitMovies(newMovies: List<Movie>) {
        movies = newMovies
        notifyDataSetChanged()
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

        fun bind(movie: Movie) {
            Timber.d("🎬 FeaturedViewHolder: Binding movie: ${movie.title}, genreIds: ${movie.genreIds}")
            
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
            stamp.setOnClickListener { onToggleWatched(movie) }
        }
    }
}