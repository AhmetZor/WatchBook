package com.example.watchbook.ui.stampbook

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.GridLayoutManager
import com.example.watchbook.data.local.entity.WatchState
import com.example.watchbook.databinding.FragmentWatchStateCollectionBinding
import com.example.watchbook.ui.stampbook.StampGridAdapter
import com.example.watchbook.ui.home.HomeViewModel
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import timber.log.Timber

class WatchStateCollectionFragment : Fragment() {

    private var _binding: FragmentWatchStateCollectionBinding? = null
    private val binding get() = _binding!!
    
    private val homeViewModel: HomeViewModel by activityViewModels()
    private lateinit var movieAdapter: StampGridAdapter
    private var watchState: WatchState = WatchState.NONE

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        arguments?.let {
            watchState = it.getSerializable(ARG_WATCH_STATE) as? WatchState ?: WatchState.NONE
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentWatchStateCollectionBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        
        setupRecyclerView()
        observeMovies()
        observeWatchStateChanges()
    }
    
    private fun setupRecyclerView() {
        movieAdapter = StampGridAdapter(
            onMovieClick = { movie ->
                // Navigate to movie details
                Timber.d("Movie clicked: ${movie.title}")
            },
            onWatchStateChanged = { movie, newWatchState ->
                homeViewModel.setMovieWatchState(movie, newWatchState)
            }
        )
        
        binding.recyclerView.apply {
            adapter = movieAdapter
            layoutManager = GridLayoutManager(context, 3)
            setHasFixedSize(true)
        }
    }
    
    private fun observeMovies() {
        viewLifecycleOwner.lifecycleScope.launch {
            homeViewModel.getMoviesByWatchState(watchState).collectLatest { movies ->
                Timber.d("WatchStateCollectionFragment: Initial load for watch state: $watchState, received ${movies.size} movies")
                
                // Apply the same validation logic as refreshMovies
                val validatedMovies = movies.filter { movie ->
                    val isValid = movie.watchState == watchState
                    if (!isValid) {
                        Timber.w("WatchStateCollectionFragment: Movie ${movie.title} has wrong watch state: ${movie.watchState}, expected: $watchState")
                    }
                    isValid
                }
                
                Timber.d("WatchStateCollectionFragment: After validation: ${validatedMovies.size} valid movies out of ${movies.size} total")
                
                if (validatedMovies.isEmpty()) {
                    binding.emptyState.visibility = View.VISIBLE
                    binding.recyclerView.visibility = View.GONE
                    Timber.d("WatchStateCollectionFragment: No valid movies found, showing empty state")
                } else {
                    binding.emptyState.visibility = View.GONE
                    binding.recyclerView.visibility = View.VISIBLE
                    
                    // Use the safer refresh method to ensure stamps are properly updated
                    movieAdapter.safeRefreshList(validatedMovies)
                    Timber.d("WatchStateCollectionFragment: Initial load completed with ${validatedMovies.size} movies")
                }
                Timber.d("WatchStateCollectionFragment: Initial load for $watchState, found ${validatedMovies.size} valid movies out of ${movies.size} total")
            }
        }
    }
    
    /**
     * Observe changes in watch states to refresh the movie list
     * This ensures that when a movie's watch state is updated in the grid view,
     * the list view automatically refreshes to show the correct stamps
     */
    private fun observeWatchStateChanges() {
        viewLifecycleOwner.lifecycleScope.launch {
            homeViewModel.allMarkedMovieIds.collectLatest { allMarkedIds ->
                Timber.d("WatchStateCollectionFragment: Watch states changed, refreshing movies for $watchState")
                
                // Check if any movies in the current list no longer belong to this watch state
                val currentMovies = movieAdapter.currentList
                val moviesToRemove = currentMovies.filter { movie ->
                    !allMarkedIds.contains(movie.id) || movie.watchState != watchState
                }
                
                if (moviesToRemove.isNotEmpty()) {
                    Timber.d("WatchStateCollectionFragment: Found ${moviesToRemove.size} movies to remove from $watchState collection")
                    moviesToRemove.forEach { movie ->
                        Timber.d("WatchStateCollectionFragment: Removing ${movie.title} (${movie.watchState}) from $watchState collection")
                    }
                }
                
                // Trigger a refresh of the current watch state collection
                // This will ensure the list view shows updated stamps
                refreshMovies()
            }
        }
    }
    
    /**
     * Refresh the movie list for the current watch state
     * This method is called when watch states change to ensure data consistency
     */
    private fun refreshMovies() {
        viewLifecycleOwner.lifecycleScope.launch {
            try {
                Timber.d("WatchStateCollectionFragment: Starting refresh for watch state: $watchState")
                val movies = homeViewModel.getMoviesByWatchState(watchState).first()
                Timber.d("WatchStateCollectionFragment: Retrieved ${movies.size} movies from repository")
                
                // Additional validation: ensure all movies in the list have the correct watch state
                val validatedMovies = movies.filter { movie ->
                    val isValid = movie.watchState == watchState
                    if (!isValid) {
                        Timber.w("WatchStateCollectionFragment: Movie ${movie.title} has wrong watch state: ${movie.watchState}, expected: $watchState")
                    }
                    isValid
                }
                
                Timber.d("WatchStateCollectionFragment: After validation: ${validatedMovies.size} valid movies out of ${movies.size} total")
                
                if (validatedMovies.isEmpty()) {
                    binding.emptyState.visibility = View.VISIBLE
                    binding.recyclerView.visibility = View.GONE
                    Timber.d("WatchStateCollectionFragment: No valid movies found, showing empty state")
                } else {
                    binding.emptyState.visibility = View.GONE
                    binding.recyclerView.visibility = View.VISIBLE
                    
                    // Use the safer refresh method to ensure stamps are properly updated
                    movieAdapter.safeRefreshList(validatedMovies)
                    Timber.d("WatchStateCollectionFragment: Refreshed adapter with ${validatedMovies.size} movies")
                }
                Timber.d("WatchStateCollectionFragment: Refreshed movies for $watchState, found ${validatedMovies.size} valid movies out of ${movies.size} total")
            } catch (e: Exception) {
                Timber.e(e, "Failed to refresh movies for watch state: $watchState")
            }
        }
    }
    
    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
    
    companion object {
        private const val ARG_WATCH_STATE = "watch_state"
        
        fun newInstance(watchState: WatchState): WatchStateCollectionFragment {
            return WatchStateCollectionFragment().apply {
                arguments = Bundle().apply {
                    putSerializable(ARG_WATCH_STATE, watchState)
                }
            }
        }
    }
}
