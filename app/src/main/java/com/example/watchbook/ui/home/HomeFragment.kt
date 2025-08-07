package com.example.watchbook.ui.home

import android.os.Bundle
import android.view.LayoutInflater
import android.view.Menu
import android.view.MenuInflater
import android.view.MenuItem
import android.view.View
import android.view.ViewGroup
import android.view.animation.AnimationUtils
import android.widget.LinearLayout
import androidx.core.view.MenuHost
import androidx.core.view.MenuProvider
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import androidx.activity.OnBackPressedCallback
import androidx.viewpager2.widget.ViewPager2
import com.example.watchbook.R
import com.example.watchbook.databinding.FragmentHomeBinding
import com.example.watchbook.databinding.FragmentHomeSectionsBinding
import com.example.watchbook.domain.model.Movie
import com.example.watchbook.domain.model.MovieCategory
import com.example.watchbook.ui.common.LoadStateAdapter
import com.google.android.material.tabs.TabLayout
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import timber.log.Timber
import kotlin.math.abs

@AndroidEntryPoint
class HomeFragment : Fragment() {

    private var _binding: FragmentHomeBinding? = null
    private val binding get() = _binding!!
    
    private var _sectionsBinding: FragmentHomeSectionsBinding? = null
    private val sectionsBinding get() = _sectionsBinding!!

    private val vm: HomeViewModel by viewModels()
    private lateinit var listAdapter: MovieListAdapter
    private lateinit var sectionsAdapter: MovieSectionAdapter
    private lateinit var featuredAdapter: FeaturedMovieAdapter
    private lateinit var categoryPagerAdapter: CategoryPagerAdapter
    
    // FAB menu state
    private var isFabMenuOpen = false
    
    // Scroll state preservation
    private var savedScrollStates: Map<Int, Int> = emptyMap()
    
    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentHomeBinding.inflate(inflater, container, false)
        _sectionsBinding = FragmentHomeSectionsBinding.bind(binding.sectionsLayout.root)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        setupMenu()
        setupAdapters()
        setupFeaturedCarousel()
        setupRecyclerViews()
        setupCategoryPager()
        setupTabs()
        setupClickListeners()
        setupScrollListener()
        setupBackNavigation()
        observeData()
        
