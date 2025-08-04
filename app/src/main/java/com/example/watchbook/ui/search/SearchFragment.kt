package com.example.watchbook.ui.search

import android.content.DialogInterface
import android.os.Bundle
import android.view.View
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
class SearchFragment : Fragment(R.layout.fragment_search) {

    private val args: SearchFragmentArgs by navArgs()
    private val viewModel: SearchViewModel by viewModels()
    private lateinit var searchAdapter: SearchMoviesAdapter

    // UI Components
    private lateinit var searchInput: TextInputEditText
    private lateinit var filterButton: MaterialButton
    private lateinit var sortButton: MaterialButton
    private lateinit var filterPanel: MaterialCardView
    private lateinit var searchResultsRecycler: RecyclerView
    private lateinit var loadingProgress: CircularProgressIndicator
    private lateinit var emptyState: LinearLayout
    private lateinit var errorState: LinearLayout
    private lateinit var errorMessage: TextView
    private lateinit var retryButton: MaterialButton

    // Filter Components
    private lateinit var minYearInput: TextInputEditText
    private lateinit var maxYearInput: TextInputEditText
    private lateinit var minLengthInput: TextInputEditText
    private lateinit var maxLengthInput: TextInputEditText
    private lateinit var genresChipGroup: ChipGroup
    private lateinit var streamingProvidersChipGroup: ChipGroup
    private lateinit var addGenreButton: MaterialButton
    private lateinit var addStreamingProviderButton: MaterialButton
    private lateinit var countriesChipGroup: ChipGroup
    private lateinit var addCountryButton: MaterialButton

    private lateinit var watchedFilterDropdown: AutoCompleteTextView
    private lateinit var applyFiltersButton: MaterialButton
    private lateinit var resetFiltersButton: MaterialButton

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        
        initializeViews(view)
        setupAdapter()
        setupRecyclerView()
        setupSearchInput()
        setupFilterPanel()
        setupSortButton()
        observeViewModel()
        
