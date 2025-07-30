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
import androidx.recyclerview.widget.GridLayoutManager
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
        val recycler = view.findViewById<androidx.recyclerview.widget.RecyclerView>(R.id.recycler)
        val sectionsRecycler = view.findViewById<androidx.recyclerview.widget.RecyclerView>(R.id.sectionsRecycler)
        
        // Set up grid/list view recycler
        val loadStateAdapter = LoadStateAdapter { gridAdapter.retry() }
        val adapterWithLoadState = gridAdapter.withLoadStateFooter(loadStateAdapter)
        
        val gridLayoutManager = GridLayoutManager(requireContext(), 3)
        gridLayoutManager.spanSizeLookup = object : GridLayoutManager.SpanSizeLookup() {
            override fun getSpanSize(position: Int): Int {
                return if (position >= gridAdapter.itemCount && adapterWithLoadState.itemCount > gridAdapter.itemCount) {
                    gridLayoutManager.spanCount // Full span for loading items
                } else {
                    1 // Single span for movie items
                }
            }
        }
        
        recycler.layoutManager = gridLayoutManager
        recycler.adapter = adapterWithLoadState
        
        // Set up sections recycler
        sectionsRecycler.adapter = sectionsAdapter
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
        // Observe view mode changes
        viewLifecycleOwner.lifecycleScope.launch {
            vm.isGridView.collectLatest { isGridView ->
                updateViewMode(isGridView)
            }
        }
        
        // Observe movies for list/grid view
        viewLifecycleOwner.lifecycleScope.launch {
            vm.moviesFlow.collectLatest { pagingData ->
                Timber.d("Received new paging data")
                gridAdapter.submitData(pagingData)
                listAdapter.submitData(pagingData)
            }
        }
        
        // Observe sections for sections view
        viewLifecycleOwner.lifecycleScope.launch {
            vm.movieSections.collectLatest { sections ->
                Timber.d("Received ${sections.size} movie sections")
                sectionsAdapter.submitSections(sections)
            }
        }
    }
    
    private fun updateViewMode(isGridView: Boolean) {
        val recycler = view?.findViewById<androidx.recyclerview.widget.RecyclerView>(R.id.recycler)
        val sectionsRecycler = view?.findViewById<androidx.recyclerview.widget.RecyclerView>(R.id.sectionsRecycler)
        val tabLayout = view?.findViewById<TabLayout>(R.id.tabLayout)
        
        if (isGridView) {
            // Show sections view, hide tabs and list/grid view
            sectionsRecycler?.isVisible = true
            recycler?.isVisible = false
            tabLayout?.isVisible = false
            Timber.d("Switched to sections view")
        } else {
            // Show list/grid view, show tabs, hide sections
            sectionsRecycler?.isVisible = false
            recycler?.isVisible = true
            tabLayout?.isVisible = true
            // Switch to list adapter when in list mode
            recycler?.adapter = listAdapter.withLoadStateFooter(LoadStateAdapter { listAdapter.retry() })
            Timber.d("Switched to list view")
        }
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
}
