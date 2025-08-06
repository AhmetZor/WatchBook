package com.example.watchbook.ui.search

import android.content.DialogInterface
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.*
import androidx.appcompat.app.AlertDialog
import androidx.core.view.isVisible
import androidx.core.widget.addTextChangedListener
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import androidx.navigation.fragment.navArgs
import androidx.paging.LoadState
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.watchbook.R
import com.example.watchbook.databinding.FragmentSearchBinding
import com.example.watchbook.databinding.LayoutSearchFiltersBinding
import com.example.watchbook.databinding.DialogSortBinding
import com.example.watchbook.domain.model.*
import com.example.watchbook.ui.common.LoadStateAdapter
import com.google.android.material.button.MaterialButton
import com.google.android.material.card.MaterialCardView
import com.google.android.material.chip.Chip
import com.google.android.material.chip.ChipGroup
import com.google.android.material.progressindicator.CircularProgressIndicator
import com.google.android.material.textfield.TextInputEditText
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import timber.log.Timber

@AndroidEntryPoint
class SearchFragment : Fragment() {

    // Navigation args removed for now due to compilation issues
    private val viewModel: SearchViewModel by viewModels()
    private lateinit var searchAdapter: SearchMoviesAdapter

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
        
        setupAdapter()
        setupRecyclerView()
        setupSearchInput()
        setupFilterPanel()
        setupSortButton()
        observeViewModel()

        // Handle navigation arguments - removed for now since args are causing issues
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
        _filterBinding = null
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

        val toggleWatchedHandler = { movie: Movie ->
            Timber.d("Toggle watched called for movie: ${movie.title}")
            // TODO: Implement watched status toggling in SearchViewModel
            // For now, this is a placeholder until the toggle functionality is added
        }

        searchAdapter = SearchMoviesAdapter(
            onMovieClick = movieClickHandler,
            onToggleWatched = toggleWatchedHandler,
            isWatched = { movieId -> 
                // Find the movie by ID and return its watched status
                // This is needed because the adapter passes movieId, not the movie object
                searchAdapter.snapshot().items.find { it.id == movieId }?.isWatched ?: false
            }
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
        binding.searchInput.addTextChangedListener { text ->
            val query = text.toString().trim()
            viewModel.updateSearchText(query)
        }
    }

    private fun setupFilterPanel() {
        binding.filterButton.setOnClickListener {
            viewModel.toggleFilters()
        }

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

        // Set up watched filter dropdown
        val watchedOptions = arrayOf("All Movies", "Watched Only", "Not Watched Only")
        val watchedAdapter = ArrayAdapter(requireContext(), android.R.layout.simple_dropdown_item_1line, watchedOptions)
        filterBinding.watchedFilterDropdown.setAdapter(watchedAdapter)
        filterBinding.watchedFilterDropdown.setText("All Movies", false)
        
        filterBinding.watchedFilterDropdown.setOnItemClickListener { _, _, position, _ ->
            val filter = when (position) {
                0 -> WatchedFilter.ALL_MOVIES
                1 -> WatchedFilter.ONLY_WATCHED
                2 -> WatchedFilter.ONLY_UNWATCHED
                else -> WatchedFilter.ALL_MOVIES
            }
            viewModel.updateWatchedFilter(filter)
        }

        // Apply filters button
        filterBinding.applyFiltersButton.setOnClickListener {
            viewModel.applySearch()
        }

        // Reset filters button
        filterBinding.resetFiltersButton.setOnClickListener {
            resetAllFilters()
        }
        
        // Setup add buttons
        setupAddButtons()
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

    private fun setupSortButton() {
        binding.sortButton.setOnClickListener {
            showSortDialog()
        }
    }

    private fun observeViewModel() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewModel.searchResults.collectLatest { pagingData ->
                searchAdapter.submitData(pagingData)
            }
        }

        viewLifecycleOwner.lifecycleScope.launch {
            viewModel.sorting.collectLatest { sorting ->
                updateSortButton(sorting)
            }
        }

        viewLifecycleOwner.lifecycleScope.launch {
            viewModel.isFiltersExpanded.collectLatest { isExpanded ->
                binding.filterPanel.isVisible = isExpanded
                binding.filterButton.text = if (isExpanded) "Hide Filters" else "Show Filters"
            }
        }
        
        viewLifecycleOwner.lifecycleScope.launch {
            viewModel.filters.collectLatest { filters ->
                // Update chip groups when filters change
                updateFilterChips(filters)
            }
        }
        
        viewLifecycleOwner.lifecycleScope.launch {
            viewModel.availableGenres.collectLatest { genres ->
                // Store for later use
            }
        }

        viewLifecycleOwner.lifecycleScope.launch {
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
            }
        }

        binding.retryButton.setOnClickListener {
            searchAdapter.retry()
        }
    }

    private fun updateSortButton(sorting: SearchSorting) {
        val sortingText = "${sorting.criteria.displayName} (${sorting.order.displayName})"
        binding.sortButton.text = "Sort: $sortingText"
    }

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
        
        // Reset dropdowns
        filterBinding.watchedFilterDropdown.setText("All Movies", false)
        
        // Clear chip groups
        filterBinding.genresChipGroup.removeAllViews()
        filterBinding.streamingProvidersChipGroup.removeAllViews()
        filterBinding.countriesChipGroup.removeAllViews()
        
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
                    updateGenreChips(availableGenres.filter { selectedGenreIds.contains(it.id) })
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
                    updateStreamingProviderChips(selectedProviders)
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
                updateCountryChips(selectedCountries)
            }
            .setNegativeButton("Cancel", null)
            .show()
    }
    
    private fun updateGenreChips(genres: List<Genre>) {
        filterBinding.genresChipGroup.removeAllViews()
        genres.forEach { genre ->
            val chip = createRemovableChip(genre.name) {
                viewModel.removeGenreFilter(genre.id)
                updateGenreChips(genres.filter { it.id != genre.id })
            }
            filterBinding.genresChipGroup.addView(chip)
        }
    }
    
    private fun updateStreamingProviderChips(providers: List<StreamingProvider>) {
        filterBinding.streamingProvidersChipGroup.removeAllViews()
        providers.forEach { provider ->
            val chip = createRemovableChip(provider.name) {
                viewModel.removeStreamingProviderFilter(provider.id)
                updateStreamingProviderChips(providers.filter { it.id != provider.id })
            }
            filterBinding.streamingProvidersChipGroup.addView(chip)
        }
    }
    
    private fun updateCountryChips(countries: List<Country>) {
        filterBinding.countriesChipGroup.removeAllViews()
        countries.forEach { country ->
            val chip = createRemovableChip("${country.name} (${country.code})") {
                viewModel.removeCountryFilter(country.code)
                updateCountryChips(countries.filter { it.code != country.code })
            }
            filterBinding.countriesChipGroup.addView(chip)
        }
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
            val availableGenres = viewModel.getAvailableGenres()
            val selectedGenres = availableGenres.filter { filters.genres.contains(it.id) }
            updateGenreChips(selectedGenres)
        }
        
        // Update streaming provider chips
        updateStreamingProviderChips(filters.streamingProviders)
        
        // Update country chips
        updateCountryChips(filters.countries)
    }
}