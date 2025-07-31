package com.example.watchbook.ui.home

import android.os.Bundle
import android.view.Menu
import android.view.MenuInflater
import android.view.MenuItem
import android.view.View
import android.widget.ImageView
import android.widget.PopupMenu
import androidx.core.view.MenuHost
import androidx.core.view.MenuProvider
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import com.example.watchbook.R
import com.example.watchbook.domain.model.Movie
import com.example.watchbook.ui.common.LoadStateAdapter
import com.google.android.material.floatingactionbutton.FloatingActionButton
import com.google.android.material.tabs.TabLayout
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import timber.log.Timber

@AndroidEntryPoint
class HomeFragment : Fragment(R.layout.fragment_home) {

    private val vm: HomeViewModel by viewModels()
    private lateinit var gridAdapter: MovieStampAdapter
    private lateinit var listAdapter: MovieListAdapter
    private lateinit var sectionsAdapter: MovieSectionAdapter
    
    // UI components
    private lateinit var profileIcon: ImageView
    private lateinit var fabSearch: FloatingActionButton
    private lateinit var fabStampbook: FloatingActionButton

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        setupMenu()
        setupAdapters()
        setupRecyclerViews(view)
        setupTabs(view)
        setupProfileIcon(view)
        setupBottomFabs(view)
        observeData()
        
        // Ensure correct initial view mode
        updateViewMode(vm.isGridView.value)
        Timber.d("Initial view mode set to: ${if (vm.isGridView.value) "Grid Sections" else "List"}")
        
