package com.example.watchbook.ui.home

import android.os.Bundle
import android.view.View
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.GridLayoutManager
import com.example.watchbook.R
import com.example.watchbook.ui.common.LoadStateAdapter
import com.google.android.material.tabs.TabLayout
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import timber.log.Timber

@AndroidEntryPoint
class HomeFragment : Fragment(R.layout.fragment_home) {

    private val vm: HomeViewModel by viewModels()
    private lateinit var adapter: MovieStampAdapter

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        setupAdapter()
        setupRecyclerView(view)
        setupTabs(view)
        observeMovies()
    }

    override fun onResume() {
        super.onResume()
        // Don't refresh on resume - it causes stamps to disappear
        Timber.d("HomeFragment resumed")
    }

    private fun setupAdapter() {
        adapter = MovieStampAdapter(
            onClick = { movie ->
                // Navigate to detail screen with movie ID
                Timber.d("Navigating to detail for movie: ${movie.title} (ID: ${movie.id})")
                try {
                    val action = HomeFragmentDirections.actionHomeToDetail(movie.id)
                    findNavController().navigate(action)
                } catch (e: Exception) {
                    Timber.e(e, "Failed to navigate to detail screen")
                }
            },
            onToggleWatched = { movie ->
                // Toggle watched status with haptic feedback (handled in adapter)
                Timber.d("Toggling watched status for movie: ${movie.title}")
                vm.toggleWatchedStatus(movie)
            }
        )
    }

    private fun setupRecyclerView(view: View) {
        val recycler = view.findViewById<androidx.recyclerview.widget.RecyclerView>(R.id.recycler)
        
        // Create load state adapter for handling loading/error states
        val loadStateAdapter = LoadStateAdapter { adapter.retry() }
        
        // Combine the movie adapter with load state adapters
        val adapterWithLoadState = adapter.withLoadStateFooter(loadStateAdapter)
        
        // Set up GridLayoutManager
        val gridLayoutManager = GridLayoutManager(requireContext(), 4)
        
        // Configure the layout manager to handle load state items properly
        // Load state items should span the full width (all 4 columns)
        gridLayoutManager.spanSizeLookup = object : GridLayoutManager.SpanSizeLookup() {
            override fun getSpanSize(position: Int): Int {
                // Check if this position is a load state item
                return if (position >= adapter.itemCount && adapterWithLoadState.itemCount > adapter.itemCount) {
                    gridLayoutManager.spanCount // Full span for loading items
                } else {
                    1 // Single span for movie items
                }
            }
        }
        
        recycler.layoutManager = gridLayoutManager
        recycler.adapter = adapterWithLoadState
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

    private fun observeMovies() {
        // Collect PagingData from the movies flow
        viewLifecycleOwner.lifecycleScope.launch {
            vm.moviesFlow.collectLatest { pagingData ->
                Timber.d("Received new paging data")
                adapter.submitData(pagingData)
            }
        }
    }
}
