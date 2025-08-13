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
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.watchbook.R
import com.example.watchbook.domain.model.Movie
import com.example.watchbook.domain.model.MovieCategory
import com.example.watchbook.ui.components.FullScreenMovieCardManager
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import timber.log.Timber

@AndroidEntryPoint
class CategoryPageFragment : Fragment(R.layout.page_category) {

    private val viewModel: HomeViewModel by viewModels(ownerProducer = { requireParentFragment() })

    private lateinit var category: MovieCategory
    private lateinit var recyclerView: RecyclerView
    private lateinit var adapter: MovieListAdapter
    private lateinit var fullScreenManager: FullScreenMovieCardManager
    private var isDataCollectionStarted = false
    private var hasRestoredScroll = false
    private var pendingRestoreState: android.os.Parcelable? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val path = requireArguments().getString(ARG_CATEGORY_PATH)
        category = when (path) {
            MovieCategory.Popular::class.simpleName -> MovieCategory.Popular
            MovieCategory.NowPlaying::class.simpleName -> MovieCategory.NowPlaying
            MovieCategory.Upcoming::class.simpleName -> MovieCategory.Upcoming
            MovieCategory.TopRated::class.simpleName -> MovieCategory.TopRated
            else -> MovieCategory.Popular
        }
        Timber.d("Fragment created for category: ${category::class.simpleName}")
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        recyclerView = view.findViewById(R.id.categoryRecyclerView)

        // Create the full-screen manager using the Activity content root so it overlays the whole UI
        val activityRoot = requireActivity().findViewById<android.view.ViewGroup>(android.R.id.content)
        fullScreenManager = FullScreenMovieCardManager(requireContext(), activityRoot)

        val onMovieClick: (Movie) -> Unit = { movie ->
            saveCurrentScroll()
            val bundle = android.os.Bundle().apply { putInt("movieId", movie.id) }
            findNavController().navigate(R.id.action_home_to_detail, bundle)
        }
        // Deprecated toggle/isWatched callbacks are unused; full-screen interaction invokes explicit setMovieWatchState

        adapter = MovieListAdapter(
            onClick = onMovieClick,
            fullScreenManager = fullScreenManager,
            onWatchStateChanged = { movie, watchState ->
                // Forward to HomeViewModel for persistence and refresh
                viewModel.setMovieWatchState(movie, watchState)
            }
        )
        adapter.stateRestorationPolicy = RecyclerView.Adapter.StateRestorationPolicy.PREVENT_WHEN_EMPTY
        recyclerView.adapter = adapter

        // Ensure a LinearLayoutManager and try restoring scroll asap
        ensureLayoutManager()
        // Capture any previously saved LM state
        pendingRestoreState = viewModel.getSavedListLayoutManagerState(category)
        recyclerView.post { restoreSavedScrollIfNeeded() }

        // Re-apply restoration after first data load
        adapter.registerAdapterDataObserver(object : RecyclerView.AdapterDataObserver() {
            override fun onItemRangeInserted(positionStart: Int, itemCount: Int) {
                restoreSavedScrollIfNeeded()
            }
            override fun onChanged() {
                restoreSavedScrollIfNeeded()
            }
        })

        Timber.d("View created for category: ${category::class.simpleName}")

        // Start collecting data only when the fragment is properly attached
        // Use post to ensure the fragment is fully initialized
        view.post {
            if (isAdded && !isDetached && !isDataCollectionStarted) {
                Timber.d("Posting data collection start for category: ${category::class.simpleName}")
                startDataCollection()
            } else {
                Timber.d("Skipping data collection start for category: ${category::class.simpleName} - isAdded: $isAdded, isDetached: $isDetached, isDataCollectionStarted: $isDataCollectionStarted")
            }
        }
    }
    
    private fun startDataCollection() {
        if (!isAdded || isDetached) {
            Timber.w("Fragment not properly attached, skipping data collection")
            return
        }
        
        if (isDataCollectionStarted) {
            Timber.w("Data collection already started for category: ${category::class.simpleName}")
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
            Timber.d("Starting data collection for category: ${category::class.simpleName}")
            
            viewLifecycleOwner.lifecycle.repeatOnLifecycle(androidx.lifecycle.Lifecycle.State.STARTED) {
                try {
                    // Create a fresh collection each time to prevent conflicts
                    if (isAdded && !isDetached) {
                        // Use a fresh Flow each time to prevent collection conflicts
                        val moviesFlow = viewModel.getCachedMoviesForCategory(category)
                        
                         Timber.d("Starting to collect from Flow for category: ${category::class.simpleName}")
                        
                        moviesFlow.collectLatest { paging: androidx.paging.PagingData<Movie> ->
                            if (isAdded && !isDetached) {
                                try {
                                     Timber.d("Received paging data for category: ${category::class.simpleName}")
                                    adapter.submitData(paging)
                                    recyclerView.post { restoreSavedScrollIfNeeded() }
                                } catch (e: Exception) {
                                     Timber.e(e, "Error submitting data to adapter for category: ${category::class.simpleName}")
                                }
                            }
                        }
                    }
                } catch (e: Exception) {
                     Timber.e(e, "Error collecting movies for category: ${category::class.simpleName}")
                }
            }
        }
    }
    
    override fun onResume() {
        super.onResume()
        // Only start data collection if it hasn't been started and the fragment is properly attached
        // This is a fallback in case onViewCreated didn't trigger data collection
        if (isAdded && !isDetached && !isDataCollectionStarted && ::adapter.isInitialized) {
            Timber.d("Starting data collection from onResume for category: ${category::class.simpleName}")
            startDataCollection()
        }
        recyclerView.post { restoreSavedScrollIfNeeded() }
    }
    
    override fun onDestroyView() {
        super.onDestroyView()
        // Reset the data collection flag when fragment is destroyed
        saveCurrentScroll()
        isDataCollectionStarted = false
        if (this::fullScreenManager.isInitialized) {
            fullScreenManager.destroy()
        }
        Timber.d("Fragment destroyed for category: ${category::class.simpleName}, reset data collection flag")
    }
    
    override fun onDestroy() {
        super.onDestroy()
        // Ensure cleanup when fragment is completely destroyed
        isDataCollectionStarted = false
        Timber.d("Fragment completely destroyed for category: ${category::class.simpleName}")
    }

    companion object {
        private const val ARG_CATEGORY_PATH = "arg_category_path"

        fun newInstance(category: MovieCategory): CategoryPageFragment {
            return CategoryPageFragment().apply {
                arguments = bundleOf(ARG_CATEGORY_PATH to category::class.simpleName)
            }
        }
    }

    private fun ensureLayoutManager() {
        if (recyclerView.layoutManager !is LinearLayoutManager) {
            recyclerView.layoutManager = LinearLayoutManager(requireContext())
        }
    }

    private fun saveCurrentScroll() {
        val lm = recyclerView.layoutManager as? LinearLayoutManager ?: return
        val state = lm.onSaveInstanceState()
        viewModel.saveListLayoutManagerState(category, state)
        Timber.d("Saved list LM state for ${category::class.simpleName}")
    }

    private fun restoreSavedScrollIfNeeded() {
        if (hasRestoredScroll) return
        val lm = recyclerView.layoutManager as? LinearLayoutManager ?: return
        val state = pendingRestoreState ?: viewModel.getSavedListLayoutManagerState(category)
        if (state == null) {
            hasRestoredScroll = true
            return
        }
        // Only restore when we have content
        if (adapter.itemCount == 0) return
        lm.onRestoreInstanceState(state)
        Timber.d("Restored list LM state for ${category::class.simpleName}")
        hasRestoredScroll = true
    }
}






