package com.example.watchbook.ui.stampbook

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.GridLayoutManager
import androidx.core.view.MenuHost
import androidx.core.view.MenuProvider
import android.view.Menu
import android.view.MenuInflater
import android.view.MenuItem
import androidx.lifecycle.Lifecycle
import com.example.watchbook.domain.model.WatchState
import com.example.watchbook.databinding.FragmentWatchStateCollectionBinding
import com.example.watchbook.ui.home.HomeViewModel
import androidx.navigation.fragment.findNavController
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import timber.log.Timber
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class WatchStateCollectionFragment : Fragment() {

    private var _binding: FragmentWatchStateCollectionBinding? = null
    private val binding get() = _binding!!
    
    private val homeViewModel: HomeViewModel by activityViewModels()
    private lateinit var movieAdapter: StampGridAdapter
    private var watchState: WatchState = WatchState.NONE
    private val selectedIds = linkedSetOf<Int>()
    // Bottom action bar removed; use top app bar actions when selection is active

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
        setupMenu()
    }
    
    private fun setupRecyclerView() {
        movieAdapter = StampGridAdapter(
            onMovieClick = { movie ->
                Timber.d("Movie clicked: ${movie.title}")
                try {
                    // Open detail from WatchBook grid
                    val bundle = android.os.Bundle().apply { putInt("movieId", movie.id) }
                    // Navigate directly to destination to work from nested fragments as well
                    findNavController().navigate(com.example.watchbook.R.id.detailFragment, bundle)
                } catch (e: Exception) {
                    Timber.e(e, "Navigation error from WatchStateCollectionFragment")
                }
            },
            onWatchStateChanged = { movie, newWatchState ->
                homeViewModel.setMovieWatchState(movie, newWatchState)
            },
            onItemLongPress = { movie ->
                if (selectedIds.isEmpty()) {
                    toggleSelection(movie.id)
                }
            },
            onItemToggleSelection = { movie ->
                if (selectedIds.isNotEmpty()) {
                    toggleSelection(movie.id)
                } else {
                    Timber.d("No selection mode active; normal click handled above")
                }
            },
            isItemSelected = { id -> selectedIds.contains(id) }
        )
        
        binding.recyclerView.apply {
            adapter = movieAdapter
            val orientation = resources.configuration.orientation
            val span = if (orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE) 5 else 3
            layoutManager = GridLayoutManager(context, span)
            setHasFixedSize(true)
        }
    }

    private fun setupMenu() {
        val menuHost: MenuHost = requireActivity()
        menuHost.addMenuProvider(object : MenuProvider {
            override fun onCreateMenu(menu: Menu, menuInflater: MenuInflater) {
                menu.clear()
                menuInflater.inflate(com.example.watchbook.R.menu.menu_watch_state_collection, menu)
                val hasSelection = selectedIds.isNotEmpty()
                val deleteItem = menu.findItem(com.example.watchbook.R.id.action_delete_selected)
                val watchedItem = menu.findItem(com.example.watchbook.R.id.action_mark_watched)
                val favouriteItem = menu.findItem(com.example.watchbook.R.id.action_mark_favourite)
                deleteItem?.isVisible = hasSelection
                watchedItem?.isVisible = hasSelection && (watchState == WatchState.WILL_WATCH)
                favouriteItem?.isVisible = hasSelection && (watchState == WatchState.WATCHED)
            }

            override fun onMenuItemSelected(menuItem: MenuItem): Boolean {
                return when (menuItem.itemId) {
                    com.example.watchbook.R.id.action_delete_selected -> {
                        bulkRemoveSelected()
                        true
                    }
                    com.example.watchbook.R.id.action_mark_watched -> {
                        if (watchState == WatchState.WILL_WATCH) {
                            bulkMoveSelectedToWatched()
                        }
                        true
                    }
                    com.example.watchbook.R.id.action_mark_favourite -> {
                        if (watchState == WatchState.WATCHED) {
                            bulkMoveSelectedToFavourite()
                        }
                        true
                    }
                    else -> false
                }
            }
        }, viewLifecycleOwner, Lifecycle.State.RESUMED)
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
                invalidateMenuForSelection()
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
                clearSelection()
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

    private fun toggleSelection(movieId: Int) {
        if (selectedIds.contains(movieId)) selectedIds.remove(movieId) else selectedIds.add(movieId)
        movieAdapter.refreshAll()
        invalidateMenuForSelection()
    }

    private fun clearSelection() {
        if (selectedIds.isNotEmpty()) {
            selectedIds.clear()
            movieAdapter.refreshAll()
            invalidateMenuForSelection()
        }
    }

    private fun invalidateMenuForSelection() {
        val activity = requireActivity() as? androidx.appcompat.app.AppCompatActivity
        if (selectedIds.isNotEmpty()) {
            activity?.supportActionBar?.title = "${selectedIds.size} selected"
        } else {
            activity?.supportActionBar?.title = "WatchBook"
        }
        requireActivity().invalidateOptionsMenu()
    }

    private fun bulkRemoveSelected() {
        if (selectedIds.isEmpty()) return
        val ids = selectedIds.toList()
        viewLifecycleOwner.lifecycleScope.launch {
            ids.forEach { id ->
                try {
                // Set to NONE removes from any list
                    homeViewModel.setMovieWatchState(com.example.watchbook.domain.model.Movie(id, "", null, null, null, null), WatchState.NONE)
                } catch (_: Exception) {}
            }
            clearSelection()
        }
    }

    private fun bulkMoveSelectedToWatched() {
        if (selectedIds.isEmpty()) return
        val ids = selectedIds.toList()
            if (watchState != WatchState.WILL_WATCH) return
        viewLifecycleOwner.lifecycleScope.launch {
            ids.forEach { id ->
                try {
                    homeViewModel.setMovieWatchState(com.example.watchbook.domain.model.Movie(id, "", null, null, null, null), WatchState.WATCHED)
                } catch (_: Exception) {}
            }
            clearSelection()
        }
    }

    private fun bulkMoveSelectedToFavourite() {
        if (selectedIds.isEmpty()) return
        val ids = selectedIds.toList()
        if (watchState != WatchState.WATCHED) return
        viewLifecycleOwner.lifecycleScope.launch {
            ids.forEach { id ->
                try {
                    homeViewModel.setMovieWatchState(com.example.watchbook.domain.model.Movie(id, "", null, null, null, null), WatchState.FAVOURITE)
                } catch (_: Exception) {}
            }
            clearSelection()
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
