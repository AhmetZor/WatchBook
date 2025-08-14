package com.example.watchbook.ui.home

import android.os.Bundle
import android.view.View
import androidx.core.os.bundleOf
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import androidx.paging.cachedIn
import androidx.recyclerview.widget.RecyclerView
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.watchbook.R
import com.example.watchbook.domain.model.Movie
import com.example.watchbook.domain.model.MovieCategory
import com.example.watchbook.ui.components.FullScreenMovieCardManager
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import com.example.watchbook.utils.NetworkMonitor
import com.google.android.material.snackbar.Snackbar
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
    private var hasRestoredScroll = false
    private var pendingRestoreState: android.os.Parcelable? = null
    @Inject lateinit var networkMonitor: NetworkMonitor
    private var wasOffline = false
    private var offlineSnackbar: Snackbar? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val path = requireArguments().getString(ARG_CATEGORY_PATH)
        category = when (path) {
            MovieCategory.Popular::class.simpleName -> MovieCategory.Popular
            MovieCategory.NowPlaying::class.simpleName -> MovieCategory.NowPlaying
            MovieCategory.Upcoming::class.simpleName -> MovieCategory.Upcoming
            MovieCategory.TopRated::class.simpleName -> MovieCategory.TopRated
            MovieCategory.ComingSoon::class.simpleName -> MovieCategory.ComingSoon
            MovieCategory.CriticallyAcclaimed::class.simpleName -> MovieCategory.CriticallyAcclaimed
            MovieCategory.HiddenGems::class.simpleName -> MovieCategory.HiddenGems
            MovieCategory.FamilyNight::class.simpleName -> MovieCategory.FamilyNight
            MovieCategory.Thrillers::class.simpleName -> MovieCategory.Thrillers
            MovieCategory.RomComs::class.simpleName -> MovieCategory.RomComs
            MovieCategory.MindBendingSciFi::class.simpleName -> MovieCategory.MindBendingSciFi
            MovieCategory.TrueStories::class.simpleName -> MovieCategory.TrueStories
            MovieCategory.ShortAndSweet::class.simpleName -> MovieCategory.ShortAndSweet
            MovieCategory.EpicAdventures::class.simpleName -> MovieCategory.EpicAdventures
            MovieCategory.CultClassics::class.simpleName -> MovieCategory.CultClassics
            MovieCategory.NinetiesFavorites::class.simpleName -> MovieCategory.NinetiesFavorites
            MovieCategory.TwoThousandsTimeCapsule::class.simpleName -> MovieCategory.TwoThousandsTimeCapsule
            MovieCategory.DocumentarySpotlight::class.simpleName -> MovieCategory.DocumentarySpotlight
            MovieCategory.KoreanSpotlight::class.simpleName -> MovieCategory.KoreanSpotlight
            MovieCategory.JapaneseAnime::class.simpleName -> MovieCategory.JapaneseAnime
            MovieCategory.BollywoodPicks::class.simpleName -> MovieCategory.BollywoodPicks
            MovieCategory.AvailableOnYourServices::class.simpleName -> MovieCategory.AvailableOnYourServices
            MovieCategory.TopRatedInYourCountry::class.simpleName -> MovieCategory.TopRatedInYourCountry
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
            val bundle = Bundle().apply { putInt("movieId", movie.id) }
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

        // Restore after first load via adapter load state
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.lifecycle.repeatOnLifecycle(androidx.lifecycle.Lifecycle.State.RESUMED) {
                launch {
                    adapter.loadStateFlow.collectLatest { loadState ->
                        val isReady = loadState.refresh is androidx.paging.LoadState.NotLoading && adapter.itemCount > 0
                        if (isReady) restoreSavedScrollIfNeeded()
                    }
                }
            }
        }

        Timber.d("View created for category: ${category::class.simpleName}")

        // Start collecting immediately with lifecycle awareness
        startDataCollection()

        // Connectivity: prompt retry and auto-retry on regain
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.lifecycle.repeatOnLifecycle(androidx.lifecycle.Lifecycle.State.STARTED) {
                launch {
                    networkMonitor.isOnline.collectLatest { online ->
                        if (!online) {
                            if (!wasOffline) {
                                wasOffline = true
                                offlineSnackbar = Snackbar
                                    .make(view, getString(R.string.no_internet), Snackbar.LENGTH_INDEFINITE)
                                    .setAction(R.string.retry) { adapter.retry() }
                                offlineSnackbar?.show()
                            }
                        } else if (wasOffline) {
                            wasOffline = false
                            offlineSnackbar?.dismiss()
                            offlineSnackbar = null
                            Snackbar.make(view, getString(R.string.back_online), Snackbar.LENGTH_SHORT).show()
                            adapter.retry()
                        }
                    }
                }
            }
        }
    }

    private val scrollListener = object : RecyclerView.OnScrollListener() {
        override fun onScrollStateChanged(recyclerView: RecyclerView, newState: Int) {
            super.onScrollStateChanged(recyclerView, newState)
            if (newState == RecyclerView.SCROLL_STATE_IDLE) {
                val lm = recyclerView.layoutManager as? LinearLayoutManager ?: return
                viewModel.saveListFirstVisiblePosition(category, lm.findFirstVisibleItemPosition())
                viewModel.saveListLayoutManagerState(category, lm.onSaveInstanceState())
            }
        }
    }
    
    private fun startDataCollection() {
        Timber.d("Starting data collection for category: ${category::class.simpleName}")
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.lifecycle.repeatOnLifecycle(androidx.lifecycle.Lifecycle.State.RESUMED) {
                try {
                    // Build a fresh stream for this fragment and cache it in the fragment's lifecycle
                    val moviesFlow = viewModel
                        .getMoviesForCategory(category)
                        .cachedIn(viewLifecycleOwner.lifecycleScope)
                    Timber.d("Starting to collect from Flow for category: ${category::class.simpleName}")
                    moviesFlow.collectLatest { paging: androidx.paging.PagingData<Movie> ->
                        try {
                            Timber.d("Received paging data for category: ${category::class.simpleName}")
                            // Use lifecycle-aware submit to avoid double-collection of the same PagingData
                            adapter.submitData(viewLifecycleOwner.lifecycle, paging)
                        } catch (e: Exception) {
                            Timber.e(e, "Error submitting data to adapter for category: ${category::class.simpleName}")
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
        // No-op: collection is bound to viewLifecycleOwner lifecycle
        recyclerView.post { restoreSavedScrollIfNeeded() }
    }
    
    override fun onDestroyView() {
        super.onDestroyView()
        saveCurrentScroll()
        recyclerView.removeOnScrollListener(scrollListener)
        if (this::fullScreenManager.isInitialized) {
            fullScreenManager.destroy()
        }
        offlineSnackbar?.dismiss()
        offlineSnackbar = null
        Timber.d("Fragment destroyed for category: ${category::class.simpleName}, reset data collection flag")
    }
    
    override fun onDestroy() {
        super.onDestroy()
        // Ensure cleanup when fragment is completely destroyed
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
        recyclerView.removeOnScrollListener(scrollListener)
        recyclerView.addOnScrollListener(scrollListener)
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

        // Two-phase restore: jump to last known firstVisible to trigger prefetch, then restore LM state
        val anchorPos = viewModel.getSavedListFirstVisiblePosition(category) ?: 0
        lm.scrollToPositionWithOffset(anchorPos, 0)

        // Post exact restore to next frame to give paging a chance to load target range
        recyclerView.post {
            try {
                lm.onRestoreInstanceState(state)
                Timber.d("Restored list LM state for ${category::class.simpleName}")
            } catch (e: Exception) {
                Timber.w(e, "LM precise restore failed; kept approximate position for ${category::class.simpleName}")
            }
            hasRestoredScroll = true
        }
    }
}






