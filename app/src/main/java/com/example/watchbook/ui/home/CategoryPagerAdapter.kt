package com.example.watchbook.ui.home

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.paging.PagingData
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.watchbook.databinding.PageCategoryBinding
import com.example.watchbook.domain.model.Movie
import com.example.watchbook.domain.model.MovieCategory
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.Job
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
    
    // Store scroll states persistently (survives view holder recycling)
    private val persistentScrollStates = mutableMapOf<Int, Int>()
    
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
        
        holder.bind(category, position)
    }
    
    override fun onViewRecycled(holder: CategoryPageViewHolder) {
        super.onViewRecycled(holder)
        // Save scroll state before recycling
        val position = viewHolders.entries.find { it.value == holder }?.key
        position?.let { 
            persistentScrollStates[it] = holder.saveScrollState()
            viewHolders.remove(it)
            Timber.d("Saved scroll state on recycle for position $it: ${persistentScrollStates[it]}")
        }
        // Best-effort cancel of any collection owned by holder
        try {
            val field = holder.javaClass.getDeclaredField("collectJob")
            field.isAccessible = true
            (field.get(holder) as? kotlinx.coroutines.Job)?.cancel()
        } catch (_: Exception) { }
    }

    override fun getItemCount(): Int = categories.size

    inner class CategoryPageViewHolder(
        private val binding: PageCategoryBinding
    ) : RecyclerView.ViewHolder(binding.root) {

        private var movieAdapter: MovieListAdapter? = null
        private var currentCategory: MovieCategory? = null
        private val layoutManager = LinearLayoutManager(binding.root.context)
        private var collectJob: Job? = null

        init {
            // Set up RecyclerView with preserved layout manager
            binding.categoryRecyclerView.layoutManager = layoutManager
            binding.categoryRecyclerView.setHasFixedSize(true)
            
            // Add scroll listener to track scroll changes in real-time
            binding.categoryRecyclerView.addOnScrollListener(object : RecyclerView.OnScrollListener() {
                override fun onScrollStateChanged(recyclerView: RecyclerView, newState: Int) {
                    super.onScrollStateChanged(recyclerView, newState)
                    if (newState == RecyclerView.SCROLL_STATE_IDLE) {
                        // Save current position when scrolling stops
                        val position = viewHolders.entries.find { it.value == this@CategoryPageViewHolder }?.key
                        position?.let { pos ->
                            val scrollPosition = saveScrollState()
                            persistentScrollStates[pos] = scrollPosition
                            Timber.d("Auto-saved scroll position $scrollPosition for category position $pos")
                        }
                    }
                }
            })
            
            Timber.d("CategoryPageViewHolder initialized with preserved layout manager and scroll listener")
        }

        fun bind(category: MovieCategory, position: Int) {
            if (currentCategory == category && movieAdapter != null) {
                Timber.d("Category ${category::class.simpleName} already bound, restoring scroll state")
                // Restore scroll state if we have it
                persistentScrollStates[position]?.let { scrollPosition ->
                    restoreScrollState(scrollPosition)
                }
                return // Already bound and initialized
            }
            
            currentCategory = category
            Timber.d("Binding category page: ${category::class.simpleName}")

            // Create adapter for this category if needed
            if (movieAdapter == null) {
                movieAdapter = MovieListAdapter(
                    movieClickHandler
                )
                binding.categoryRecyclerView.adapter = movieAdapter
                Timber.d("Created new MovieListAdapter for ${category::class.simpleName}")
            }

            // Load movies for this category
            moviesFlowProvider?.invoke(category)?.let { moviesFlow ->
                // Cancel existing collection for this holder
                collectJob?.cancel()
                collectJob = lifecycleOwner.lifecycleScope.launch {
                    lifecycleOwner.lifecycle.repeatOnLifecycle(androidx.lifecycle.Lifecycle.State.STARTED) {
                        moviesFlow.collectLatest { pagingData ->
                         Timber.d("Loading movies for ${category::class.simpleName}")
                            movieAdapter?.submitData(pagingData)
                            // Restore scroll state after data is loaded
                            persistentScrollStates[position]?.let { scrollPosition ->
                                binding.categoryRecyclerView.post {
                                    restoreScrollState(scrollPosition)
                                     Timber.d("Auto-restored scroll position $scrollPosition for ${category::class.simpleName}")
                                }
                            }
                        }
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
                binding.categoryRecyclerView.post {
                    try {
                        layoutManager.scrollToPositionWithOffset(position, 0)
                         Timber.d("Restored scroll position: $position for category: ${currentCategory?.let { it::class.simpleName }}")
                    } catch (e: Exception) {
                        Timber.w(e, "Failed to restore scroll position $position")
                        // Fallback to simple scroll
                        layoutManager.scrollToPosition(position)
                    }
                }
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
     * Save scroll states for all active view holders and persistent storage
     */
    fun saveScrollStates(): Map<Int, Int> {
        // Save from active view holders
        viewHolders.forEach { (position, holder) ->
            persistentScrollStates[position] = holder.saveScrollState()
        }
        
        Timber.d("Saved ${persistentScrollStates.size} scroll states: $persistentScrollStates")
        return persistentScrollStates.toMap()
    }
    
    /**
     * Restore scroll states for specific positions (updates persistent storage)
     */
    fun restoreScrollStates(scrollStates: Map<Int, Int>) {
        // Update persistent storage
        persistentScrollStates.putAll(scrollStates)
        
        // Apply to any currently active view holders
        scrollStates.forEach { (position, scrollPosition) ->
            viewHolders[position]?.restoreScrollState(scrollPosition)
        }
        
        Timber.d("Restored ${scrollStates.size} scroll states: $scrollStates")
    }
    
    /**
     * Get current persistent scroll states (for fragment lifecycle)
     */
    fun getPersistentScrollStates(): Map<Int, Int> = persistentScrollStates.toMap()
}