        // Emergency debugging - let's add some test views to see if anything renders
        view.post {
            val sectionsRecycler = view.findViewById<androidx.recyclerview.widget.RecyclerView>(R.id.sectionsRecycler)
            val listRecycler = view.findViewById<androidx.recyclerview.widget.RecyclerView>(R.id.recycler)
            
            Timber.d("=== EMERGENCY LAYOUT DEBUG ===")
            Timber.d("sectionsRecycler found: ${sectionsRecycler != null}")
            sectionsRecycler?.let { 
                Timber.d("sectionsRecycler dimensions: ${it.width}x${it.height}")
                Timber.d("sectionsRecycler visibility: ${it.visibility} (0=VISIBLE, 4=INVISIBLE, 8=GONE)")
                Timber.d("sectionsRecycler adapter: ${it.adapter}")
                Timber.d("sectionsRecycler adapter itemCount: ${it.adapter?.itemCount}")
                Timber.d("sectionsRecycler childCount: ${it.childCount}")
            }
            
            Timber.d("listRecycler found: ${listRecycler != null}")
            listRecycler?.let { 
                Timber.d("listRecycler dimensions: ${it.width}x${it.height}")
                Timber.d("listRecycler visibility: ${it.visibility} (0=VISIBLE, 4=INVISIBLE, 8=GONE)")
                Timber.d("listRecycler adapter: ${it.adapter}")
                Timber.d("listRecycler adapter itemCount: ${it.adapter?.itemCount}")
            }
            
            Timber.d("Current view mode: ${if (vm.isGridView.value) "SECTIONS" else "LIST"}")
            Timber.d("=== END EMERGENCY DEBUG ===")
        }
    }

    override fun onResume() {
        super.onResume()
        // Don't refresh on resume - it causes stamps to disappear
        Timber.d("HomeFragment resumed")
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
            // Navigate to detail screen with movie ID
            Timber.d("Navigating to detail for movie: ${movie.title} (ID: ${movie.id})")
            try {
                val action = HomeFragmentDirections.actionHomeToDetail(movie.id)
                findNavController().navigate(action)
            } catch (e: Exception) {
                Timber.e(e, "Failed to navigate to detail screen")
            }
        }

        val toggleWatchedHandler = { movie: Movie ->
            // Toggle watched status with haptic feedback (handled in adapter)
            Timber.d("Toggling watched status for movie: ${movie.title}")
            vm.toggleWatchedStatus(movie)
        }

        val isWatchedChecker = { movieId: Int ->
            // Check if movie is watched from ViewModel
            vm.isMovieWatched(movieId)
        }

        gridAdapter = MovieStampAdapter(movieClickHandler, toggleWatchedHandler, isWatchedChecker)
        listAdapter = MovieListAdapter(movieClickHandler, toggleWatchedHandler, isWatchedChecker)
        sectionsAdapter = MovieSectionAdapter(movieClickHandler, toggleWatchedHandler, isWatchedChecker)
    }

    private fun setupRecyclerViews(view: View) {
        val sectionsRecycler = view.findViewById<androidx.recyclerview.widget.RecyclerView>(R.id.sectionsRecycler)
        
        // Set up sections recycler
        sectionsRecycler.adapter = sectionsAdapter
        
        // Don't set up the main recycler here - it will be configured in updateViewMode
        Timber.d("RecyclerViews set up - sections adapter attached")
    }

    private fun setupTabs(view: View) {
        val tabLayout = view.findViewById<TabLayout>(R.id.tabLayout)
        
        Timber.d("Setting up tabs - tabLayout found: ${tabLayout != null}")
        Timber.d("Categories count: ${vm.categories.size}")
        
        // Clear any existing tabs first
        tabLayout.removeAllTabs()
        
        // Add tabs for each category
        vm.categories.forEachIndexed { index, category ->
            val tab = tabLayout.newTab().setText(category.displayName)
            tabLayout.addTab(tab)
            Timber.d("Added tab $index: ${category.displayName}")
        }
        
        // Set initial tab selection (Popular is the default)
        val initialCategoryIndex = vm.categories.indexOfFirst { it == vm.selectedCategory.value }
        Timber.d("Initial category: ${vm.selectedCategory.value.displayName}, index: $initialCategoryIndex")
        
        if (initialCategoryIndex >= 0) {
            tabLayout.selectTab(tabLayout.getTabAt(initialCategoryIndex))
            Timber.d("Selected initial tab at index: $initialCategoryIndex")
        }
        
        // Handle tab selection
        tabLayout.addOnTabSelectedListener(object : TabLayout.OnTabSelectedListener {
            override fun onTabSelected(tab: TabLayout.Tab?) {
                tab?.let { selectedTab ->
                    Timber.d("Tab clicked at position: ${selectedTab.position}")
                    if (selectedTab.position < vm.categories.size) {
                        val selectedCategory = vm.categories[selectedTab.position]
                        Timber.d("Tab selected: ${selectedCategory.displayName} at position ${selectedTab.position}")
                        vm.selectCategory(selectedCategory)
                        
                        // Scroll to top when switching categories
                        scrollToTop()
                    } else {
                        Timber.e("Tab position ${selectedTab.position} is out of range for categories size ${vm.categories.size}")
                    }
                }
            }
            
            override fun onTabUnselected(tab: TabLayout.Tab?) {
                tab?.let { unselectedTab ->
                    Timber.d("Tab unselected: ${unselectedTab.text} at position ${unselectedTab.position}")
                }
            }
            
            override fun onTabReselected(tab: TabLayout.Tab?) {
                tab?.let { reselectedTab ->
                    Timber.d("Tab reselected: ${reselectedTab.text} at position ${reselectedTab.position}")
                }
            }
        })
        
        Timber.d("Tab setup complete - ${vm.categories.size} tabs added, tabLayout.tabCount: ${tabLayout.tabCount}")
    }

    private fun observeData() {
        // CRITICAL FIX: Combine both flows so data is submitted whenever EITHER view mode OR movies change
        viewLifecycleOwner.lifecycleScope.launch {
            kotlinx.coroutines.flow.combine(vm.isGridView, vm.moviesFlow) { isGridView, pagingData ->
                Pair(isGridView, pagingData)
            }.collectLatest { (isGridView, pagingData) ->
                // Update view mode first
                updateViewMode(isGridView)
                
                // Then submit data to the now-active adapter
                Timber.d("Combined flow: view mode = ${if (isGridView) "Sections" else "List"}, submitting paging data")
                
                try {
                    if (isGridView) {
                        // Grid/Sections mode - submit to grid adapter only
                        Timber.d("Submitting data to GRID adapter only")
                        gridAdapter.submitData(pagingData)
                    } else {
                        // List mode - submit to list adapter only  
                        Timber.d("Submitting data to LIST adapter only")
                        listAdapter.submitData(pagingData)
                    }
                    
                    Timber.d("Data submitted successfully to active adapter")
                    
                    // Log adapter states after a delay to see if data loaded
                    view?.postDelayed({
                        if (isGridView) {
                            Timber.d("POST-SUBMIT: gridAdapter itemCount: ${gridAdapter.itemCount}")
                        } else {
                            Timber.d("POST-SUBMIT: listAdapter itemCount: ${listAdapter.itemCount}")
                            if (listAdapter.itemCount == 0) {
                                Timber.e("CRITICAL: List mode active but listAdapter has no items!")
                                Timber.e("Current category: ${vm.selectedCategory.value.displayName}")
                            } else {
                                Timber.d("SUCCESS: List adapter has ${listAdapter.itemCount} items!")
                            }
                        }
                    }, 500)
                    
                } catch (e: Exception) {
                    Timber.e(e, "Failed to submit paging data")
                }
            }
        }
        
        // Observe sections for sections view
        viewLifecycleOwner.lifecycleScope.launch {
            vm.movieSections.collectLatest { sections ->
                Timber.d("Received ${sections.size} movie sections")
                sectionsAdapter.submitSections(sections)
            }
        }
        
        // CRITICAL FIX: Observe watched movie IDs to sync all adapters when status changes
        viewLifecycleOwner.lifecycleScope.launch {
            vm.watchedMovieIds.collectLatest { watchedIds ->
                Timber.d("Watched movie IDs changed: ${watchedIds.size} movies")
                
                // Notify all adapters to refresh their views when watched status changes
                try {
                    Timber.d("Refreshing all adapters due to watched status change")
                    
                    // Refresh grid adapter (for cross-section sync and list-to-grid sync)
                    gridAdapter.notifyDataSetChanged()
                    
                    // Refresh list adapter (for grid-to-list sync)  
                    listAdapter.notifyDataSetChanged()
                    
                    // Refresh sections adapter (for cross-section sync)
                    sectionsAdapter.notifyDataSetChanged()
                    
                    Timber.d("All adapters refreshed successfully")
                } catch (e: Exception) {
                    Timber.e(e, "Failed to refresh adapters after watched status change")
                }
            }
        }
    }
    
    private fun updateViewMode(isGridView: Boolean) {
        val recycler = view?.findViewById<androidx.recyclerview.widget.RecyclerView>(R.id.recycler)
        val sectionsRecycler = view?.findViewById<androidx.recyclerview.widget.RecyclerView>(R.id.sectionsRecycler)
        val tabLayout = view?.findViewById<TabLayout>(R.id.tabLayout)
        
        Timber.d("updateViewMode called with isGridView: $isGridView")
        Timber.d("Views found - recycler: ${recycler != null}, sectionsRecycler: ${sectionsRecycler != null}, tabLayout: ${tabLayout != null}")
        
        if (isGridView) {
            // Show sections view, hide tabs and list view
            sectionsRecycler?.isVisible = true
            recycler?.isVisible = false
            tabLayout?.isVisible = false
            
            Timber.d("Switched to sections view - sectionsRecycler visible: ${sectionsRecycler?.isVisible}")
            
        } else {
            // Show list view, show tabs, hide sections
            sectionsRecycler?.isVisible = false
            recycler?.isVisible = true
            tabLayout?.isVisible = true
            
            // Configure list view properly
            recycler?.let { rv ->
                Timber.d("Configuring list view...")
                
                // Set layout manager
                rv.layoutManager = androidx.recyclerview.widget.LinearLayoutManager(requireContext())
                
                // Set adapter with load state footer
                val adapterWithLoadState = listAdapter.withLoadStateFooter(LoadStateAdapter { listAdapter.retry() })
                rv.adapter = adapterWithLoadState
                
                Timber.d("List adapter configured - adapter set: ${rv.adapter != null}")
                
                Timber.d("List adapter configured for list view")

            }
            
            Timber.d("Switched to list view - recycler visible: ${recycler?.isVisible}, tabLayout visible: ${tabLayout?.isVisible}")
        }
        
        // Force layout update
        view?.requestLayout()
    }
    
    private fun setupProfileIcon(view: View) {
        profileIcon = view.findViewById(R.id.profile_icon)
        
        profileIcon.setOnClickListener {
            showProfileMenu()
        }
    }
    
    private fun showProfileMenu() {
        val popup = PopupMenu(requireContext(), profileIcon)
        popup.menuInflater.inflate(R.menu.profile_menu, popup.menu)
        
        popup.setOnMenuItemClickListener { menuItem ->
            when (menuItem.itemId) {
                R.id.action_profile -> {
                    findNavController().navigate(R.id.action_home_to_profile)
                    Timber.d("Navigating to profile")
                    true
                }
                R.id.action_toggle_view -> {
                    vm.toggleViewMode()
                    Timber.d("View mode toggled")
                    true
                }
                else -> false
            }
        }
        
        popup.show()
    }
    
    private fun setupBottomFabs(view: View) {
        fabSearch = view.findViewById(R.id.fab_search)
        fabStampbook = view.findViewById(R.id.fab_stampbook)
        
        fabSearch.setOnClickListener {
            findNavController().navigate(R.id.action_home_to_search)
            Timber.d("Navigating to search")
        }
        
        fabStampbook.setOnClickListener {
            findNavController().navigate(R.id.action_home_to_stampbook)
            Timber.d("Navigating to stampbook")
        }
    }
    
    /** Scroll both RecyclerViews to top when switching categories */
    private fun scrollToTop() {
        view?.let { currentView ->
            val recycler = currentView.findViewById<androidx.recyclerview.widget.RecyclerView>(R.id.recycler)
            val sectionsRecycler = currentView.findViewById<androidx.recyclerview.widget.RecyclerView>(R.id.sectionsRecycler)
            
            // Scroll list view to top if visible
            if (recycler?.isVisible == true) {
                recycler.scrollToPosition(0)
                Timber.d("Scrolled list view to top")
            }
            
            // Scroll sections view to top if visible
            if (sectionsRecycler?.isVisible == true) {
                sectionsRecycler.scrollToPosition(0)
                Timber.d("Scrolled sections view to top")
            }
        }
    }
}