        // Handle incoming navigation arguments
        handleNavigationArguments()
    }
    
    private fun handleNavigationArguments() {
        var hasPreSelectedFilters = false
        
        // Handle pre-selected genre
        args.preSelectedGenre?.let { genreName ->
            Timber.d("Pre-selecting genre: $genreName")
            applyGenreFilter(genreName)
            hasPreSelectedFilters = true
        }
        
        // Handle pre-selected year (-1 means no year was pre-selected)
        if (args.preSelectedYear != -1) {
            val year = args.preSelectedYear
            Timber.d("Pre-selecting year: $year")
            applyYearFilter(year)
            hasPreSelectedFilters = true
        }
        
        // If we have any pre-selected filters, expand the filter panel and automatically apply the search
        if (hasPreSelectedFilters) {
            viewModel.toggleFilters()
            
            // Automatically apply the search after a short delay to ensure filters are set
            lifecycleScope.launch {
                kotlinx.coroutines.delay(100) // Small delay to ensure filters are properly set
                viewModel.applySearch()
                Timber.d("Auto-applying search with pre-selected filters")
            }
        }
    }
    
    private fun applyGenreFilter(genreName: String) {
        // We need to find the genre ID by name and add it to filters
        lifecycleScope.launch {
            try {
                val availableGenres = viewModel.getAvailableGenres()
                val matchingGenre = availableGenres.find { it.name.equals(genreName, ignoreCase = true) }
                
                if (matchingGenre != null) {
                    viewModel.addGenreFilter(matchingGenre.id)
                    Timber.d("Applied genre filter: ${matchingGenre.name} (ID: ${matchingGenre.id})")
                } else {
                    Timber.w("Could not find genre with name: $genreName")
                }
            } catch (e: Exception) {
                Timber.e(e, "Failed to apply genre filter: $genreName")
            }
        }
    }
    
    private fun applyYearFilter(year: Int) {
        // Set the year range to the specific year
        val range = year..year
        viewModel.updateYearRange(range)
        Timber.d("Applied year filter: $year")
    }

    private fun initializeViews(view: View) {
        // Main UI components
        searchInput = view.findViewById(R.id.searchInput)
        filterButton = view.findViewById(R.id.filterButton)
        sortButton = view.findViewById(R.id.sortButton)
        filterPanel = view.findViewById(R.id.filterPanel)
        searchResultsRecycler = view.findViewById(R.id.searchResultsRecycler)
        loadingProgress = view.findViewById(R.id.loadingProgress)
        emptyState = view.findViewById(R.id.emptyState)
        errorState = view.findViewById(R.id.errorState)
        errorMessage = view.findViewById(R.id.errorMessage)
        retryButton = view.findViewById(R.id.retryButton)

        // Filter components  
        minYearInput = view.findViewById(R.id.minYearInput)
        maxYearInput = view.findViewById(R.id.maxYearInput)
        minLengthInput = view.findViewById(R.id.minLengthInput)
        maxLengthInput = view.findViewById(R.id.maxLengthInput)
        genresChipGroup = view.findViewById(R.id.genresChipGroup)
        streamingProvidersChipGroup = view.findViewById(R.id.streamingProvidersChipGroup)
        addGenreButton = view.findViewById(R.id.addGenreButton)
        addStreamingProviderButton = view.findViewById(R.id.addStreamingProviderButton)
        countriesChipGroup = view.findViewById(R.id.countriesChipGroup)
        addCountryButton = view.findViewById(R.id.addCountryButton)

        watchedFilterDropdown = view.findViewById(R.id.watchedFilterDropdown)
        applyFiltersButton = view.findViewById(R.id.applyFiltersButton)
        resetFiltersButton = view.findViewById(R.id.resetFiltersButton)
    }

    private fun setupAdapter() {
        val movieClickHandler = { movie: Movie ->
            Timber.d("Navigating to detail for movie: ${movie.title}")
            try {
                // Navigate directly to detail fragment with movie ID
                val bundle = Bundle().apply {
                    putInt("movieId", movie.id)
                }
                findNavController().navigate(R.id.detailFragment, bundle)
            } catch (e: Exception) {
                Timber.e(e, "Failed to navigate to detail screen")
            }
        }

        val toggleWatchedHandler = { movie: Movie ->
            Timber.d("Toggling watched status for movie: ${movie.title}")
            // Handle through existing MovieRepository via viewModel if needed
        }

        val isWatchedChecker = { movieId: Int ->
            // This would need to be connected to watched status checking
            false // Placeholder
        }

        searchAdapter = SearchMoviesAdapter(movieClickHandler, toggleWatchedHandler, isWatchedChecker)
    }

    private fun setupRecyclerView() {
        searchResultsRecycler.layoutManager = LinearLayoutManager(requireContext())
        searchResultsRecycler.adapter = searchAdapter.withLoadStateHeaderAndFooter(
            header = LoadStateAdapter { searchAdapter.retry() },
            footer = LoadStateAdapter { searchAdapter.retry() }
        )

        // Handle load states
        searchAdapter.addLoadStateListener { loadState ->
            val isLoading = loadState.source.refresh is LoadState.Loading
            val isError = loadState.source.refresh is LoadState.Error
            val isEmpty = loadState.source.refresh is LoadState.NotLoading && searchAdapter.itemCount == 0

            loadingProgress.isVisible = isLoading
            errorState.isVisible = isError
            emptyState.isVisible = isEmpty && !isLoading && !isError
            searchResultsRecycler.isVisible = !isLoading && !isError && !isEmpty

            // Handle error message
            if (isError) {
                val errorState = loadState.source.refresh as LoadState.Error
                errorMessage.text = errorState.error.localizedMessage ?: "An error occurred"
            }
        }
    }

    private fun setupSearchInput() {
        searchInput.addTextChangedListener { text ->
            viewModel.updateSearchText(text?.toString() ?: "")
        }

        // Handle search button click on keyboard
        searchInput.setOnEditorActionListener { _, _, _ ->
            viewModel.applySearch()
            // Scroll to top when search is applied
            searchResultsRecycler.scrollToPosition(0)
            true
        }
    }

    private fun setupFilterPanel() {
        // Filter panel toggle
        filterButton.setOnClickListener {
            viewModel.toggleFilters()
        }

        // Year range inputs
        setupYearRangeInputs()
        
        // Length range inputs
        setupLengthRangeInputs()
        
        // Genre, streaming, and country selection
        setupGenreSelection()
        setupStreamingProviderSelection()
        setupCountrySelection()
        
        // Dropdown setups
        setupDropdowns()
        
        // Filter action buttons
        applyFiltersButton.setOnClickListener {
            viewModel.applySearch()
        }
        
        resetFiltersButton.setOnClickListener {
            resetAllFilters()
        }
    }

    private fun setupYearRangeInputs() {
        minYearInput.addTextChangedListener { text ->
            updateYearRange()
        }
        
        maxYearInput.addTextChangedListener { text ->
            updateYearRange()
        }
    }
    
    private fun updateYearRange() {
        val minText = minYearInput.text?.toString()?.trim()
        val maxText = maxYearInput.text?.toString()?.trim()
        
        val minYear = minText?.toIntOrNull()
        val maxYear = maxText?.toIntOrNull()
        
        val range = if (minYear != null && maxYear != null) {
            minYear..maxYear
        } else if (minYear != null) {
            minYear..2030
        } else if (maxYear != null) {
            1900..maxYear
        } else {
            null // No range if both are empty
        }
        
        viewModel.updateYearRange(range)
    }

    private fun setupLengthRangeInputs() {
        minLengthInput.addTextChangedListener { text ->
            updateLengthRange()
        }
        
        maxLengthInput.addTextChangedListener { text ->
            updateLengthRange()
        }
    }
    
    private fun updateLengthRange() {
        val minText = minLengthInput.text?.toString()?.trim()
        val maxText = maxLengthInput.text?.toString()?.trim()
        
        val minLength = minText?.toIntOrNull()
        val maxLength = maxText?.toIntOrNull()
        
        val range = if (minLength != null && maxLength != null) {
            minLength..maxLength
        } else if (minLength != null) {
            minLength..300
        } else if (maxLength != null) {
            30..maxLength
        } else {
            null // No range if both are empty
        }
        
        viewModel.updateLengthRange(range)
    }

    private fun setupGenreSelection() {
        addGenreButton.setOnClickListener {
            showGenreSelectionDialog()
        }
    }
    
    private fun setupStreamingProviderSelection() {
        addStreamingProviderButton.setOnClickListener {
            showStreamingProviderSelectionDialog()
        }
    }
    
    private fun setupCountrySelection() {
        addCountryButton.setOnClickListener {
            showCountrySelectionDialog()
        }
    }

    private fun setupDropdowns() {
        // Watched Filter dropdown
        val watchedOptions = arrayOf("All Movies", "Only Watched", "Only Unwatched")
        val watchedAdapter = ArrayAdapter(requireContext(), android.R.layout.simple_dropdown_item_1line, watchedOptions)
        watchedFilterDropdown.setAdapter(watchedAdapter)
        watchedFilterDropdown.setOnItemClickListener { _, _, position, _ ->
            val watchedFilter = when (position) {
                0 -> WatchedFilter.ALL_MOVIES
                1 -> WatchedFilter.ONLY_WATCHED
                2 -> WatchedFilter.ONLY_UNWATCHED
                else -> WatchedFilter.ALL_MOVIES
            }
            viewModel.updateWatchedFilter(watchedFilter)
        }
    }

    private fun setupSortButton() {
        sortButton.setOnClickListener {
            showSortDialog()
        }
    }

    private fun observeViewModel() {
        // Observe search results
        viewLifecycleOwner.lifecycleScope.launch {
            viewModel.searchResults.collectLatest { pagingData ->
                searchAdapter.submitData(pagingData)
                // Scroll to top when new search results arrive
                searchResultsRecycler.scrollToPosition(0)
            }
        }

        // Observe filter panel visibility
        viewLifecycleOwner.lifecycleScope.launch {
            viewModel.isFiltersExpanded.collectLatest { isExpanded ->
                filterPanel.isVisible = isExpanded
            }
        }

        // Observe available genres for dynamic chip creation 
        // This is handled in updateFilterUI now

        // Observe current filters
        viewLifecycleOwner.lifecycleScope.launch {
            viewModel.filters.collectLatest { filters ->
                updateFilterUI(filters)
            }
        }

        // Observe error messages
        viewLifecycleOwner.lifecycleScope.launch {
            viewModel.errorMessage.collectLatest { error ->
                error?.let {
                    // Could show toast or snackbar
                    Timber.e("Search error: $it")
                }
            }
        }

        // Retry button
        retryButton.setOnClickListener {
            searchAdapter.retry()
        }
    }

    private fun updateGenreChips(genreIds: List<Int>) {
        genresChipGroup.removeAllViews()
        lifecycleScope.launch {
            val availableGenres = viewModel.getAvailableGenres()
            genreIds.forEach { genreId ->
                val genre = availableGenres.find { it.id == genreId }
                if (genre != null) {
                    val chip = Chip(requireContext())
                    chip.text = genre.name
                    chip.isCheckable = true
                    chip.isCloseIconVisible = true
                    chip.setOnCloseIconClickListener {
                        viewModel.removeGenreFilter(genreId)
                    }
                    genresChipGroup.addView(chip)
                }
            }
        }
    }
    
    private fun updateStreamingProviderChips(providers: List<StreamingProvider>) {
        streamingProvidersChipGroup.removeAllViews()
        providers.forEach { provider ->
            val chip = Chip(requireContext())
            chip.text = provider.name
            chip.isCheckable = true
            chip.isCloseIconVisible = true
            chip.setOnCloseIconClickListener {
                viewModel.removeStreamingProviderFilter(provider.id)
            }
            streamingProvidersChipGroup.addView(chip)
        }
    }
    
    private fun updateCountryChips(countries: List<Country>) {
        countriesChipGroup.removeAllViews()
        countries.forEach { country ->
            val chip = Chip(requireContext())
            chip.text = country.name
            chip.isCheckable = true
            chip.isCloseIconVisible = true
            chip.setOnCloseIconClickListener {
                viewModel.removeCountryFilter(country.code)
            }
            countriesChipGroup.addView(chip)
        }
    }

    private fun updateFilterUI(filters: SearchFilters) {
        // Update UI components to reflect current filter state only when needed
        // Avoid updating text inputs that might be actively being edited by the user
        if (!minYearInput.isFocused) {
            val minYearText = filters.yearRange?.first?.toString() ?: ""
            if (minYearInput.text.toString() != minYearText) {
                minYearInput.setText(minYearText)
            }
        }
        
        if (!maxYearInput.isFocused) {
            val maxYearText = filters.yearRange?.last?.toString() ?: ""
            if (maxYearInput.text.toString() != maxYearText) {
                maxYearInput.setText(maxYearText)
            }
        }

        if (!minLengthInput.isFocused) {
            val minLengthText = filters.lengthRange?.first?.toString() ?: ""
            if (minLengthInput.text.toString() != minLengthText) {
                minLengthInput.setText(minLengthText)
            }
        }
        
        if (!maxLengthInput.isFocused) {
            val maxLengthText = filters.lengthRange?.last?.toString() ?: ""
            if (maxLengthInput.text.toString() != maxLengthText) {
                maxLengthInput.setText(maxLengthText)
            }
        }

        // Update streaming providers chips
        updateStreamingProviderChips(filters.streamingProviders)
        
        // Update genre chips  
        updateGenreChips(filters.genres)
        
        // Update country chips
        updateCountryChips(filters.countries)

        // Update dropdowns
        val watchedText = when (filters.watchedFilter) {
            WatchedFilter.ALL_MOVIES -> "All Movies"
            WatchedFilter.ONLY_WATCHED -> "Only Watched"
            WatchedFilter.ONLY_UNWATCHED -> "Only Unwatched"
        }
        watchedFilterDropdown.setText(watchedText, false)
    }

    private fun showGenreSelectionDialog() {
        lifecycleScope.launch {
            val availableGenres = viewModel.getAvailableGenres()
            val currentGenres = viewModel.filters.value.genres
            
            val genreNames = availableGenres.map { it.name }.toTypedArray()
            val checkedItems = availableGenres.map { currentGenres.contains(it.id) }.toBooleanArray()
            
            AlertDialog.Builder(requireContext())
                .setTitle("Select Genres")
                .setMultiChoiceItems(genreNames, checkedItems) { _: DialogInterface, which: Int, isChecked: Boolean ->
                    val genre = availableGenres[which]
                    if (isChecked) {
                        viewModel.addGenreFilter(genre.id)
                    } else {
                        viewModel.removeGenreFilter(genre.id)
                    }
                }
                .setPositiveButton("OK") { dialog: DialogInterface, _: Int ->
                    dialog.dismiss()
                }
                .show()
        }
    }
    
    private fun showStreamingProviderSelectionDialog() {
        lifecycleScope.launch {
            val availableProviders = viewModel.getAvailableStreamingProviders()
            val currentProviders = viewModel.filters.value.streamingProviders
            
            val providerNames = availableProviders.map { it.name }.toTypedArray()
            val checkedItems = availableProviders.map { provider -> 
                currentProviders.any { it.id == provider.id } 
            }.toBooleanArray()
            
            AlertDialog.Builder(requireContext())
                .setTitle("Select Streaming Services")
                .setMultiChoiceItems(providerNames, checkedItems) { _: DialogInterface, which: Int, isChecked: Boolean ->
                    val provider = availableProviders[which]
                    if (isChecked) {
                        viewModel.addStreamingProviderFilter(provider)
                    } else {
                        viewModel.removeStreamingProviderFilter(provider.id)
                    }
                }
                .setPositiveButton("OK") { dialog: DialogInterface, _: Int ->
                    dialog.dismiss()
                }
                .show()
        }
    }
    
    private fun showCountrySelectionDialog() {
        val availableCountries = Country.getPopularCountries()
        val currentCountries = viewModel.filters.value.countries
        
        val countryNames = availableCountries.map { it.name }.toTypedArray()
        val checkedItems = availableCountries.map { country -> 
            currentCountries.any { it.code == country.code } 
        }.toBooleanArray()
        
        AlertDialog.Builder(requireContext())
            .setTitle("Select Countries")
            .setMultiChoiceItems(countryNames, checkedItems) { _: DialogInterface, which: Int, isChecked: Boolean ->
                val country = availableCountries[which]
                if (isChecked) {
                    viewModel.addCountryFilter(country)
                } else {
                    viewModel.removeCountryFilter(country.code)
                }
            }
            .setPositiveButton("OK") { dialog: DialogInterface, _: Int ->
                dialog.dismiss()
            }
            .show()
    }

    private fun showSortDialog() {
        val dialogView = layoutInflater.inflate(R.layout.dialog_sort, null)
        val currentSorting = viewModel.sorting.value
        
        // Find all buttons
        val descendingButton = dialogView.findViewById<MaterialButton>(R.id.descendingButton)
        val ascendingButton = dialogView.findViewById<MaterialButton>(R.id.ascendingButton)
        val releaseDateButton = dialogView.findViewById<MaterialButton>(R.id.releaseDateButton)
        val lengthButton = dialogView.findViewById<MaterialButton>(R.id.lengthButton)
        val popularityButton = dialogView.findViewById<MaterialButton>(R.id.popularityButton)
        val revenueButton = dialogView.findViewById<MaterialButton>(R.id.revenueButton)
        
        // Set initial states based on current sorting
        descendingButton.isChecked = currentSorting.order == SortOrder.DESCENDING
        ascendingButton.isChecked = currentSorting.order == SortOrder.ASCENDING
        
        releaseDateButton.isChecked = currentSorting.criteria == SortCriteria.RELEASE_DATE
        lengthButton.isChecked = currentSorting.criteria == SortCriteria.LENGTH
        popularityButton.isChecked = currentSorting.criteria == SortCriteria.POPULARITY
        revenueButton.isChecked = currentSorting.criteria == SortCriteria.REVENUE
        
        // Order toggle logic (only one can be selected)
        descendingButton.setOnClickListener {
            descendingButton.isChecked = true
            ascendingButton.isChecked = false
        }
        
        ascendingButton.setOnClickListener {
            ascendingButton.isChecked = true 
            descendingButton.isChecked = false
        }
        
        // Criteria selection logic (only one can be selected)
        val criteriaButtons = listOf(releaseDateButton, lengthButton, popularityButton, revenueButton)
        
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
            .setView(dialogView)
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
    
    private fun updateCriteriaSelection(buttons: List<MaterialButton>, selectedButton: MaterialButton) {
        buttons.forEach { button ->
            button.isChecked = button == selectedButton
        }
    }
    
    private fun resetAllFilters() {
        // Clear input fields
        minYearInput.setText("")
        maxYearInput.setText("")
        minLengthInput.setText("")
        maxLengthInput.setText("")
        
        // Reset dropdowns
        watchedFilterDropdown.setText("All Movies", false)
        
        // Clear the view model filters
        viewModel.clearFilters()
    }
}