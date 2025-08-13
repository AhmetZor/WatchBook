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
import com.example.watchbook.R
import com.example.watchbook.MainActivity
import com.example.watchbook.databinding.FragmentSearchBinding
import com.example.watchbook.databinding.LayoutSearchFiltersBinding
import com.example.watchbook.databinding.DialogSortBinding
import com.example.watchbook.domain.model.*
import com.example.watchbook.ui.common.LoadStateAdapter
import com.example.watchbook.ui.components.FullScreenMovieCardManager
import com.google.android.material.button.MaterialButton
import com.google.android.material.chip.Chip
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import timber.log.Timber

@AndroidEntryPoint
class SearchFragment : Fragment() {

    private val args: SearchFragmentArgs by navArgs()
    private val viewModel: SearchViewModel by viewModels()
    private lateinit var searchAdapter: SearchMoviesAdapter
    private lateinit var fullScreenManager: FullScreenMovieCardManager

    // ViewBinding
    private var _binding: FragmentSearchBinding? = null
    private val binding get() = _binding!!
    
    // Filter binding for the included layout
    private var _filterBinding: LayoutSearchFiltersBinding? = null
    private val filterBinding get() = _filterBinding!!

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentSearchBinding.inflate(inflater, container, false)
        _filterBinding = LayoutSearchFiltersBinding.bind(binding.filterPanel.getChildAt(0))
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
            if (names.isNotEmpty()) names.take(3).joinToString(", ") else ""
        })

        setupAdapter()
        setupRecyclerView()
        setupSearchInput()
        setupFilterPanel()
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
        _filterBinding = null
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

        val watchStateChangedHandler = { movie: Movie, watchState: com.example.watchbook.data.local.entity.WatchState ->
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
        binding.searchResultsRecycler.apply {
            adapter = searchAdapter.withLoadStateFooter(
                footer = LoadStateAdapter { searchAdapter.retry() }
            )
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
        sortBtn.setOnClickListener { showSortDialog() }
    }

    private fun setupFilterPanel() {
        // filter toggle is now on toolbar button

        // Set up text watchers for year range
        filterBinding.minYearInput.addTextChangedListener { _ ->
            updateYearRange()
        }
        
        filterBinding.maxYearInput.addTextChangedListener { _ ->
            updateYearRange()
        }

        // Set up text watchers for length range  
        filterBinding.minLengthInput.addTextChangedListener { _ ->
            updateLengthRange()
        }
        
        filterBinding.maxLengthInput.addTextChangedListener { _ ->
            updateLengthRange()
        }

        // Apply filters button
        filterBinding.applyFiltersButton.setOnClickListener {
            viewModel.applySearch()
        }

        // Reset filters button
        filterBinding.resetFiltersButton.setOnClickListener {
            resetAllFilters()
        }
        
        // Add a complete reset button for debugging
        filterBinding.resetFiltersButton.setOnLongClickListener {
            Timber.d("Long press on reset button - complete search reset")
            viewModel.resetSearch()
            true
        }
        
        // Setup add buttons
        setupAddButtons()
        
        // Set initial add button visibility
        updateAddButtonVisibility(viewModel.filters.value)
    }

    private fun updateYearRange() {
        val minYear = filterBinding.minYearInput.text.toString().toIntOrNull()
        val maxYear = filterBinding.maxYearInput.text.toString().toIntOrNull()
        
        val range = when {
            minYear != null && maxYear != null -> minYear..maxYear
            minYear != null -> minYear..2030 // Default max
            maxYear != null -> 1900..maxYear // Default min
            else -> null
        }
        
        viewModel.updateYearRange(range)
    }

    private fun updateLengthRange() {
        val minLength = filterBinding.minLengthInput.text.toString().toIntOrNull()
        val maxLength = filterBinding.maxLengthInput.text.toString().toIntOrNull()
        
        val range = when {
            minLength != null && maxLength != null -> minLength..maxLength
            minLength != null -> minLength..500 // Default max
            maxLength != null -> 0..maxLength // Default min
            else -> null
        }
        
        viewModel.updateLengthRange(range)
    }

    private fun setupSortButton() { /* no-op; handled by toolbar */ }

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
                        binding.filterPanel.isVisible = isExpanded
                    }
                }
                launch {
                    viewModel.filters.collectLatest { filters ->
                        updateFilterChips(filters)
                    }
                }
                launch {
                    viewModel.availableGenres.collectLatest { genres ->
                        // Update UI when genres are loaded
                        Timber.d("Genres loaded: ${genres.size} genres")
                        updateAddButtonVisibility(viewModel.filters.value)
                    }
                }
                launch {
                    viewModel.availableStreamingProviders.collectLatest { providers ->
                        // Update UI when streaming providers are loaded
                        Timber.d("Streaming providers loaded: ${providers.size} providers")
                        updateAddButtonVisibility(viewModel.filters.value)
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

    private fun showSortDialog() {
        val dialogBinding = DialogSortBinding.inflate(layoutInflater)
        val currentSorting = viewModel.sorting.value
        
        // Access buttons through binding
        val descendingButton = dialogBinding.descendingButton
        val ascendingButton = dialogBinding.ascendingButton
        val releaseDateButton = dialogBinding.releaseDateButton
        val lengthButton = dialogBinding.lengthButton
        val popularityButton = dialogBinding.popularityButton
        val revenueButton = dialogBinding.revenueButton
        
        // Set initial states based on current sorting
        descendingButton.isChecked = currentSorting.order == SortOrder.DESCENDING
        ascendingButton.isChecked = currentSorting.order == SortOrder.ASCENDING
        
        when (currentSorting.criteria) {
            SortCriteria.RELEASE_DATE -> releaseDateButton.isChecked = true
            SortCriteria.LENGTH -> lengthButton.isChecked = true
            SortCriteria.POPULARITY -> popularityButton.isChecked = true
            SortCriteria.REVENUE -> revenueButton.isChecked = true
            SortCriteria.VOTE_AVERAGE -> {
                // Handle the missing case - we don't have a button for this
                popularityButton.isChecked = true // Default to popularity
            }
        }
        
        // Group buttons for easier management
        val orderButtons = listOf(descendingButton, ascendingButton)
        val criteriaButtons = listOf(releaseDateButton, lengthButton, popularityButton, revenueButton)
        
        // Set up click listeners for order
        descendingButton.setOnClickListener {
            updateOrderSelection(orderButtons, descendingButton)
        }
        
        ascendingButton.setOnClickListener {
            updateOrderSelection(orderButtons, ascendingButton)
        }
        
        // Set up click listeners for criteria
        releaseDateButton.setOnClickListener {
            updateCriteriaSelection(criteriaButtons, releaseDateButton)
        }
        
        lengthButton.setOnClickListener {
            updateCriteriaSelection(criteriaButtons, lengthButton)
        }
        
        popularityButton.setOnClickListener {
            updateCriteriaSelection(criteriaButtons, popularityButton)
        }
        
        revenueButton.setOnClickListener {
            updateCriteriaSelection(criteriaButtons, revenueButton)
        }
        
        // Create and show dialog
        AlertDialog.Builder(requireContext())
            .setView(dialogBinding.root)
            .setPositiveButton("Apply") { _, _ ->
                // Determine selected order
                val selectedOrder = if (descendingButton.isChecked) SortOrder.DESCENDING else SortOrder.ASCENDING
                
                // Determine selected criteria
                val selectedCriteria = when {
                    releaseDateButton.isChecked -> SortCriteria.RELEASE_DATE
                    lengthButton.isChecked -> SortCriteria.LENGTH
                    popularityButton.isChecked -> SortCriteria.POPULARITY
                    revenueButton.isChecked -> SortCriteria.REVENUE
                    else -> SortCriteria.POPULARITY // Default fallback
                }
                
                // Update the sorting
                viewModel.updateSorting(SearchSorting(selectedCriteria, selectedOrder))
            }
            .setNegativeButton("Cancel", null)
            .show()
    }
    
    private fun updateOrderSelection(buttons: List<MaterialButton>, selectedButton: MaterialButton) {
        buttons.forEach { button ->
            button.isChecked = button == selectedButton
        }
    }
    
    private fun updateCriteriaSelection(buttons: List<MaterialButton>, selectedButton: MaterialButton) {
        buttons.forEach { button ->
            button.isChecked = button == selectedButton
        }
    }
    
    private fun resetAllFilters() {
        // Clear input fields
        filterBinding.minYearInput.setText("")
        filterBinding.maxYearInput.setText("")
        filterBinding.minLengthInput.setText("")
        filterBinding.maxLengthInput.setText("")
        
        // Clear chip groups
        filterBinding.genresChipGroup.removeAllViews()
        filterBinding.streamingProvidersChipGroup.removeAllViews()
        filterBinding.countriesChipGroup.removeAllViews()
        filterBinding.movieStatusChipGroup.removeAllViews() // Added this line
        
        // Clear the view model filters
        viewModel.clearFilters()
    }
    
    private fun setupAddButtons() {
        filterBinding.addGenreButton.setOnClickListener {
            showGenreSelectionDialog()
        }
        
        filterBinding.addStreamingProviderButton.setOnClickListener {
            showStreamingProviderSelectionDialog()
        }
        
        filterBinding.addCountryButton.setOnClickListener {
            showCountrySelectionDialog()
        }

        filterBinding.addMovieStatusButton.setOnClickListener { // Added this block
            showMovieStatusSelectionDialog()
        }
    }
    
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

    private fun showMovieStatusSelectionDialog() { // Added this method
        viewLifecycleOwner.lifecycleScope.launch {
            val availableStatuses = viewModel.availableMovieStatuses.value
            val currentSelectedStatuses = viewModel.filters.value.selectedMovieStatuses

            val statusNames = availableStatuses.map { it.displayName }.toTypedArray()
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
                    viewModel.setMovieStatusFilters(selectedStatuses)
                }
                .setNegativeButton("Cancel", null)
                .show()
        }
    }
    
    private fun updateGenreChips(genres: List<Genre>) {
        filterBinding.genresChipGroup.removeAllViews()
        genres.forEach { genre ->
            val chip = createRemovableChip(genre.name) {
                viewModel.removeGenreFilter(genre.id)
                // updateGenreChips(genres.filter { it.id != genre.id }) // Chip update is handled by observer
            }
            filterBinding.genresChipGroup.addView(chip)
        }
        
        // Update add button visibility after chip changes
        val allGenresSelected = genres.size >= viewModel.getAvailableGenresCount()
        filterBinding.genreAddContainer.isVisible = !allGenresSelected
    }
    
    private fun updateStreamingProviderChips(providers: List<StreamingProvider>) {
        filterBinding.streamingProvidersChipGroup.removeAllViews()
        providers.forEach { provider ->
            val chip = createRemovableChip(provider.name) {
                viewModel.removeStreamingProviderFilter(provider.id)
                // updateStreamingProviderChips(providers.filter { it.id != provider.id }) // Chip update is handled by observer
            }
            filterBinding.streamingProvidersChipGroup.addView(chip)
        }
        
        // Update add button visibility after chip changes
        val allProvidersSelected = providers.size >= viewModel.getAvailableStreamingProvidersCount()
        filterBinding.streamingProviderAddContainer.isVisible = !allProvidersSelected
    }
    
    private fun updateCountryChips(countries: List<Country>) {
        filterBinding.countriesChipGroup.removeAllViews()
        countries.forEach { country ->
            val chip = createRemovableChip("${country.name} (${country.code})") {
                viewModel.removeCountryFilter(country.code)
                // updateCountryChips(countries.filter { it.code != country.code }) // Chip update is handled by observer
            }
            filterBinding.countriesChipGroup.addView(chip)
        }
        
        // Update add button visibility after chip changes
        val allCountriesSelected = countries.size >= Country.getPopularCountries().size
        filterBinding.countryAddContainer.isVisible = !allCountriesSelected
    }

    private fun updateMovieStatusChips(statuses: Set<MovieStatus>) { // Added this method
        filterBinding.movieStatusChipGroup.removeAllViews()
        statuses.forEach { status ->
            val chip = createRemovableChip(status.displayName) {
                viewModel.removeMovieStatusFilter(status)
            }
            filterBinding.movieStatusChipGroup.addView(chip)
        }
        
        // Update add button visibility after chip changes
        val allStatusesSelected = statuses.size >= viewModel.getAvailableMovieStatusesCount()
        filterBinding.movieStatusAddContainer.isVisible = !allStatusesSelected
    }
    
    private fun createRemovableChip(text: String, onRemove: () -> Unit): Chip {
        val chip = Chip(requireContext())
        chip.text = text
        chip.isCloseIconVisible = true
        chip.setOnCloseIconClickListener { onRemove() }
        return chip
    }
    
    private fun updateFilterChips(filters: SearchFilters) {
        // Update genre chips
        viewLifecycleOwner.lifecycleScope.launch {
            val availableGenres = viewModel.getAvailableGenres() // Consider moving this to ViewModel init if static
            val selectedGenres = availableGenres.filter { filters.genres.contains(it.id) }
            updateGenreChips(selectedGenres)
        }
        
        // Update streaming provider chips
        updateStreamingProviderChips(filters.streamingProviders)
        
        // Update country chips
        updateCountryChips(filters.countries)

        // Update movie status chips // Added this block
        updateMovieStatusChips(filters.selectedMovieStatuses)
        
        // Update movie status description
        updateMovieStatusDescription(filters.selectedMovieStatuses)
        
        // Update add button visibility for all filter types
        updateAddButtonVisibility(filters)
    }
    
    private fun updateMovieStatusDescription(selectedStatuses: Set<MovieStatus>) {
        val description = when {
            selectedStatuses.isEmpty() -> "Showing all movies (no status filter)"
            selectedStatuses.size == 1 -> "Showing only ${selectedStatuses.first().displayName} movies"
            selectedStatuses.size == 2 -> "Showing ${selectedStatuses.first().displayName} and ${selectedStatuses.last().displayName} movies"
            else -> "Showing ${selectedStatuses.size} specific movie statuses"
        }
        filterBinding.movieStatusDescription.text = description
    }
    
    private fun updateAddButtonVisibility(filters: SearchFilters) {
        Timber.d("Updating add button visibility for filters: $filters")
        
        // Check if all available options are selected for each filter type
        
        // Streaming Providers - show if data is loaded and not all selected
        val availableProvidersCount = viewModel.getAvailableStreamingProvidersCount()
        if (availableProvidersCount > 0) {
            val allProvidersSelected = filters.streamingProviders.size >= availableProvidersCount
            filterBinding.streamingProviderAddContainer.isVisible = !allProvidersSelected
            Timber.d("Streaming providers: available=$availableProvidersCount, selected=${filters.streamingProviders.size}, allSelected=$allProvidersSelected, visible=${!allProvidersSelected}")
        } else {
            // Data not loaded yet, show the container
            filterBinding.streamingProviderAddContainer.isVisible = true
            Timber.d("Streaming providers: data not loaded yet, showing container")
        }
        
        // Genres - show if data is loaded and not all selected
        val availableGenresCount = viewModel.getAvailableGenresCount()
        if (availableGenresCount > 0) {
            val allGenresSelected = filters.genres.size >= availableGenresCount
            filterBinding.genreAddContainer.isVisible = !allGenresSelected
            Timber.d("Genres: available=$availableGenresCount, selected=${filters.genres.size}, allSelected=$allGenresSelected, visible=${!allGenresSelected}")
        } else {
            // Data not loaded yet, show the container
            filterBinding.genreAddContainer.isVisible = true
            Timber.d("Genres: data not loaded yet, showing container")
        }
        
        // Countries - always show since this is static data
        val allCountriesSelected = filters.countries.size >= viewModel.getAvailableCountriesCount()
        filterBinding.countryAddContainer.isVisible = !allCountriesSelected
        Timber.d("Countries: available=${viewModel.getAvailableCountriesCount()}, selected=${filters.countries.size}, allSelected=$allCountriesSelected, visible=${!allCountriesSelected}")
        
        // Movie Statuses - always show since this is static data
        val allStatusesSelected = filters.selectedMovieStatuses.size >= viewModel.getAvailableMovieStatusesCount()
        filterBinding.movieStatusAddContainer.isVisible = !allStatusesSelected
        Timber.d("Movie Statuses: available=${viewModel.getAvailableMovieStatusesCount()}, selected=${filters.selectedMovieStatuses.size}, allSelected=$allStatusesSelected, visible=${!allStatusesSelected}")
    }
}