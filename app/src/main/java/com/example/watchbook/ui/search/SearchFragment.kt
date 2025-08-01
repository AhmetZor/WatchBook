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
    private lateinit var countryDropdown: AutoCompleteTextView
    private lateinit var includeAdultDropdown: AutoCompleteTextView
    private lateinit var includeWatchedDropdown: AutoCompleteTextView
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
        countryDropdown = view.findViewById(R.id.countryDropdown)
        includeAdultDropdown = view.findViewById(R.id.includeAdultDropdown)
        includeWatchedDropdown = view.findViewById(R.id.includeWatchedDropdown)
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
        
        // Genre and streaming selection
        setupGenreSelection()
        setupStreamingProviderSelection()
        
        // Dropdown setups
        setupDropdowns()
        
        // Filter action buttons
        applyFiltersButton.setOnClickListener {
            viewModel.applySearch()
        }
        
        resetFiltersButton.setOnClickListener {
            viewModel.clearFilters()
        }
    }

    private fun setupYearRangeInputs() {
        minYearInput.addTextChangedListener { text ->
            val minYear = text?.toString()?.toIntOrNull() ?: 2000
            val maxYear = maxYearInput.text?.toString()?.toIntOrNull() ?: 2024
            viewModel.updateYearRange(minYear..maxYear)
        }
        
        maxYearInput.addTextChangedListener { text ->
            val minYear = minYearInput.text?.toString()?.toIntOrNull() ?: 2000
            val maxYear = text?.toString()?.toIntOrNull() ?: 2024
            viewModel.updateYearRange(minYear..maxYear)
        }
    }

    private fun setupLengthRangeInputs() {
        minLengthInput.addTextChangedListener { text ->
            val minLength = text?.toString()?.toIntOrNull() ?: 90
            val maxLength = maxLengthInput.text?.toString()?.toIntOrNull() ?: 180
            viewModel.updateLengthRange(minLength..maxLength)
        }
        
        maxLengthInput.addTextChangedListener { text ->
            val minLength = minLengthInput.text?.toString()?.toIntOrNull() ?: 90
            val maxLength = text?.toString()?.toIntOrNull() ?: 180
            viewModel.updateLengthRange(minLength..maxLength)
        }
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

    private fun setupDropdowns() {
        // Country dropdown
        val countries = Country.getPopularCountries()
        val countryNames = countries.map { it.name }.toTypedArray()
        val countryAdapter = ArrayAdapter(requireContext(), android.R.layout.simple_dropdown_item_1line, countryNames)
        countryDropdown.setAdapter(countryAdapter)
        countryDropdown.setOnItemClickListener { _, _, position, _ ->
            val selectedCountry = countries[position]
            viewModel.updateCountry(selectedCountry.code)
        }

        // Include Adult dropdown
        val adultOptions = arrayOf("Yes", "No")
        val adultAdapter = ArrayAdapter(requireContext(), android.R.layout.simple_dropdown_item_1line, adultOptions)
        includeAdultDropdown.setAdapter(adultAdapter)
        includeAdultDropdown.setOnItemClickListener { _, _, position, _ ->
            viewModel.updateIncludeAdult(position == 0)
        }

        // Include Watched dropdown
        val watchedOptions = arrayOf("Yes", "No")
        val watchedAdapter = ArrayAdapter(requireContext(), android.R.layout.simple_dropdown_item_1line, watchedOptions)
        includeWatchedDropdown.setAdapter(watchedAdapter)
        includeWatchedDropdown.setOnItemClickListener { _, _, position, _ ->
            viewModel.updateIncludeWatched(position == 0)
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

    private fun updateFilterUI(filters: SearchFilters) {
        // Update UI components to reflect current filter state
        filters.yearRange?.let { range ->
            minYearInput.setText(range.first.toString())
            maxYearInput.setText(range.last.toString())
        }

        filters.lengthRange?.let { range ->
            minLengthInput.setText(range.first.toString())
            maxLengthInput.setText(range.last.toString())
        }

        // Update streaming providers chips
        updateStreamingProviderChips(filters.streamingProviders)
        
        // Update genre chips  
        updateGenreChips(filters.genres)

        // Update dropdowns
        filters.country?.let { countryCode ->
            val country = Country.getPopularCountries().find { it.code == countryCode }
            countryDropdown.setText(country?.name ?: countryCode, false)
        }

        includeAdultDropdown.setText(if (filters.includeAdult) "Yes" else "No", false)
        includeWatchedDropdown.setText(if (filters.includeWatched) "Yes" else "No", false)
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

    private fun showSortDialog() {
        // This would show a dialog with sorting options
        val sortOptions = SortCriteria.values().map { it.displayName }.toTypedArray()
        val orderOptions = SortOrder.values().map { it.displayName }.toTypedArray()
        
        // For now, just cycle through sort options
        val currentSorting = viewModel.sorting.value
        val nextCriteria = when (currentSorting.criteria) {
            SortCriteria.POPULARITY -> SortCriteria.RELEASE_DATE
            SortCriteria.RELEASE_DATE -> SortCriteria.VOTE_AVERAGE
            SortCriteria.VOTE_AVERAGE -> SortCriteria.REVENUE
            SortCriteria.REVENUE -> SortCriteria.LENGTH
            SortCriteria.LENGTH -> SortCriteria.POPULARITY
        }
        
        viewModel.updateSorting(SearchSorting(nextCriteria, currentSorting.order))
    }
}