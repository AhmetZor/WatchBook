package com.example.watchbook.ui.home


import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import com.example.watchbook.databinding.ItemFeaturedMovieBinding
import androidx.recyclerview.widget.RecyclerView
import com.example.watchbook.domain.model.Movie
import com.example.watchbook.utils.ImageLoader
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.DiffUtil
import timber.log.Timber

class FeaturedMovieAdapter(
    private val onMovieClick: (Movie) -> Unit,
    private val genreResolver: (List<Int>) -> String
) : ListAdapter<Movie, FeaturedMovieAdapter.FeaturedViewHolder>(FeaturedMovieDiffCallback()) {

    private var recyclerView: RecyclerView? = null

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): FeaturedViewHolder {
        val binding = ItemFeaturedMovieBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return FeaturedViewHolder(binding, onMovieClick, genreResolver)
    }

    override fun onBindViewHolder(holder: FeaturedViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    override fun onAttachedToRecyclerView(recyclerView: RecyclerView) {
        super.onAttachedToRecyclerView(recyclerView)
        this.recyclerView = recyclerView
    }

    override fun onDetachedFromRecyclerView(recyclerView: RecyclerView) {
        super.onDetachedFromRecyclerView(recyclerView)
        this.recyclerView = null
    }

    fun submitMovies(newMovies: List<Movie>) {
        submitList(newMovies)
    }

    class FeaturedViewHolder(
        private val binding: ItemFeaturedMovieBinding,
        private val onMovieClick: (Movie) -> Unit,
        private val resolveGenres: (List<Int>) -> String
    ) : RecyclerView.ViewHolder(binding.root) {

        private val poster: ImageView = binding.featuredPoster
        private val title: TextView = binding.featuredTitle
        private val year: TextView = binding.featuredYear
        private val genres: TextView = binding.featuredGenres
        private val stamp: ImageView = binding.featuredStamp

        private var currentMovie: Movie? = null


        fun bind(movie: Movie) {
            // Enable enhanced long press
            binding.root.isLongClickable = true
            Timber.d("🎬 FeaturedViewHolder: Binding movie: ${movie.title}, genreIds: ${movie.genreIds}")

            currentMovie = movie
            title.text = movie.title
            year.text = movie.releaseDate?.take(4) ?: "Unknown"

            // Resolve genres synchronously through provided resolver
            val genreText = resolveGenres(movie.genreIds)
            Timber.d("🎬 FeaturedViewHolder: Genre text for ${movie.title}: '$genreText'")
            if (genreText.isNotEmpty()) {
                genres.text = genreText
                genres.visibility = View.VISIBLE
            } else {
                genres.visibility = View.GONE
            }

            // Load backdrop image for featured carousel using utility
            ImageLoader.loadBackdropImage(poster, movie.backdropPath, movie.posterPath)

            stamp.visibility = View.GONE

            // Set click listeners
            binding.root.setOnClickListener { onMovieClick(movie) }
        }
    }

    private class FeaturedMovieDiffCallback : DiffUtil.ItemCallback<Movie>() {
        override fun areItemsTheSame(oldItem: Movie, newItem: Movie): Boolean = oldItem.id == newItem.id
        override fun areContentsTheSame(oldItem: Movie, newItem: Movie): Boolean = oldItem == newItem
    }
}