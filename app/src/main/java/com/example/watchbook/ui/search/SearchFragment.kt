package com.example.watchbook.ui.search

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.appcompat.app.AlertDialog
import androidx.core.view.isVisible
import androidx.core.widget.addTextChangedListener
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import androidx.navigation.fragment.navArgs
import androidx.paging.LoadState
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.ConcatAdapter
import androidx.recyclerview.widget.RecyclerView
import com.example.watchbook.R
import com.example.watchbook.MainActivity
import com.example.watchbook.databinding.FragmentSearchBinding
// Filter/sort bindings are owned by header adapter now
import com.example.watchbook.domain.model.*
import com.example.watchbook.ui.common.LoadStateAdapter
import com.example.watchbook.ui.components.FullScreenMovieCardManager
// No direct Material components used here for panels
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import timber.log.Timber

@AndroidEntryPoint
class SearchFragment : Fragment() {

    private val args: SearchFragmentArgs by navArgs()
    private val viewModel: SearchViewModel by viewModels()
    private lateinit var searchAdapter: SearchMoviesAdapter
    private lateinit var headerAdapter: SearchHeaderAdapter
    private lateinit var fullScreenManager: FullScreenMovieCardManager

    // ViewBinding
    private var _binding: FragmentSearchBinding? = null
    private val binding get() = _binding!!
    
    // Panels are in the header adapter; no direct bindings here

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentSearchBinding.inflate(inflater, container, false)
        // Filter and sort bindings are now managed inside header adapter
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        
        // Initialize full-screen manager on the Activity root, so overlay can appear above toolbar
        val activityRoot = requireActivity().findViewById<ViewGroup>(android.R.id.content)
        fullScreenManager = FullScreenMovieCardManager(requireContext(), activityRoot)
        // Provide a simple genre resolver using SearchViewModel's availableGenres
        activityRoot.setTag(com.example.watchbook.R.id.tag_genre_resolver, { ids: List<Int> ->
            val all = viewModel.availableGenres.value
            val names = ids.mapNotNull { id -> all.firstOrNull { it.id == id }?.name }
            if (names.isNotEmpty()) names.take(3).joinToString(" • ") else ""
        })

        setupAdapter()
        setupRecyclerView()
        setupSearchInput()
        // Panels are handled in header, no local setup needed
        observeViewModel()

