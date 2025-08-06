package com.example.watchbook.ui.home

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.lifecycleScope
import androidx.paging.PagingData
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.watchbook.databinding.PageCategoryBinding
import com.example.watchbook.domain.model.Movie
import com.example.watchbook.domain.model.MovieCategory
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import timber.log.Timber

/**
 * ViewPager2 adapter that creates swipeable pages for each movie category.
 * Each page contains a RecyclerView showing movies for that specific category.
 * Preserves scroll states and adapter instances for smooth navigation.
 */
class CategoryPagerAdapter(
    private val categories: List<MovieCategory>,
    private val movieClickHandler: (Movie) -> Unit,
    private val toggleWatchedHandler: (Movie) -> Unit,
    private val isWatchedChecker: (Int) -> Boolean,
    private val lifecycleOwner: LifecycleOwner
) : RecyclerView.Adapter<CategoryPagerAdapter.CategoryPageViewHolder>() {

    private var moviesFlowProvider: ((MovieCategory) -> Flow<PagingData<Movie>>)? = null
    
    // Store view holders to preserve scroll states
    private val viewHolders = mutableMapOf<Int, CategoryPageViewHolder>()
    
    fun setMoviesFlowProvider(provider: (MovieCategory) -> Flow<PagingData<Movie>>) {
        moviesFlowProvider = provider
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): CategoryPageViewHolder {
        val binding = PageCategoryBinding.inflate(
            LayoutInflater.from(parent.context), parent, false
        )
        return CategoryPageViewHolder(binding)
    }

    override fun onBindViewHolder(holder: CategoryPageViewHolder, position: Int) {
        val category = categories[position]
        
        // Store the view holder for state preservation
        viewHolders[position] = holder
        
        holder.bind(category)
    }
    
    override fun onViewRecycled(holder: CategoryPageViewHolder) {
        super.onViewRecycled(holder)
        // Remove from map when recycled to prevent memory leaks
        val position = viewHolders.entries.find { it.value == holder }?.key
        position?.let { viewHolders.remove(it) }
    }

    override fun getItemCount(): Int = categories.size

    inner class CategoryPageViewHolder(
        private val binding: PageCategoryBinding
    ) : RecyclerView.ViewHolder(binding.root) {

        private var movieAdapter: MovieListAdapter? = null
        private var currentCategory: MovieCategory? = null
        private val layoutManager = LinearLayoutManager(binding.root.context)

        init {
            // Set up RecyclerView with preserved layout manager
            binding.categoryRecyclerView.layoutManager = layoutManager
            binding.categoryRecyclerView.setHasFixedSize(true)
            
            Timber.d("CategoryPageViewHolder initialized with preserved layout manager")
        }

        fun bind(category: MovieCategory) {
            if (currentCategory == category && movieAdapter != null) {
                Timber.d("Category ${category.displayName} already bound, skipping re-initialization")
                return // Already bound and initialized
            }
            
            currentCategory = category
            Timber.d("Binding category page: ${category.displayName}")

            // Create adapter for this category if needed
            if (movieAdapter == null) {
                movieAdapter = MovieListAdapter(
                    movieClickHandler, 
                    toggleWatchedHandler, 
                    isWatchedChecker
                )
                binding.categoryRecyclerView.adapter = movieAdapter
                Timber.d("Created new MovieListAdapter for ${category.displayName}")
            }

            // Load movies for this category
            moviesFlowProvider?.invoke(category)?.let { moviesFlow ->
                lifecycleOwner.lifecycleScope.launch {
                    moviesFlow.collectLatest { pagingData ->
                        Timber.d("Loading movies for ${category.displayName}")
                        movieAdapter?.submitData(pagingData)
                    }
                }
            }
        }
        
        fun refreshWatchedStates() {
            movieAdapter?.notifyDataSetChanged()
        }
        
        fun saveScrollState(): Int {
            return layoutManager.findFirstVisibleItemPosition()
        }
        
        fun restoreScrollState(position: Int) {
            if (position >= 0) {
                layoutManager.scrollToPosition(position)
                Timber.d("Restored scroll position: $position for category: ${currentCategory?.displayName}")
            }
        }
    }
    
    /**
     * Refresh watched states for all visible pages
     */
    fun refreshAllPages() {
        // This will be called when watched states change
        notifyDataSetChanged()
    }
    
    /**
     * Save scroll states for all active view holders
     */
    fun saveScrollStates(): Map<Int, Int> {
        val scrollStates = mutableMapOf<Int, Int>()
        viewHolders.forEach { (position, holder) ->
            scrollStates[position] = holder.saveScrollState()
        }
        return scrollStates
    }
    
    /**
     * Restore scroll states for specific positions
     */
    fun restoreScrollStates(scrollStates: Map<Int, Int>) {
        scrollStates.forEach { (position, scrollPosition) ->
            viewHolders[position]?.restoreScrollState(scrollPosition)
        }
    }
}