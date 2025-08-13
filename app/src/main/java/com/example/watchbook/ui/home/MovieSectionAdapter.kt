package com.example.watchbook.ui.home

import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.DiffUtil
import com.example.watchbook.databinding.ItemMovieSectionBinding
import com.example.watchbook.domain.model.Movie
import com.example.watchbook.domain.model.MovieCategory
import com.example.watchbook.ui.components.FullScreenMovieCardManager

data class MovieSection(
    val category: MovieCategory,
    val movies: List<Movie>
)

class MovieSectionAdapter(
    private val onMovieClick: (Movie) -> Unit,
    private val onSectionTitleClick: (MovieCategory) -> Unit,
    private val fullScreenManager: FullScreenMovieCardManager? = null,
    private val onWatchStateChanged: ((Movie, com.example.watchbook.domain.model.WatchState) -> Unit)? = null,
    private val resolveWatchState: (Int) -> com.example.watchbook.domain.model.WatchState
) : ListAdapter<MovieSection, MovieSectionAdapter.SectionViewHolder>(MovieSectionDiffCallback()) {

    private val horizontalAdapters = mutableListOf<HorizontalMovieAdapter>()
    private val sectionToLayoutManager = mutableMapOf<MovieCategory, LinearLayoutManager>()

    /** Refresh all horizontal adapters when watched status changes */
    fun refreshAllHorizontalAdapters() {
        timber.log.Timber.d("Refreshing ${horizontalAdapters.size} horizontal adapters for watched status change")
        horizontalAdapters.forEach { adapter ->
            adapter.notifyDataSetChanged()
        }
    }


    fun submitSections(newSections: List<MovieSection>) {
        horizontalAdapters.clear()
        submitList(newSections)
        timber.log.Timber.d("MovieSectionAdapter: Received ${newSections.size} sections")
        newSections.forEachIndexed { index, section ->
            timber.log.Timber.d("Section $index: ${section.category::class.simpleName} with ${section.movies.size} movies")
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): SectionViewHolder {
        val binding = ItemMovieSectionBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return SectionViewHolder(binding)
    }

    override fun onBindViewHolder(holder: SectionViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    inner class SectionViewHolder(private val binding: ItemMovieSectionBinding) : RecyclerView.ViewHolder(binding.root) {
        private val sectionTitle = binding.sectionTitle
        private val moviesRecycler = binding.moviesRecycler
        private val movieAdapter = HorizontalMovieAdapter(
            onClick = onMovieClick,
            fullScreenManager = fullScreenManager,
            onWatchStateChanged = { movie, state -> onWatchStateChanged?.invoke(movie, state) },
            getWatchState = { id -> resolveWatchState(id) }
        )

        init {
            // Configure RecyclerView for optimal horizontal scrolling
            moviesRecycler.adapter = movieAdapter
            val layoutManager = moviesRecycler.layoutManager as LinearLayoutManager
            layoutManager.initialPrefetchItemCount = 4 // Preload 4 items ahead
            
            // Increase item prefetch distance for smoother scrolling
            moviesRecycler.setItemViewCacheSize(10) // Keep 10 views in cache
            moviesRecycler.setHasFixedSize(true) // All items have same size
            moviesRecycler.itemAnimator = null

            // Register this adapter for watched status updates
            horizontalAdapters.add(movieAdapter)
        }

        fun bind(section: MovieSection) {
            sectionTitle.text = section.category::class.simpleName
            // Submit the list, then restore scroll in the commit callback to avoid being overridden by layout/diff
            val lm = (moviesRecycler.layoutManager as LinearLayoutManager)
            movieAdapter.submitList(section.movies) {
                // Retrieve saved scroll (position, offset) from parent tag provider set by HomeFragment
                val tagKey = com.example.watchbook.R.id.tag_section_scroll_provider
                val provider = (itemView.parent as? RecyclerView)?.getTag(tagKey) as? (MovieCategory) -> Pair<Int, Int>
                val (savedPos, savedOffset) = provider?.invoke(section.category) ?: (0 to 0)
                if (savedPos != 0 || savedOffset != 0) {
                    moviesRecycler.post {
                        lm.scrollToPositionWithOffset(savedPos, savedOffset)
                    }
                }
            }
            
            // Implement alternating title alignment pattern based on category
            // Use category index in the categories list for consistent positioning
            val allCategories = MovieCategory.getAll()
            val categoryPosition = allCategories.indexOf(section.category)
            val isEven = categoryPosition % 2 == 0
            
            // Configure title alignment and layout gravity
            val layoutParams = sectionTitle.layoutParams as LinearLayout.LayoutParams
            val context = sectionTitle.context
            val density = context.resources.displayMetrics.density
            
            if (isEven) {
                // Even positions: Right alignment (starting from right)
                sectionTitle.textAlignment = View.TEXT_ALIGNMENT_TEXT_END
                layoutParams.gravity = Gravity.END
                layoutParams.marginStart = (4 * density).toInt()
                layoutParams.marginEnd = (16 * density).toInt()
            } else {
                // Odd positions: Left alignment
                sectionTitle.textAlignment = View.TEXT_ALIGNMENT_TEXT_START
                layoutParams.gravity = Gravity.START
                layoutParams.marginStart = (16 * density).toInt()
                layoutParams.marginEnd = (4 * density).toInt()
            }
            sectionTitle.layoutParams = layoutParams
            
            // Note: RecyclerView prefetch settings above will handle smooth scrolling
            // Images will load on-demand with caching enabled
            
            // Make section title clickable to navigate to full list view
            sectionTitle.setOnClickListener {
                timber.log.Timber.d("Section title clicked: ${section.category::class.simpleName}")
                onSectionTitleClick(section.category)
            }
            
            timber.log.Timber.d("Binding section: ${section.category::class.simpleName} with ${section.movies.size} movies at position $categoryPosition (${if (isEven) "right" else "left"} aligned)")
            if (section.movies.isEmpty()) {
                timber.log.Timber.w("Section ${section.category::class.simpleName} has no movies!")
            }
        }
    }

    private class MovieSectionDiffCallback : DiffUtil.ItemCallback<MovieSection>() {
        override fun areItemsTheSame(oldItem: MovieSection, newItem: MovieSection): Boolean =
            oldItem.category == newItem.category
        override fun areContentsTheSame(oldItem: MovieSection, newItem: MovieSection): Boolean =
            oldItem == newItem
    }
}