        // Apply any pre-selected filters passed via navigation
        handlePreSelectedFilters()
    }

    override fun onDestroyView() {
        // Do not reset the toolbar here; Home will reconfigure in its onResume
        super.onDestroyView()
        if (this::fullScreenManager.isInitialized) {
            fullScreenManager.destroy()
        }
        _binding = null
        // No panel bindings to clear
    }

    private fun handlePreSelectedFilters() {
        val preSelectedYear = args.preSelectedYear
        val preSelectedGenreName = args.preSelectedGenre

        if (preSelectedYear != -1) {
            Timber.d("Applying pre-selected year from args: $preSelectedYear")
            applyYearFilter(preSelectedYear)
        }

        if (!preSelectedGenreName.isNullOrBlank()) {
            Timber.d("Applying pre-selected genre from args: $preSelectedGenreName")
            viewLifecycleOwner.lifecycleScope.launch {
                val availableGenres = viewModel.getAvailableGenres()
                val matched = availableGenres.firstOrNull { it.name.equals(preSelectedGenreName, ignoreCase = true) }
                if (matched != null) {
                    viewModel.addGenreFilter(matched.id)
                } else {
                    Timber.w("Pre-selected genre not found among available genres: $preSelectedGenreName")
                }
            }
        }
    }

    private fun applyYearFilter(year: Int) {
        // Set the year range to exactly this year
        val range = year..year
        viewModel.updateYearRange(range)
        Timber.d("Applied year filter: $year")
    }



    private fun setupAdapter() {
        val movieClickHandler = { movie: Movie ->
            Timber.d("Navigating to detail for movie: ${movie.title}")
            try {
                // Simple navigation without SafeArgs for now
                val bundle = Bundle().apply { putInt("movieId", movie.id) }
                findNavController().navigate(R.id.action_search_to_detail, bundle)
            } catch (e: Exception) {
                Timber.e(e, "Navigation error")
            }
        }

        val watchStateChangedHandler = { movie: Movie, watchState: com.example.watchbook.domain.model.WatchState ->
            Timber.d("Watch state changed for movie: ${movie.title} to $watchState")
            viewModel.setMovieWatchState(movie, watchState)
        }

        searchAdapter = SearchMoviesAdapter(
            onMovieClick = movieClickHandler,
            onWatchStateChanged = watchStateChangedHandler,
            fullScreenManager = fullScreenManager
        )
    }

    private fun setupRecyclerView() {
        headerAdapter = SearchHeaderAdapter(object : SearchHeaderAdapter.Callbacks {
            override fun onApplySort(sorting: SearchSorting) {
                viewModel.updateSorting(sorting)
                viewModel.applySort()
            }

            override fun onResetSort() {
                viewModel.updateSorting(SearchSorting())
            }

            override fun onYearRangeChanged(range: IntRange?) {
                viewModel.updateYearRange(range)
            }

            override fun onLengthRangeChanged(range: IntRange?) {
                viewModel.updateLengthRange(range)
            }

            override fun onApplyFilters() {
                viewModel.applySearch()
            }

            override fun onResetFilters() {
                resetAllFilters()
            }

            override fun onAddGenre() {
                showGenreSelectionDialog()
            }

            override fun onAddProvider() {
                showStreamingProviderSelectionDialog()
            }

            override fun onAddCountry() {
                showCountrySelectionDialog()
            }

            override fun onAddMovieStatus() {
                showMovieStatusSelectionDialog()
            }

            override fun onRemoveGenre(id: Int) {
                viewModel.removeGenreFilter(id)
            }

            override fun onRemoveProvider(id: Int) {
                viewModel.removeStreamingProviderFilter(id)
            }

            override fun onRemoveCountry(code: String) {
                viewModel.removeCountryFilter(code)
            }

            override fun onRemoveMovieStatus(status: WatchState) {
                viewModel.removeWatchStateFilter(status)
            }
        })

        val concat = ConcatAdapter(
            headerAdapter,
            searchAdapter.withLoadStateFooter(footer = LoadStateAdapter { searchAdapter.retry() })
        )

        binding.searchResultsRecycler.apply {
            adapter = concat
            layoutManager = LinearLayoutManager(context)
        }
    }

    private fun setupSearchInput() {
        // Configure app toolbar for Search screen
        val toolbar = (requireActivity() as MainActivity).getToolbar()
        toolbar.menu.clear()
        toolbar.title = "Search"
        // Set icon only if it's not already the same to reduce invalidations
        val backIcon = androidx.appcompat.content.res.AppCompatResources.getDrawable(requireContext(), R.drawable.ic_arrow_left)
        if (toolbar.navigationIcon !== backIcon) {
            toolbar.navigationIcon = backIcon
        }
        toolbar.setNavigationOnClickListener { findNavController().navigateUp() }

        // Wire up included search controls inside fragment content via included binding
        val input = binding.searchBarContent.toolbarSearchInput
        val filterBtn = binding.searchBarContent.toolbarFilterButton
        val sortBtn = binding.searchBarContent.toolbarSortButton

        input.addTextChangedListener { text ->
            val query = text.toString().trim()
            viewModel.updateSearchText(query)
        }

        filterBtn.setOnClickListener { viewModel.toggleFilters() }
        sortBtn.setOnClickListener { viewModel.toggleSort() }
    }

    private fun setupFilterPanel() { /* handled by header adapter */ }

    private fun setupSortButton() { /* no-op; handled by toolbar */ }

    private fun setupSortPanel() { /* handled by header adapter */ }

    private fun observeViewModel() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.lifecycle.repeatOnLifecycle(androidx.lifecycle.Lifecycle.State.STARTED) {
                launch {
                    viewModel.searchResults.collectLatest { pagingData ->
                        searchAdapter.submitData(pagingData)
                    }
                }
                launch {
                    viewModel.sorting.collectLatest { /* toolbar sort button has no text */ }
                }
                launch {
                    viewModel.isFiltersExpanded.collectLatest { isExpanded ->
                        headerAdapter.setFilterVisible(isExpanded)
                    }
                }
                launch {
                    viewModel.isSortExpanded.collectLatest { isExpanded ->
                        headerAdapter.setSortVisible(isExpanded)
                    }
                }
                launch {
                    viewModel.filters.collectLatest { filters ->
                        headerAdapter.renderFilters(filters)
                    }
                }
                launch {
                    viewModel.availableGenres.collectLatest { genres ->
                        headerAdapter.updateAvailableGenres(genres)
                    }
                }
                launch {
                    viewModel.availableStreamingProviders.collectLatest { providers ->
                        headerAdapter.updateAvailableCounts(
                            providersCount = providers.size,
                            statusesCount = viewModel.getAvailableWatchStatesCount(),
                            countriesCount = viewModel.getAvailableCountriesCount()
                        )
                    }
                }
                launch {
                    searchAdapter.loadStateFlow.collectLatest { loadState ->
                        val isLoading = loadState.refresh is LoadState.Loading
                        val isError = loadState.refresh is LoadState.Error
                        val isEmpty = loadState.refresh is LoadState.NotLoading && searchAdapter.itemCount == 0

                        binding.loadingProgress.isVisible = isLoading
                        binding.errorState.isVisible = isError
                        binding.emptyState.isVisible = isEmpty && !isLoading && !isError
                        binding.searchResultsRecycler.isVisible = !isLoading && !isError && !isEmpty

                        if (isError) {
                            val errorMsg = (loadState.refresh as LoadState.Error).error.message
                            binding.errorMessage.text = errorMsg ?: "Unknown error occurred"
                        }
                        
                        Timber.d("Adapter load state: isLoading=$isLoading, isError=$isError, isEmpty=$isEmpty, itemCount=${searchAdapter.itemCount}")
                    }
                }
                
                // Also observe ViewModel's loading state for better coordination
                launch {
                    viewModel.isLoading.collectLatest { isLoading ->
                        Timber.d("ViewModel loading state: $isLoading")
                        // Show/hide loading based on ViewModel state when adapter has no items
                        if (searchAdapter.itemCount == 0) {
                            binding.loadingProgress.isVisible = isLoading
                        }
                    }
                }
            }
        }

        binding.retryButton.setOnClickListener { 
            Timber.d("Retry button clicked")
            viewModel.resetLoadingState()
            searchAdapter.retry()
        }
    }

    private fun updateSortButton(@Suppress("UNUSED_PARAMETER") sorting: SearchSorting) { /* no-op */ }
    
    private fun resetAllFilters() {
        // Clear the view model filters; header will re-render accordingly
        viewModel.clearFilters()
    }
    
    private fun setupAddButtons() { /* handled by header adapter */ }
    
    private fun showGenreSelectionDialog() {
        viewLifecycleOwner.lifecycleScope.launch {
            val availableGenres = viewModel.getAvailableGenres()
            val currentGenres = viewModel.filters.value.genres
            
            val genreNames = availableGenres.map { it.name }.toTypedArray()
            val checkedItems = availableGenres.map { currentGenres.contains(it.id) }.toBooleanArray()
            
            AlertDialog.Builder(requireContext())
                .setTitle("Select Genres")
                .setMultiChoiceItems(genreNames, checkedItems) { _, which, isChecked ->
                    checkedItems[which] = isChecked
                }
                .setPositiveButton("Apply") { _, _ ->
                    val selectedGenreIds = availableGenres.filterIndexed { index, _ -> 
                        checkedItems[index] 
                    }.map { it.id }
                    
                    val newFilters = viewModel.filters.value.copy(genres = selectedGenreIds)
                    viewModel.updateFilters(newFilters)
                    // updateGenreChips(availableGenres.filter { selectedGenreIds.contains(it.id) }) // Chip update is handled by observer
                }
                .setNegativeButton("Cancel", null)
                .show()
        }
    }
    
    private fun showStreamingProviderSelectionDialog() {
        viewLifecycleOwner.lifecycleScope.launch {
            val availableProviders = viewModel.getAvailableStreamingProviders()
            val currentProviders = viewModel.filters.value.streamingProviders
            
            val providerNames = availableProviders.map { it.name }.toTypedArray()
            val checkedItems = availableProviders.map { provider -> 
                currentProviders.any { it.id == provider.id } 
            }.toBooleanArray()
            
            AlertDialog.Builder(requireContext())
                .setTitle("Select Streaming Services")
                .setMultiChoiceItems(providerNames, checkedItems) { _, which, isChecked ->
                    checkedItems[which] = isChecked
                }
                .setPositiveButton("Apply") { _, _ ->
                    val selectedProviders = availableProviders.filterIndexed { index, _ -> 
                        checkedItems[index] 
                    }
                    
                    val newFilters = viewModel.filters.value.copy(streamingProviders = selectedProviders)
                    viewModel.updateFilters(newFilters)
                    // updateStreamingProviderChips(selectedProviders) // Chip update is handled by observer
                }
                .setNegativeButton("Cancel", null)
                .show()
        }
    }
    
    private fun showCountrySelectionDialog() {
        val availableCountries = Country.getPopularCountries()
        val currentCountries = viewModel.filters.value.countries
        
        val countryNames = availableCountries.map { "${it.name} (${it.code})" }.toTypedArray()
        val checkedItems = availableCountries.map { country -> 
            currentCountries.any { it.code == country.code } 
        }.toBooleanArray()
        
        AlertDialog.Builder(requireContext())
            .setTitle("Select Countries")
            .setMultiChoiceItems(countryNames, checkedItems) { _, which, isChecked ->
                checkedItems[which] = isChecked
            }
            .setPositiveButton("Apply") { _, _ ->
                val selectedCountries = availableCountries.filterIndexed { index, _ -> 
                    checkedItems[index] 
                }
                
                val newFilters = viewModel.filters.value.copy(countries = selectedCountries)
                viewModel.updateFilters(newFilters)
                // updateCountryChips(selectedCountries) // Chip update is handled by observer
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun showMovieStatusSelectionDialog() { // Updated to WatchState
        viewLifecycleOwner.lifecycleScope.launch {
            val availableStatuses = viewModel.availableWatchStates.value
            val currentSelectedStatuses = viewModel.filters.value.selectedWatchStates

            val statusNames = availableStatuses.map { it.name.replace('_', ' ').lowercase().replaceFirstChar { it.uppercase() } }.toTypedArray()
            val checkedItems = availableStatuses.map { currentSelectedStatuses.contains(it) }.toBooleanArray()

            AlertDialog.Builder(requireContext())
                .setTitle("Select Movie Statuses")
                .setMultiChoiceItems(statusNames, checkedItems) { _, which, isChecked ->
                    checkedItems[which] = isChecked
                }
                .setPositiveButton("Apply") { _, _ ->
                    val selectedStatuses = availableStatuses.filterIndexed { index, _ ->
                        checkedItems[index]
                    }.toSet()
                    viewModel.setWatchStateFilters(selectedStatuses)
                }
                .setNegativeButton("Cancel", null)
                .show()
        }
    }
    

}