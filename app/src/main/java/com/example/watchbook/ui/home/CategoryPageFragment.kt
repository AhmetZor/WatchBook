package com.example.watchbook.ui.home

import android.os.Bundle
import android.view.View
import androidx.core.os.bundleOf
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.RecyclerView
import com.example.watchbook.R
import com.example.watchbook.domain.model.Movie
import com.example.watchbook.domain.model.MovieCategory
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import timber.log.Timber
import androidx.paging.PagingData

@AndroidEntryPoint
class CategoryPageFragment : Fragment(R.layout.page_category) {

    private val viewModel: HomeViewModel by viewModels(ownerProducer = { requireParentFragment() })

    private lateinit var category: MovieCategory
    private lateinit var recyclerView: RecyclerView
    private lateinit var adapter: MovieListAdapter
    private var isDataCollectionStarted = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val path = requireArguments().getString(ARG_CATEGORY_PATH) ?: MovieCategory.Popular.path
        category = MovieCategory.fromPath(path)
        Timber.d("Fragment created for category: ${category.displayName}")
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        recyclerView = view.findViewById(R.id.categoryRecyclerView)

        val onMovieClick: (Movie) -> Unit = { movie ->
            val action = HomeFragmentDirections.actionHomeToDetail(movie.id)
            findNavController().navigate(action)
        }
        val onToggleWatched: (Movie) -> Unit = { movie ->
            viewModel.toggleWatchedStatus(movie)
        }
        val isWatched: (Int) -> Boolean = { id -> viewModel.isMovieWatched(id) }

        adapter = MovieListAdapter(onMovieClick)
        recyclerView.adapter = adapter

        Timber.d("View created for category: ${category.displayName}")

        // Start collecting data only when the fragment is properly attached
        // Use post to ensure the fragment is fully initialized
        view?.post {
            if (isAdded && !isDetached && !isDataCollectionStarted) {
                Timber.d("Posting data collection start for category: ${category.displayName}")
                startDataCollection()
            } else {
                Timber.d("Skipping data collection start for category: ${category.displayName} - isAdded: $isAdded, isDetached: $isDetached, isDataCollectionStarted: $isDataCollectionStarted")
            }
        }
    }
    
    private fun startDataCollection() {
        if (!isAdded || isDetached) {
            Timber.w("Fragment not properly attached, skipping data collection")
            return
        }
        
        if (isDataCollectionStarted) {
            Timber.w("Data collection already started for category: ${category.displayName}")
            return
        }
        
        // Add a small delay to prevent all fragments from starting data collection simultaneously
        viewLifecycleOwner.lifecycleScope.launch {
            kotlinx.coroutines.delay(100) // Small delay to stagger fragment initialization
            
            if (!isAdded || isDetached) {
                Timber.w("Fragment detached during delay, skipping data collection")
                return@launch
            }
            
            isDataCollectionStarted = true
            Timber.d("Starting data collection for category: ${category.displayName}")
            
            viewLifecycleOwner.lifecycle.repeatOnLifecycle(androidx.lifecycle.Lifecycle.State.STARTED) {
                try {
                    // Create a fresh collection each time to prevent conflicts
                    if (isAdded && !isDetached) {
                        // Use a fresh Flow each time to prevent collection conflicts
                        val moviesFlow = viewModel.getCachedMoviesForCategory(category)
                        
                        Timber.d("Starting to collect from Flow for category: ${category.displayName}")
                        
                        moviesFlow.collectLatest { paging: androidx.paging.PagingData<Movie> ->
                            if (isAdded && !isDetached) {
                                try {
                                    Timber.d("Received paging data for category: ${category.displayName}")
                                    adapter.submitData(paging)
                                } catch (e: Exception) {
                                    Timber.e(e, "Error submitting data to adapter for category: ${category.displayName}")
                                }
                            }
                        }
                    }
                } catch (e: Exception) {
                    Timber.e(e, "Error collecting movies for category: ${category.displayName}")
                }
            }
        }
    }
    
    override fun onResume() {
        super.onResume()
        // Only start data collection if it hasn't been started and the fragment is properly attached
        // This is a fallback in case onViewCreated didn't trigger data collection
        if (isAdded && !isDetached && !isDataCollectionStarted && ::adapter.isInitialized) {
            Timber.d("Starting data collection from onResume for category: ${category.displayName}")
            startDataCollection()
        }
    }
    
    override fun onDestroyView() {
        super.onDestroyView()
        // Reset the data collection flag when fragment is destroyed
        isDataCollectionStarted = false
        Timber.d("Fragment destroyed for category: ${category.displayName}, reset data collection flag")
    }
    
    override fun onDestroy() {
        super.onDestroy()
        // Ensure cleanup when fragment is completely destroyed
        isDataCollectionStarted = false
        Timber.d("Fragment completely destroyed for category: ${category.displayName}")
    }

    companion object {
        private const val ARG_CATEGORY_PATH = "arg_category_path"

        fun newInstance(category: MovieCategory): CategoryPageFragment {
            return CategoryPageFragment().apply {
                arguments = bundleOf(ARG_CATEGORY_PATH to category.path)
            }
        }
    }
}