        Timber.d("Initial view mode will be set by observer: ${if (vm.isGridView.value) "Sections" else "List"}")
    }

    override fun onPause() {
        super.onPause()
        // Save scroll states when fragment is paused (e.g., navigating to detail)
        try {
            if (this::categoryPagerAdapter.isInitialized) {
                savedScrollStates = categoryPagerAdapter.saveScrollStates()
            }
        } catch (e: Exception) {
            // Ignore any issues during state saving
        }
    }
    
    override fun onResume() {
        super.onResume()
        // Restore scroll states when fragment is resumed (e.g., coming back from detail)
        try {
            if (this::categoryPagerAdapter.isInitialized && savedScrollStates.isNotEmpty()) {
                // Restore immediately for any active view holders
                categoryPagerAdapter.restoreScrollStates(savedScrollStates)
                
                // Also schedule a delayed restore after potential view creation
                view?.postDelayed({
                    categoryPagerAdapter.restoreScrollStates(savedScrollStates)
                }, 300)
            }
        } catch (e: Exception) {
            // Ignore any issues during state restoration
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        // Save scroll states before view destruction
        try {
            if (this::categoryPagerAdapter.isInitialized) {
                savedScrollStates = categoryPagerAdapter.saveScrollStates()
            }
        } catch (e: Exception) {
            // Ignore any issues during state saving
        }
        
        sectionsBinding.featuredCarousel.adapter = null
        binding.recycler.adapter = null
        _binding = null
        _sectionsBinding = null
    }

    private fun setupMenu() {
        val menuHost: MenuHost = requireActivity()
        menuHost.addMenuProvider(object : MenuProvider {
            override fun onCreateMenu(menu: Menu, menuInflater: MenuInflater) {
                menuInflater.inflate(R.menu.home_menu, menu)
            }

            override fun onMenuItemSelected(menuItem: MenuItem): Boolean {
                return when (menuItem.itemId) {
                    R.id.action_toggle_view -> {
                        vm.toggleViewMode()
                        true
                    }
                    else -> false
                }
            }
        }, viewLifecycleOwner, Lifecycle.State.RESUMED)
    }

    private fun setupAdapters() {
        val movieClickHandler = { movie: Movie ->
            Timber.d("Navigating to detail for movie: ${movie.title} (ID: ${movie.id})")
            val action = HomeFragmentDirections.actionHomeToDetail(movie.id)
            findNavController().navigate(action)
        }

        val toggleWatchedHandler = { movie: Movie ->
            Timber.d("Toggling watched status for movie: ${movie.title}")
            
            // Get current state and calculate new state
            val currentWatchedState = vm.isMovieWatched(movie.id)
            val newWatchedState = !currentWatchedState
            
            // ALWAYS optimistically update featured adapter if movie matches
            featuredAdapter.updateMovieWatchedStatusOptimistic(movie.id, newWatchedState)
            
            // Also update the appropriate main view
            if (vm.isGridView.value) {
                // Update grid view sections optimistically
                sectionsAdapter.updateMovieWatchedStatusOptimistic(movie.id, newWatchedState)
            } else {
                // Update list view
                listAdapter.updateMovieWatchedStatusOptimistic(movie.id, newWatchedState)
            }
            
            // Then update the database (this will trigger the observer to sync all views)
            vm.toggleWatchedStatus(movie)
        }

        val isWatchedChecker = { movieId: Int -> vm.isMovieWatched(movieId) }

        listAdapter = MovieListAdapter(movieClickHandler, toggleWatchedHandler, isWatchedChecker)
        
        val sectionTitleClickHandler = { category: MovieCategory ->
            // Save current grid scroll position before navigating away
            saveCurrentGridScrollPosition()
            
            // Switch to list view and navigate to the selected category
            vm.setViewMode(false) // Switch to list view
            vm.selectCategory(category) // Set the selected category
            
            // Navigate ViewPager2 to the selected category
            val categoryIndex = vm.categories.indexOfFirst { it == category }
            if (categoryIndex != -1) {
                binding.categoriesViewPager.setCurrentItem(categoryIndex, true)
                // Also update the tab selection
                binding.tabLayout.selectTab(binding.tabLayout.getTabAt(categoryIndex))
            }
        }
        
        sectionsAdapter = MovieSectionAdapter(movieClickHandler, toggleWatchedHandler, isWatchedChecker, sectionTitleClickHandler)
        featuredAdapter = FeaturedMovieAdapter(
            movieClickHandler, 
            toggleWatchedHandler, 
            isWatchedChecker,
            vm.getRepository(),
            viewLifecycleOwner.lifecycleScope
        )
    }

    private fun setupFeaturedCarousel() {
        with(sectionsBinding.featuredCarousel) {
            adapter = featuredAdapter
            isUserInputEnabled = true
            offscreenPageLimit = 3
            setPageTransformer { page, position ->
                val absPos = abs(position)
                page.alpha = if (absPos <= 1) 1.0f - absPos * 0.3f else 0.0f
            }
        }
    }

    private fun setupSimpleCarouselIndicators(count: Int) {
        with(sectionsBinding.carouselIndicators) {
            removeAllViews()
            if (count <= 1) {
                visibility = View.GONE
                return
            }
            visibility = View.VISIBLE
            
            val dots = (0 until count).map { i ->
                View(requireContext()).apply {
                    layoutParams = LinearLayout.LayoutParams(12, 12).apply {
                        marginStart = if (i == 0) 0 else 8
                        marginEnd = if (i == count - 1) 0 else 8
                    }
                    background = androidx.core.content.ContextCompat.getDrawable(requireContext(),
                        if (i == 0) R.drawable.dot_active else R.drawable.dot_inactive)
                }
            }
            dots.forEach { addView(it) }

            sectionsBinding.featuredCarousel.registerOnPageChangeCallback(object : ViewPager2.OnPageChangeCallback() {
                override fun onPageSelected(position: Int) {
                    dots.forEachIndexed { index, dot ->
                        dot.background = androidx.core.content.ContextCompat.getDrawable(requireContext(),
                            if (index == position) R.drawable.dot_active else R.drawable.dot_inactive)
                    }
                }
            })
        }
    }

    private fun setupRecyclerViews() {
        sectionsBinding.sectionsRecycler.adapter = sectionsAdapter
        binding.recycler.adapter = listAdapter.withLoadStateFooter(LoadStateAdapter { listAdapter.retry() })
    }

    private fun setupTabs() {
        with(binding.tabLayout) {
            removeAllTabs()
            vm.categories.forEach { category ->
                addTab(newTab().setText(category.displayName))
            }

            val initialCategoryIndex = vm.categories.indexOfFirst { it == vm.selectedCategory.value }
            if (initialCategoryIndex != -1) {
                selectTab(getTabAt(initialCategoryIndex))
            }

            addOnTabSelectedListener(object : TabLayout.OnTabSelectedListener {
                override fun onTabSelected(tab: TabLayout.Tab?) {
                    tab?.position?.let { position ->
                        if (position < vm.categories.size) {
                            vm.selectCategory(vm.categories[position])
                            
                            // Navigate ViewPager2 to the selected category
                            if (!vm.isGridView.value) {
                                binding.categoriesViewPager.setCurrentItem(position, true)
                            } else {
                                scrollToTop()
                            }
                        }
                    }
                }
                override fun onTabUnselected(tab: TabLayout.Tab?) {}
                override fun onTabReselected(tab: TabLayout.Tab?) {}
            })
        }
    }

    private fun observeData() {
        viewLifecycleOwner.lifecycleScope.launch {
            vm.isGridView.collectLatest { isGridView -> updateViewMode(isGridView) }
        }
        
        viewLifecycleOwner.lifecycleScope.launch {
            vm.moviesFlow.collectLatest { pagingData ->
                listAdapter.submitData(pagingData)
            }
        }
        
        viewLifecycleOwner.lifecycleScope.launch {
            vm.movieSections.collectLatest { sections ->
                sectionsAdapter.submitSections(sections)
                
                val featuredMovies = sections.find { it.category == MovieCategory.Popular }?.movies?.take(5) ?: emptyList()
                if (featuredMovies.isNotEmpty()) {
                    featuredAdapter.submitMovies(featuredMovies)
                    setupSimpleCarouselIndicators(featuredMovies.size)
                }
            }
        }
        
        viewLifecycleOwner.lifecycleScope.launch {
            vm.watchedMovieIds.collectLatest { watchedIds ->
                Timber.d("Watched movie IDs updated: ${watchedIds.size} movies")
                
                // Update the appropriate view based on current mode
                if (vm.isGridView.value) {
                    // Update grid view components
                    sectionsAdapter.refreshAllHorizontalAdapters()
                    
                    // Also update featured adapter to ensure sync in case of any missed updates
                    // This acts as a safety net for the optimistic updates
                    // We delay slightly to let any pending optimistic updates finish
                    kotlinx.coroutines.delay(100)
                    
                    // Check if any featured movies need sync correction
                    val featuredMovies = vm.movieSections.value.find { 
                        it.category == com.example.watchbook.domain.model.MovieCategory.Popular 
                    }?.movies?.take(5) ?: emptyList()
                    
                    featuredMovies.forEach { movie ->
                        val expectedState = watchedIds.contains(movie.id)
                        // This will correct any state mismatches without causing layout issues
                        featuredAdapter.updateMovieWatchedStatusOptimistic(movie.id, expectedState)
                    }
                } else {
                    // Update list view - refresh the adapter to show updated badges
                    // PagingDataAdapter will automatically handle the state changes
                    // We use notifyDataSetChanged as a fallback for any missed optimistic updates
                    listAdapter.notifyDataSetChanged()
                }
            }
        }
    }
    
    private fun updateViewMode(isGridView: Boolean) {
        binding.sectionsLayout.root.isVisible = isGridView
        binding.recycler.isVisible = false // Old list view disabled
        binding.categoriesViewPager.isVisible = !isGridView // New ViewPager2 for list mode
        binding.tabLayout.isVisible = !isGridView
        view?.requestLayout()
        
        // Update toggle view icon based on current mode
        val iconRes = if (isGridView) R.drawable.ic_view_list else R.drawable.ic_view_grid
        binding.fabToggleView.setImageResource(iconRes)
        
        // Synchronize watched states when switching views
        syncWatchedStatesOnViewSwitch(isGridView)
    }

    private fun syncWatchedStatesOnViewSwitch(toGridView: Boolean) {
        val watchedIds = vm.watchedMovieIds.value
        Timber.d("Syncing watched states on view switch to ${if (toGridView) "grid" else "list"}, ${watchedIds.size} watched movies")
        
        if (toGridView) {
            // Switching to grid view - sync featured carousel and sections
            sectionsAdapter.refreshAllHorizontalAdapters()
            
            // Restore saved scroll position
            restoreGridScrollPosition()
            
            // Sync featured movies
            val featuredMovies = vm.movieSections.value.find { 
                it.category == com.example.watchbook.domain.model.MovieCategory.Popular 
            }?.movies?.take(5) ?: emptyList()
            
            featuredMovies.forEach { movie ->
                val expectedState = watchedIds.contains(movie.id)
                featuredAdapter.updateMovieWatchedStatusOptimistic(movie.id, expectedState)
            }
        } else {
            // Switching to list view - refresh the paging adapter
            listAdapter.notifyDataSetChanged()
        }
    }
    
    private fun saveCurrentGridScrollPosition() {
        val layoutManager = sectionsBinding.sectionsRecycler.layoutManager as? androidx.recyclerview.widget.LinearLayoutManager
        layoutManager?.let {
            val position = it.findFirstVisibleItemPosition()
            val firstVisibleView = it.findViewByPosition(position)
            val offset = firstVisibleView?.top ?: 0
            vm.saveGridScrollPosition(position, offset)
        }
    }
    
    private fun restoreGridScrollPosition() {
        val (position, offset) = vm.getSavedGridScrollPosition()
        if (position > 0 || offset != 0) {
            // Post to ensure the RecyclerView is properly laid out
            sectionsBinding.sectionsRecycler.post {
                val layoutManager = sectionsBinding.sectionsRecycler.layoutManager as? androidx.recyclerview.widget.LinearLayoutManager
                layoutManager?.scrollToPositionWithOffset(position, offset)
                Timber.d("Restored grid scroll position: $position, offset: $offset")
            }
        }
    }
    
    private fun setupBackNavigation() {
        // Handle back press when in list view to return to grid view
        val backPressedCallback = object : OnBackPressedCallback(false) {
            override fun handleOnBackPressed() {
                if (!vm.isGridView.value) {
                    // We're in list view, go back to grid view
                    vm.setViewMode(true)
                } else {
                    // We're in grid view, use default back behavior
                    isEnabled = false
                    requireActivity().onBackPressedDispatcher.onBackPressed()
                }
            }
        }
        
        requireActivity().onBackPressedDispatcher.addCallback(viewLifecycleOwner, backPressedCallback)
        
        // Update callback enabled state based on view mode
        viewLifecycleOwner.lifecycleScope.launch {
            vm.isGridView.collectLatest { isGridView ->
                backPressedCallback.isEnabled = !isGridView // Enable when in list view
            }
        }
    }

    private fun setupClickListeners() {
        // FAB menu click listeners
        binding.fabMenu.setOnClickListener { 
            Timber.d("FAB menu clicked, current state: $isFabMenuOpen")
            toggleFabMenu() 
        }
        binding.fabProfile.setOnClickListener { 
            closeFabMenu()
            findNavController().navigate(R.id.action_home_to_profile)
        }
        binding.fabToggleView.setOnClickListener { 
            closeFabMenu()
            vm.toggleViewMode()
        }
        
        // Bottom FAB click listeners
        binding.fabSearch.setOnClickListener { findNavController().navigate(R.id.action_home_to_search) }
        binding.fabStampbook.setOnClickListener { findNavController().navigate(R.id.action_home_to_stampbook) }
        
        // Close FAB menu when tapping outside
        binding.root.setOnClickListener { 
            if (isFabMenuOpen) {
                closeFabMenu()
            }
        }
    }
    
    private fun toggleFabMenu() {
        if (isFabMenuOpen) {
            closeFabMenu()
        } else {
            openFabMenu()
        }
    }
    
    private fun openFabMenu() {
        Timber.d("Opening FAB menu")
        isFabMenuOpen = true
        
        // Prepare views - make them visible but invisible via alpha/scale
        binding.fabMenuProfile.visibility = View.VISIBLE
        binding.fabMenuToggle.visibility = View.VISIBLE
        binding.fabMenuProfile.alpha = 0f
        binding.fabMenuToggle.alpha = 0f
        binding.fabMenuProfile.scaleX = 0f
        binding.fabMenuProfile.scaleY = 0f
        binding.fabMenuToggle.scaleX = 0f
        binding.fabMenuToggle.scaleY = 0f
        
        // Rotate main FAB
        val rotateAnim = AnimationUtils.loadAnimation(requireContext(), R.anim.fab_rotate_forward)
        binding.fabMenu.startAnimation(rotateAnim)
        
        // Animate first menu item
        binding.fabMenuProfile.animate()
            .alpha(1f)
            .scaleX(1f)
            .scaleY(1f)
            .setDuration(300)
            .setInterpolator(android.view.animation.OvershootInterpolator())
            .start()
        
        // Animate second menu item with slight delay for staggered effect
        binding.fabMenuToggle.postDelayed({
            binding.fabMenuToggle.animate()
                .alpha(1f)
                .scaleX(1f)
                .scaleY(1f)
                .setDuration(300)
                .setInterpolator(android.view.animation.OvershootInterpolator())
                .start()
        }, 50)
    }
    
    private fun closeFabMenu() {
        isFabMenuOpen = false
        
        // Rotate main FAB back
        val rotateAnim = AnimationUtils.loadAnimation(requireContext(), R.anim.fab_rotate_backward)
        binding.fabMenu.startAnimation(rotateAnim)
        
        // Animate menu items out
        binding.fabMenuProfile.animate()
            .alpha(0f)
            .scaleX(0f)
            .scaleY(0f)
            .setDuration(200)
            .setInterpolator(android.view.animation.AccelerateInterpolator())
            .withEndAction {
                binding.fabMenuProfile.visibility = View.GONE
            }
            .start()
        
        binding.fabMenuToggle.animate()
            .alpha(0f)
            .scaleX(0f)
            .scaleY(0f)
            .setDuration(200)
            .setInterpolator(android.view.animation.AccelerateInterpolator())
            .withEndAction {
                binding.fabMenuToggle.visibility = View.GONE
            }
            .start()
    }
    
    private fun setupScrollListener() {
        sectionsBinding.scrollContent.setOnScrollChangeListener { _, _, scrollY, _, _ ->
            val maxScroll = 300f
            val scrollProgress = (scrollY / maxScroll).coerceAtMost(1f)
            val finalAlpha = 0.9f - (scrollProgress * 0.6f)
            val colorWithAlpha = ((finalAlpha * 255).toInt() shl 24)
            binding.topBar.setBackgroundColor(colorWithAlpha)
        }
    }
    
    private fun setupCategoryPager() {
        categoryPagerAdapter = CategoryPagerAdapter(
            categories = vm.categories,
            movieClickHandler = { movie ->
                val action = com.example.watchbook.ui.home.HomeFragmentDirections.actionHomeToDetail(movie.id)
                findNavController().navigate(action)
            },
            toggleWatchedHandler = { movie ->
                Timber.d("Toggling watched status for movie: ${movie.title}")
                
                // Update database (this will trigger observers to sync all views)
                vm.toggleWatchedStatus(movie)
            },
            isWatchedChecker = { movieId -> vm.isMovieWatched(movieId) },
            lifecycleOwner = viewLifecycleOwner
        )
        
        // Set up the movies flow provider
        categoryPagerAdapter.setMoviesFlowProvider { category ->
            vm.getMoviesForCategory(category)
        }
        
        binding.categoriesViewPager.adapter = categoryPagerAdapter
        
        // Add page change callback to sync with tabs
        binding.categoriesViewPager.registerOnPageChangeCallback(object : androidx.viewpager2.widget.ViewPager2.OnPageChangeCallback() {
            override fun onPageSelected(position: Int) {
                super.onPageSelected(position)
                val category = vm.categories[position]
                vm.selectCategory(category)
                
                // Update tab selection
                binding.tabLayout.selectTab(binding.tabLayout.getTabAt(position))
                
                // Save scroll states whenever page changes
                try {
                    savedScrollStates = categoryPagerAdapter.saveScrollStates()
                } catch (e: Exception) {
                    // Ignore save errors
                }
                
                Timber.d("ViewPager page changed to: ${category.displayName}, position: $position")
            }
        })
        
        // Set initial page to match selected category
        val initialCategoryIndex = vm.categories.indexOfFirst { it == vm.selectedCategory.value }
        if (initialCategoryIndex != -1) {
            binding.categoriesViewPager.setCurrentItem(initialCategoryIndex, false)
        }
    }
    

    
    private fun scrollToTop() {
        if (binding.recycler.isVisible) {
            // Use smooth scrolling for better UX
            binding.recycler.smoothScrollToPosition(0)
        }
        if (sectionsBinding.scrollContent.isVisible) {
            sectionsBinding.scrollContent.smoothScrollTo(0, 0)
        }
    }
}