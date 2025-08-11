package com.example.watchbook.ui.home

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.animation.AnimationUtils
import android.widget.LinearLayout
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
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
import androidx.lifecycle.repeatOnLifecycle
import timber.log.Timber
import kotlin.math.abs
import com.example.watchbook.ui.components.FullScreenMovieCardManager

@AndroidEntryPoint
class HomeFragment : Fragment() {

    private var _binding: FragmentHomeBinding? = null
    private val binding get() = _binding!!
    
    private var _sectionsBinding: FragmentHomeSectionsBinding? = null
    private val sectionsBinding get() = _sectionsBinding!!

    internal val vm: HomeViewModel by viewModels()
    private lateinit var listAdapter: MovieListAdapter
    private lateinit var sectionsAdapter: MovieSectionAdapter
    private lateinit var featuredAdapter: FeaturedMovieAdapter
    private lateinit var categoryPagerAdapter: CategoryPagerFragmentAdapter
    private lateinit var fullScreenManager: FullScreenMovieCardManager
    
    // FAB menu state
    private var isFabMenuOpen = false
    
    // Scroll state preservation no longer used with fragment-based pager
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

        // Attempt to restore scroll immediately on view creation (final restore also happens after data submit)
        if (vm.isGridView.value) {
            sectionsBinding.scrollContent.post { restoreScrollY() }
        }
    }

    // Removed onPause/onResume scroll state persistence; handled within each page
    
    override fun onResume() {
        super.onResume()
        // When returning from detail, data may not change, so proactively restore scroll
        if (vm.isGridView.value && _sectionsBinding != null) {
            sectionsBinding.sectionsRecycler.post {
                restoreGridScrollPosition()
                restoreScrollYAfterLayout()
                restoreVisibleSectionsHorizontalScroll()
            }
        }
    }
    override fun onDestroyView() {
        super.onDestroyView()
        // No longer saving pager scroll states here
        
        // Clean up full-screen manager
        if (this::fullScreenManager.isInitialized) {
            fullScreenManager.destroy()
        }
        
        // Persist scroll before tearing down views
        if (vm.isGridView.value && _sectionsBinding != null) {
            saveCurrentScrollY()
            saveCurrentGridScrollPosition()
        }

        sectionsBinding.featuredCarousel.adapter = null
        binding.recycler.adapter = null
        _binding = null
        _sectionsBinding = null
    }

    private fun setupAdapters() {
        // Initialize the full-screen manager on the Activity content root so the card can appear above
        // the top bar and all buttons
        val activityRoot = requireActivity().findViewById<ViewGroup>(android.R.id.content)
        fullScreenManager = FullScreenMovieCardManager(requireContext(), activityRoot)
        // Provide genre resolver for fullscreen card via parent view tag using app-specific id
        activityRoot.setTag(R.id.tag_genre_resolver, { ids: List<Int> -> vm.resolveGenresText(ids) })
        
        val movieClickHandler = { movie: Movie ->
            // Preserve current grid scroll before navigating away
            saveCurrentGridScrollPosition()
            saveCurrentScrollY()
            Timber.d("Navigating to detail for movie: ${movie.title} (ID: ${movie.id})")
            val action = HomeFragmentDirections.actionHomeToDetail(movie.id)
            findNavController().navigate(action)
        }

        // Legacy toggle handlers removed; we now use explicit watch states

        listAdapter = MovieListAdapter(movieClickHandler)
        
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
        
        sectionsAdapter = MovieSectionAdapter(
            onMovieClick = movieClickHandler,
            onSectionTitleClick = sectionTitleClickHandler,
            fullScreenManager = fullScreenManager,
            onWatchStateChanged = { movie, state -> vm.setMovieWatchState(movie, state) },
            resolveWatchState = { id ->
                when {
                    vm.watchedMovieIds.value.contains(id) -> com.example.watchbook.data.local.entity.WatchState.WATCHED
                    vm.willWatchMovieIds.value.contains(id) -> com.example.watchbook.data.local.entity.WatchState.WILL_WATCH
                    vm.notInterestedMovieIds.value.contains(id) -> com.example.watchbook.data.local.entity.WatchState.NOT_INTERESTED
                    else -> com.example.watchbook.data.local.entity.WatchState.NONE
                }
            }
        )
        featuredAdapter = FeaturedMovieAdapter(
            movieClickHandler,
            genreResolver = { ids -> vm.resolveGenresText(ids) }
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
        sectionsAdapter.stateRestorationPolicy = androidx.recyclerview.widget.RecyclerView.Adapter.StateRestorationPolicy.PREVENT_WHEN_EMPTY
        // Provide per-section scroll save/restore hooks via tags
        sectionsBinding.sectionsRecycler.setTag(
            R.id.tag_section_scroll_provider,
            { category: com.example.watchbook.domain.model.MovieCategory -> vm.getSectionHorizontalScroll(category) }
        )
        // Removed legacy list adapter hookup to avoid hidden unused work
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
            viewLifecycleOwner.lifecycle.repeatOnLifecycle(androidx.lifecycle.Lifecycle.State.STARTED) {
                launch {
                    vm.isGridView.collectLatest { isGridView -> updateViewMode(isGridView) }
                }
                launch {
                    vm.movieSections.collectLatest { sections ->
                        // Save current scroll so a refresh due to stamp updates won't jump to top
                        if (vm.isGridView.value && sectionsBinding.sectionsRecycler.isAttachedToWindow) {
                            saveCurrentGridScrollPosition()
                            saveCurrentScrollY()
                        }

                        sectionsAdapter.submitSections(sections)

                        // Restore scroll position after the new data is applied
                        if (vm.isGridView.value) {
                            sectionsBinding.sectionsRecycler.post {
                                restoreGridScrollPosition()
                                restoreScrollYAfterLayout()
                            }
                        }

                        val featuredMovies = sections.find { it.category == MovieCategory.Popular }?.movies?.take(5) ?: emptyList()
                        if (featuredMovies.isNotEmpty()) {
                            featuredAdapter.submitMovies(featuredMovies)
                            setupSimpleCarouselIndicators(featuredMovies.size)
                            // Featured area height can change; restore scroll again after it updates
                            sectionsBinding.scrollContent.post { restoreScrollYAfterLayout() }
                        }
                    }
                }
                launch {
                    vm.watchedMovieIds.collectLatest { watchedIds ->
                        Timber.d("Watched movie IDs updated: ${watchedIds.size} movies")
                        if (vm.isGridView.value) {
                            sectionsAdapter.refreshAllHorizontalAdapters()
                        }
                    }
                }
            }
        }
    }
    
    private fun updateViewMode(isGridView: Boolean) {
        try {
            // Update visibility
            binding.sectionsLayout.root.isVisible = isGridView
            binding.categoriesViewPager.isVisible = !isGridView
            binding.tabLayout.isVisible = !isGridView
            
            // Only request layout if the view is properly attached
            if (isAdded && !isDetached) {
                view?.requestLayout()
            }
            
            // Update toggle view icon based on current mode
            val iconRes = if (isGridView) R.drawable.ic_view_list else R.drawable.ic_view_grid
            binding.fabToggleView.setImageResource(iconRes)
            
            // Synchronize watched states when switching views
            syncWatchedStatesOnViewSwitch(isGridView)
            
            Timber.d("View mode updated successfully to: ${if (isGridView) "Grid" else "List"}")
        } catch (e: Exception) {
            Timber.e(e, "Error updating view mode to: ${if (isGridView) "Grid" else "List"}")
        }
    }

    private fun syncWatchedStatesOnViewSwitch(toGridView: Boolean) {
        try {
            val watchedIds = vm.watchedMovieIds.value
            Timber.d("Syncing watched states on view switch to ${if (toGridView) "grid" else "list"}, ${watchedIds.size} watched movies")
            
            if (toGridView) {
                // Switching to grid view - sync featured carousel and sections
                sectionsAdapter.refreshAllHorizontalAdapters()
                
                // Restore saved scroll position
                restoreGridScrollPosition()
                restoreScrollY()
                
                // No-op

            } else {
                // Switching to list view - no action needed, CategoryPageFragment handles its own data
            }
            
            Timber.d("Successfully synced watched states for ${if (toGridView) "grid" else "list"} view")
        } catch (e: Exception) {
            Timber.e(e, "Error syncing watched states for ${if (toGridView) "grid" else "list"} view")
        }
    }

    override fun onPause() {
        super.onPause()
        if (vm.isGridView.value) {
            saveCurrentScrollY()
            saveCurrentGridScrollPosition()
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
        // Save horizontal scroll for each visible section as well
        val outerRv = sectionsBinding.sectionsRecycler
        for (i in 0 until outerRv.childCount) {
            val child = outerRv.getChildAt(i) ?: continue
            val innerRv = child.findViewById<androidx.recyclerview.widget.RecyclerView>(com.example.watchbook.R.id.moviesRecycler)
            val lm = innerRv?.layoutManager as? androidx.recyclerview.widget.LinearLayoutManager ?: continue
            val firstPos = lm.findFirstVisibleItemPosition()
            val firstView = lm.findViewByPosition(firstPos)
            val offset = firstView?.left ?: 0
            val adapterPos = outerRv.getChildAdapterPosition(child)
            if (adapterPos != androidx.recyclerview.widget.RecyclerView.NO_POSITION) {
                val section = sectionsAdapter.currentList.getOrNull(adapterPos)
                section?.let { vm.saveSectionHorizontalScroll(it.category, firstPos, offset) }
            }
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

    /** Restore horizontal scroll for all currently visible sections */
    private fun restoreVisibleSectionsHorizontalScroll() {
        val outerRv = sectionsBinding.sectionsRecycler
        val tagKey = R.id.tag_section_scroll_provider
        val provider = outerRv.getTag(tagKey) as? (com.example.watchbook.domain.model.MovieCategory) -> Pair<Int, Int>
        for (i in 0 until outerRv.childCount) {
            val child = outerRv.getChildAt(i) ?: continue
            val adapterPos = outerRv.getChildAdapterPosition(child)
            if (adapterPos == androidx.recyclerview.widget.RecyclerView.NO_POSITION) continue
            val section = sectionsAdapter.currentList.getOrNull(adapterPos) ?: continue
            val innerRv = child.findViewById<androidx.recyclerview.widget.RecyclerView>(com.example.watchbook.R.id.moviesRecycler)
            val lm = innerRv?.layoutManager as? androidx.recyclerview.widget.LinearLayoutManager ?: continue
            val (savedPos, savedOffset) = provider?.invoke(section.category) ?: (0 to 0)
            if (savedPos != 0 || savedOffset != 0) {
                innerRv.post { lm.scrollToPositionWithOffset(savedPos, savedOffset) }
            }
        }
    }

    private fun saveCurrentScrollY() {
        val y = sectionsBinding.scrollContent.scrollY
        vm.saveGridScrollY(y)
        Timber.d("Saved NestedScrollView scrollY: $y")
    }

    private fun restoreScrollY() {
        val y = vm.getSavedGridScrollY()
        if (y != 0) {
            sectionsBinding.scrollContent.post {
                sectionsBinding.scrollContent.scrollTo(0, y)
                Timber.d("Restored NestedScrollView scrollY: $y")
            }
        }
    }

    private fun restoreScrollYAfterLayout() {
        val desiredY = vm.getSavedGridScrollY()
        if (desiredY == 0) return
        val scrollView = sectionsBinding.scrollContent
        scrollView.viewTreeObserver.addOnGlobalLayoutListener(object : android.view.ViewTreeObserver.OnGlobalLayoutListener {
            private var attempts = 0
            override fun onGlobalLayout() {
                attempts++
                if (attempts > 3 || !isAdded) {
                    scrollView.viewTreeObserver.removeOnGlobalLayoutListener(this)
                    return
                }
                scrollView.post {
                    scrollView.scrollTo(0, desiredY)
                    Timber.d("Restored NestedScrollView scrollY after layout to: $desiredY (attempt $attempts)")
                }
            }
        })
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
        // FAB menu toggle
        binding.fabMenu.setOnClickListener {
            toggleFabMenu()
        }
        
        // FAB menu items
        binding.fabProfile.setOnClickListener {
            val action = HomeFragmentDirections.actionHomeToProfile()
            findNavController().navigate(action)
            closeFabMenu()
        }
        
        binding.fabToggleView.setOnClickListener {
            vm.toggleViewMode()
            closeFabMenu()
        }
        
        // Bottom navigation
        binding.fabStampbook.setOnClickListener {
            val action = HomeFragmentDirections.actionHomeToStampbook()
            findNavController().navigate(action)
        }
        
        binding.fabSearch.setOnClickListener {
            val action = HomeFragmentDirections.actionHomeToSearch()
            findNavController().navigate(action)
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
        categoryPagerAdapter = CategoryPagerFragmentAdapter(this, vm.categories)
        binding.categoriesViewPager.adapter = categoryPagerAdapter
        
        // Set ViewPager2 to retain fragments to prevent recreation
        // Use a smaller offscreen limit to prevent all fragments from being created at once
        binding.categoriesViewPager.offscreenPageLimit = 1
        
        // Add page change callback to sync with tabs
        binding.categoriesViewPager.registerOnPageChangeCallback(object : androidx.viewpager2.widget.ViewPager2.OnPageChangeCallback() {
            override fun onPageSelected(position: Int) {
                super.onPageSelected(position)
                val category = vm.categories[position]
                vm.selectCategory(category)
                
                // Update tab selection
                binding.tabLayout.selectTab(binding.tabLayout.getTabAt(position))
                
                // Scroll state saving handled per fragment/page
                
                Timber.d("ViewPager page changed to: ${category.displayName}, position: $position")
            }
        })
        
        // Set initial page to match selected category
        val initialCategoryIndex = vm.categories.indexOfFirst { it == vm.selectedCategory.value }
        if (initialCategoryIndex != -1) {
            binding.categoriesViewPager.setCurrentItem(initialCategoryIndex, false)
        }
        
        Timber.d("Category pager setup completed with ${vm.categories.size} categories")
    }
    

    
    private fun scrollToTop() {
        if (sectionsBinding.scrollContent.isVisible) {
            sectionsBinding.scrollContent.smoothScrollTo(0, 0)
        }
    }
}