package com.example.watchbook.ui.home

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.example.watchbook.R
import com.example.watchbook.domain.model.Movie
import com.example.watchbook.domain.model.MovieCategory

data class MovieSection(
    val category: MovieCategory,
    val movies: List<Movie>
)

class MovieSectionAdapter(
    private val onMovieClick: (Movie) -> Unit,
    private val onToggleWatched: (Movie) -> Unit,
    private val isWatched: (Int) -> Boolean
) : RecyclerView.Adapter<MovieSectionAdapter.SectionViewHolder>() {

    private val sections = mutableListOf<MovieSection>()
    private val horizontalAdapters = mutableListOf<HorizontalMovieAdapter>()

    /** Refresh all horizontal adapters when watched status changes */
    fun refreshAllHorizontalAdapters() {
        timber.log.Timber.d("Refreshing ${horizontalAdapters.size} horizontal adapters for watched status change")
        horizontalAdapters.forEach { adapter ->
            adapter.notifyDataSetChanged()
        }
    }

    fun submitSections(newSections: List<MovieSection>) {
        sections.clear()
        sections.addAll(newSections)
        
        // Clear adapter tracking when sections change
        horizontalAdapters.clear()
        
        notifyDataSetChanged()
        
        // Debug logging
        timber.log.Timber.d("MovieSectionAdapter: Received ${newSections.size} sections")
        newSections.forEachIndexed { index, section ->
            timber.log.Timber.d("Section $index: ${section.category.displayName} with ${section.movies.size} movies")
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): SectionViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_movie_section, parent, false)
        return SectionViewHolder(view)
    }

    override fun onBindViewHolder(holder: SectionViewHolder, position: Int) {
        holder.bind(sections[position])
    }

    override fun getItemCount(): Int = sections.size

    inner class SectionViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        private val sectionTitle = view.findViewById<TextView>(R.id.sectionTitle)
        private val moviesRecycler = view.findViewById<RecyclerView>(R.id.moviesRecycler)
        private val movieAdapter = HorizontalMovieAdapter(onMovieClick, onToggleWatched, isWatched)

        init {
            moviesRecycler.adapter = movieAdapter
            // Register this adapter for watched status updates
            horizontalAdapters.add(movieAdapter)
        }

        fun bind(section: MovieSection) {
            sectionTitle.text = section.category.displayName
            movieAdapter.submitList(section.movies)
            
            timber.log.Timber.d("Binding section: ${section.category.displayName} with ${section.movies.size} movies")
            if (section.movies.isEmpty()) {
                timber.log.Timber.w("Section ${section.category.displayName} has no movies!")
            }
        }
    }
}