package com.example.watchbook.ui.home

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import androidx.activity.OnBackPressedCallback
import androidx.viewpager2.widget.ViewPager2
import com.example.watchbook.R
import com.example.watchbook.MainActivity
import com.example.watchbook.databinding.FragmentHomeBinding
import com.example.watchbook.databinding.FragmentHomeSectionsBinding
import com.example.watchbook.domain.model.Movie
import com.example.watchbook.domain.model.MovieCategory
import com.google.android.material.tabs.TabLayout
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import androidx.lifecycle.repeatOnLifecycle
import timber.log.Timber
import androidx.core.widget.NestedScrollView
import androidx.core.view.doOnLayout
import kotlin.math.roundToInt
import kotlin.math.abs
import com.example.watchbook.ui.components.FullScreenMovieCardManager
import com.example.watchbook.utils.NetworkMonitor
import com.google.android.material.snackbar.Snackbar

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
    @javax.inject.Inject lateinit var networkMonitor: NetworkMonitor
    private var wasOffline = false
    private var offlineSnackbar: Snackbar? = null
    
    // FAB menu state
    private var isFabMenuOpen = false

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

        // Ensure list pages are padded below the TabLayout when in list mode
        binding.root.post { applyListTopInsetForListMode() }

        // Configure shared toolbar: title and navigation as menu
            (requireActivity() as? androidx.appcompat.app.AppCompatActivity)?.supportActionBar?.apply {
            title = getString(R.string.title_explore)
            setDisplayHomeAsUpEnabled(false)
        }
        val toolbar = (requireActivity() as MainActivity).getToolbar()
        toolbar.navigationIcon = androidx.appcompat.content.res.AppCompatResources.getDrawable(requireContext(), R.drawable.ic_menu)
        toolbar.setNavigationOnClickListener { toggleFabMenu() }
        setupBackNavigation()
        observeData()

        // Observe connectivity and show feedback + refresh on regain
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.lifecycle.repeatOnLifecycle(androidx.lifecycle.Lifecycle.State.STARTED) {
                launch {
                    networkMonitor.isOnline.collectLatest { online ->
                        if (!online) {
                            if (!wasOffline) {
                                wasOffline = true
                                offlineSnackbar = Snackbar
                                    .make(binding.root, getString(R.string.no_internet), Snackbar.LENGTH_INDEFINITE)
                                    .setAction(R.string.retry) { vm.refreshSections() }
                                offlineSnackbar?.show()
                            }
                        } else if (wasOffline) {
                            wasOffline = false
                            offlineSnackbar?.dismiss()
                            offlineSnackbar = null
                            Snackbar.make(binding.root, getString(R.string.back_online), Snackbar.LENGTH_SHORT).show()
                            vm.refreshSections()
                        }
                    }
                }
            }
        }
        
        Timber.d("Initial view mode will be set by observer: ${if (vm.isGridView.value) "Sections" else "List"}")

        // Ensure the expanding menu is positioned just under the toolbar once layout is ready
        binding.root.doOnLayout { updateFabMenuPosition() }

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
        offlineSnackbar?.dismiss()
        offlineSnackbar = null
        
        // Ensure any ongoing FAB menu animations are cancelled to avoid callbacks after view is destroyed
        _binding?.fabMenuSettings?.animate()?.cancel()
        _binding?.fabMenuToggle?.animate()?.cancel()
        _binding?.fabMenuSettings?.clearAnimation()
        _binding?.fabMenuToggle?.clearAnimation()
        isFabMenuOpen = false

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
            val bundle = Bundle().apply { putInt("movieId", movie.id) }
            findNavController().navigate(R.id.action_home_to_detail, bundle)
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
                    vm.watchedMovieIds.value.contains(id) -> com.example.watchbook.domain.model.WatchState.WATCHED
                    vm.willWatchMovieIds.value.contains(id) -> com.example.watchbook.domain.model.WatchState.WILL_WATCH
                    vm.notInterestedMovieIds.value.contains(id) -> com.example.watchbook.domain.model.WatchState.NOT_INTERESTED
                    vm.favouriteMovieIds.value.contains(id) -> com.example.watchbook.domain.model.WatchState.FAVOURITE
                    else -> com.example.watchbook.domain.model.WatchState.NONE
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
            { category: MovieCategory -> vm.getSectionHorizontalScroll(category) }
        )
        // Removed legacy list adapter hookup to avoid hidden unused work
    }

    private fun setupTabs() {
        with(binding.tabLayout) {
            removeAllTabs()
            vm.categories.forEach { category ->
                addTab(newTab().setText(getString(MovieCategoryUi.labelRes(category))))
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

            // After TabLayout is measured, apply top padding to list pages so content starts below tabs
            viewTreeObserver.addOnGlobalLayoutListener(object : android.view.ViewTreeObserver.OnGlobalLayoutListener {
                override fun onGlobalLayout() {
                    // If view is destroyed, remove listener and exit to avoid accessing null binding
                    if (_binding == null) {
                        viewTreeObserver.removeOnGlobalLayoutListener(this)
                        return
                    }
                    applyListTopInsetForListMode()
                    if (height > 0) {
                        viewTreeObserver.removeOnGlobalLayoutListener(this)
                    }
                }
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
                launch {
                    vm.willWatchMovieIds.collectLatest { ids ->
                        Timber.d("WillWatch movie IDs updated: ${ids.size} movies")
                        if (vm.isGridView.value) {
                            sectionsAdapter.refreshAllHorizontalAdapters()
                        }
                    }
                }
                launch {
                    vm.notInterestedMovieIds.collectLatest { ids ->
                        Timber.d("NotInterested movie IDs updated: ${ids.size} movies")
                        if (vm.isGridView.value) {
                            sectionsAdapter.refreshAllHorizontalAdapters()
                        }
                    }
                }
                launch {
                    vm.favouriteMovieIds.collectLatest { ids ->
                        Timber.d("Favourite movie IDs updated: ${ids.size} movies")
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
            val b = _binding ?: return
            // Update visibility
            b.sectionsLayout.root.isVisible = isGridView
            b.categoriesViewPager.isVisible = !isGridView
            b.tabLayout.isVisible = !isGridView
            
            // Only request layout if the view is properly attached
            if (isAdded && !isDetached) {
                view?.requestLayout()
            }
            
            // Synchronize watched states when switching views
            syncWatchedStatesOnViewSwitch(isGridView)
            // If the menu is open while switching modes, reposition under the now-visible header (e.g., TabLayout)
            if (isFabMenuOpen) {
                b.root.post { updateFabMenuPosition() }
            }
            // Ensure list pages have proper top inset when switching modes
            b.root.post { applyListTopInsetForListMode() }
            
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
        // Close the FAB menu immediately to prevent animation end-callbacks after navigation
        closeFabMenuImmediate()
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
            val innerRv = child.findViewById<androidx.recyclerview.widget.RecyclerView>(R.id.moviesRecycler)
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
        @Suppress("UNCHECKED_CAST")
        val provider = outerRv.getTag(tagKey) as? (MovieCategory) -> Pair<Int, Int>
        for (i in 0 until outerRv.childCount) {
            val child = outerRv.getChildAt(i) ?: continue
            val adapterPos = outerRv.getChildAdapterPosition(child)
            if (adapterPos == androidx.recyclerview.widget.RecyclerView.NO_POSITION) continue
            val section = sectionsAdapter.currentList.getOrNull(adapterPos) ?: continue
            val innerRv = child.findViewById<androidx.recyclerview.widget.RecyclerView>(R.id.moviesRecycler)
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
        // FAB menu items (entire block clickable)
        binding.fabMenuSettings.setOnClickListener {
            val action = HomeFragmentDirections.actionHomeToSettings()
            findNavController().navigate(action)
            closeFabMenu()
        }
        
        binding.fabMenuToggle.setOnClickListener {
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
		
		// Make visible and animate in
		val settingsButton = _binding?.fabMenuSettings ?: return
		val toggleButton = _binding?.fabMenuToggle ?: return
		settingsButton.visibility = View.VISIBLE
		toggleButton.visibility = View.VISIBLE
		settingsButton.alpha = 0f
		toggleButton.alpha = 0f
		settingsButton.scaleX = 0.95f
		settingsButton.scaleY = 0.95f
		toggleButton.scaleX = 0.95f
		toggleButton.scaleY = 0.95f
        // Position the menu just below the toolbar now that views are visible and measured
		_settingsBindingOrNull()?.root?.post { updateFabMenuPosition() }
        
        // Main button rotation removed; toolbar nav icon is static
        
		// Animate first menu item
		settingsButton.animate()
            .alpha(1f)
            .scaleX(1f)
            .scaleY(1f)
            .setDuration(300)
            .setInterpolator(android.view.animation.OvershootInterpolator())
            .start()
        
        // Animate second menu item with slight delay for staggered effect
		toggleButton.postDelayed({
			toggleButton.animate()
                .alpha(1f)
                .scaleX(1f)
                .scaleY(1f)
                .setDuration(300)
                .setInterpolator(android.view.animation.OvershootInterpolator())
                .start()
        }, 30)
    }
    
    private fun closeFabMenu() {
        isFabMenuOpen = false
        
        // Main button rotation removed
        
        // Animate menu items out
		val settingsButton = _binding?.fabMenuSettings ?: return
		val toggleButton = _binding?.fabMenuToggle ?: return
		settingsButton.animate()
            .alpha(0f)
            .scaleX(0f)
            .scaleY(0f)
            .setDuration(200)
            .setInterpolator(android.view.animation.AccelerateInterpolator())
            .withEndAction {
				settingsButton.visibility = View.GONE
            }
            .start()
		
		toggleButton.animate()
            .alpha(0f)
            .scaleX(0f)
            .scaleY(0f)
            .setDuration(200)
            .setInterpolator(android.view.animation.AccelerateInterpolator())
            .withEndAction {
				toggleButton.visibility = View.GONE
            }
            .start()
    }

	/** Immediately hides the FAB menu without animations. Safe to call during lifecycle transitions. */
	private fun closeFabMenuImmediate() {
		isFabMenuOpen = false
		val b = _binding ?: return
		b.fabMenuSettings.animate().cancel()
		b.fabMenuToggle.animate().cancel()
		b.fabMenuSettings.clearAnimation()
		b.fabMenuToggle.clearAnimation()
		b.fabMenuSettings.visibility = View.GONE
		b.fabMenuToggle.visibility = View.GONE
	}

	private fun updateFabMenuPosition() {
		val b = _binding ?: return
		try {
			val toolbar = (requireActivity() as MainActivity).getToolbar()
			val toolbarLoc = IntArray(2)
			val rootLoc = IntArray(2)
			toolbar.getLocationOnScreen(toolbarLoc)
			b.root.getLocationOnScreen(rootLoc)
			// Start below toolbar; if TabLayout is visible (list view), add its height so the menu sits below it
			val tabExtra = if (b.tabLayout.isVisible) {
				val h = b.tabLayout.height
				if (h > 0) h else dp(48)
			} else 0
			val baseY = (toolbarLoc[1] + toolbar.height + tabExtra - rootLoc[1] + dp(4)).toFloat()

			// Determine measured height (fallback if not laid out yet)
			val firstBtnHeight = if (b.fabMenuSettings.height > 0) b.fabMenuSettings.height else dp(48)

			// Compute X so the left edge of the buttons aligns with the nav icon's start
			val navStartX = (toolbarLoc[0] - rootLoc[0] + toolbar.paddingStart)
			val baseX = (navStartX + dp(16)).toFloat() // align with nav icon graphic inset

			val secondY = baseY + firstBtnHeight + dp(8) // tight 8dp gap

			b.fabMenuSettings.translationY = baseY
			b.fabMenuToggle.translationY = secondY
			b.fabMenuSettings.translationX = baseX
			b.fabMenuToggle.translationX = baseX

			// If measurements were not ready, try again on next frame
			if (b.fabMenuSettings.width == 0 || b.fabMenuSettings.height == 0) {
				b.root.post { updateFabMenuPosition() }
			}
		} catch (e: Exception) {
			Timber.w(e, "Failed to position FAB menu; using default margins")
		}
	}

	private fun _settingsBindingOrNull(): FragmentHomeBinding? = _binding

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).roundToInt()
    
    private fun setupScrollListener() {
        // Keep a stable toolbar background to prevent flicker during navigation
        val toolbar = (requireActivity() as MainActivity).getToolbar()
        val surface = com.google.android.material.color.MaterialColors.getColor(toolbar, com.google.android.material.R.attr.colorSurface)
        toolbar.setBackgroundColor(surface)
        sectionsBinding.scrollContent.setOnScrollChangeListener(null as NestedScrollView.OnScrollChangeListener?)
    }
    
    private fun setupCategoryPager() {
        categoryPagerAdapter = CategoryPagerFragmentAdapter(this, vm.categories)
        binding.categoriesViewPager.adapter = categoryPagerAdapter
        
        // Set ViewPager2 to retain fragments to prevent recreation
        // Use a smaller offscreen limit to prevent all fragments from being created at once
        binding.categoriesViewPager.offscreenPageLimit = 1
        
        // Add page change callback to sync with tabs
        binding.categoriesViewPager.registerOnPageChangeCallback(object : ViewPager2.OnPageChangeCallback() {
            override fun onPageSelected(position: Int) {
                super.onPageSelected(position)
                val category = vm.categories[position]
                vm.selectCategory(category)
                
                // Update tab selection and ensure label is correct
                binding.tabLayout.getTabAt(position)?.text = getString(MovieCategoryUi.labelRes(category))
                binding.tabLayout.selectTab(binding.tabLayout.getTabAt(position))
                
                // Scroll state saving handled per fragment/page
                
                Timber.d("ViewPager page changed to: ${category::class.simpleName}, position: $position")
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

    /** Applies a dynamic top padding to the list ViewPager so its content starts below the TabLayout. */
    private fun applyListTopInsetForListMode() {
        val b = _binding ?: return
        val isListMode = !vm.isGridView.value
        val tabsVisible = b.tabLayout.isVisible
        val topPadding = if (isListMode && tabsVisible) {
            val measured = b.tabLayout.height
            if (measured > 0) measured else dp(48)
        } else 0
        if (b.categoriesViewPager.paddingTop != topPadding) {
            b.categoriesViewPager.setPadding(
                b.categoriesViewPager.paddingLeft,
                topPadding,
                b.categoriesViewPager.paddingRight,
                b.categoriesViewPager.paddingBottom
            )
        }
    }
}