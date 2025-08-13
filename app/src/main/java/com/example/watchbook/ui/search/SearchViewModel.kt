package com.example.watchbook.ui.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.paging.PagingData
import androidx.paging.cachedIn
import androidx.paging.map
import com.example.watchbook.domain.model.*
import com.example.watchbook.domain.repository.SearchRepository
import com.example.watchbook.domain.repository.MovieRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import timber.log.Timber
import javax.inject.Inject

@HiltViewModel
class SearchViewModel @Inject constructor(
    private val searchRepository: SearchRepository,
    private val movieRepository: MovieRepository
) : ViewModel() {

    // Current search query state
    private val _searchQuery = MutableStateFlow(SearchQuery())
    val searchQuery: StateFlow<SearchQuery> = _searchQuery

    // Search text input
    private val _searchText = MutableStateFlow("")
    val searchText: StateFlow<String> = _searchText

    // Filter states
    private val _filters = MutableStateFlow(SearchFilters())
    val filters: StateFlow<SearchFilters> = _filters

    // Sorting state
    private val _sorting = MutableStateFlow(SearchSorting())
    val sorting: StateFlow<SearchSorting> = _sorting

    // UI states
    private val _isFiltersExpanded = MutableStateFlow(false)
    val isFiltersExpanded: StateFlow<Boolean> = _isFiltersExpanded
    private val _isSortExpanded = MutableStateFlow(false)
    val isSortExpanded: StateFlow<Boolean> = _isSortExpanded

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading

    // Available options for filters
    private val _availableGenres = MutableStateFlow<List<Genre>>(emptyList())
    val availableGenres: StateFlow<List<Genre>> = _availableGenres

    private val _availableStreamingProviders = MutableStateFlow<List<StreamingProvider>>(emptyList())
    val availableStreamingProviders: StateFlow<List<StreamingProvider>> = _availableStreamingProviders

    private val _availableMovieStatuses = MutableStateFlow<List<MovieStatus>>(
        listOf(MovieStatus.FAVOURITE, MovieStatus.WATCHED, MovieStatus.WILL_WATCH, MovieStatus.NOT_INTERESTED)
    )
    val availableMovieStatuses: StateFlow<List<MovieStatus>> = _availableMovieStatuses

    // Error state
    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage

    /** Reactive search results that update when search query changes */
    @OptIn(ExperimentalCoroutinesApi::class, kotlinx.coroutines.FlowPreview::class)
    val searchResults: Flow<PagingData<Movie>> = _searchQuery
        .debounce(300)
        .distinctUntilChanged()
        .flatMapLatest { query ->
            Timber.d("Executing search for: $query")
            _isLoading.value = true
            
            // Add timeout to prevent loading from getting stuck
            viewModelScope.launch {
                delay(10000) // 10 second timeout
                if (_isLoading.value) {
                    Timber.w("Search timeout reached, forcing loading to false")
                    _isLoading.value = false
                }
            }
            
            try {
                searchRepository.searchMovies(query)
                    .cachedIn(viewModelScope)
                    .onStart { 
                        Timber.d("Search started for query: $query")
                    }
                    .onCompletion { 
                        Timber.d("Search completed for query: $query")
                        _isLoading.value = false
                    }
                    .catch { e ->
                        Timber.e(e, "Search failed for query: $query")
                        _isLoading.value = false
                        throw e
                    }
            } catch (e: Exception) {
                Timber.e(e, "Search failed for query: $query")
                _isLoading.value = false
                throw e
            }
        }

    init {
        loadInitialData()
        
        // Initialize with popular movies
        updateSearchQuery()
    }

    /** Update search text */
    fun updateSearchText(text: String) {
        _searchText.value = text
        updateSearchQuery()
    }

    /** Update filters */
    fun updateFilters(newFilters: SearchFilters) {
        Timber.d("Updating filters: $newFilters")
        _filters.value = newFilters
        updateSearchQuery()
    }

    /** Update sorting */
    fun updateSorting(newSorting: SearchSorting) {
        _sorting.value = newSorting
        updateSearchQuery()
    }

    /** Toggle filter panel visibility */
    fun toggleFilters() {
        _isFiltersExpanded.value = !_isFiltersExpanded.value
        if (_isFiltersExpanded.value) {
            // Close sort if opening filters
            _isSortExpanded.value = false
        }
    }

    /** Toggle sort panel visibility */
    fun toggleSort() {
        _isSortExpanded.value = !_isSortExpanded.value
        if (_isSortExpanded.value) {
            // Close filters if opening sort
            _isFiltersExpanded.value = false
        }
    }

    /** Clear all filters */
    fun clearFilters() {
        Timber.d("Clearing all filters")
        _filters.value = SearchFilters()
        _isLoading.value = false // Reset loading state when clearing filters
        updateSearchQuery()
    }

    /** Clear search text */
    fun clearSearch() {
        _searchText.value = ""
        updateSearchQuery()
    }

    /** Apply current search and filters */
    fun applySearch() {
        updateSearchQuery()
        _isFiltersExpanded.value = false
    }

    /** Apply current sorting from panel */
    fun applySort() {
        updateSearchQuery()
        _isSortExpanded.value = false
    }

    /** Quick filter functions */
    fun addGenreFilter(genreId: Int) {
        val currentGenres = _filters.value.genres.toMutableList()
        if (!currentGenres.contains(genreId)) {
            currentGenres.add(genreId)
            updateFilters(_filters.value.copy(genres = currentGenres))
        }
    }

    fun removeGenreFilter(genreId: Int) {
        val currentGenres = _filters.value.genres.toMutableList()
        if (currentGenres.remove(genreId)) {
            updateFilters(_filters.value.copy(genres = currentGenres))
        }
    }

    fun toggleStreamingProvider(provider: StreamingProvider) {
        val currentProviders = _filters.value.streamingProviders.toMutableList()
        if (currentProviders.contains(provider)) {
            currentProviders.remove(provider)
        } else {
            currentProviders.add(provider)
        }
        updateFilters(_filters.value.copy(streamingProviders = currentProviders))
    }
    
    fun toggleWatched(movie: Movie) {
        viewModelScope.launch {
            try {
                val newStatus = movieRepository.toggleWatchedStatus(movie.id)
                Timber.d("Toggled watched status for ${movie.title}: $newStatus")
                
                // Refresh the search results to reflect the status change
                // This will trigger a new search with updated movie statuses
                updateSearchQuery()
            } catch (e: Exception) {
                Timber.e(e, "Failed to toggle watched status for ${movie.title}")
            }
        }
    }

    // Enhanced method to set specific watch state
    fun setMovieWatchState(movie: Movie, watchState: com.example.watchbook.domain.model.WatchState) {
        viewModelScope.launch {
            try {
                val success = movieRepository.setMovieWatchState(movie.id, watchState)
                if (success) {
                    Timber.d("Successfully set ${movie.title} to $watchState")
                    
                    // Refresh the search results to reflect the status change
                    updateSearchQuery()
                } else {
                    Timber.w("Failed to set ${movie.title} to $watchState")
                }
            } catch (e: Exception) {
                Timber.e(e, "Error setting watch state for ${movie.title}")
            }
        }
    }

    fun addStreamingProviderFilter(provider: StreamingProvider) {
        val currentProviders = _filters.value.streamingProviders.toMutableList()
        if (!currentProviders.any { it.id == provider.id }) {
            currentProviders.add(provider)
            updateFilters(_filters.value.copy(streamingProviders = currentProviders))
        }
    }
    
    fun removeStreamingProviderFilter(providerId: Int) {
        val currentProviders = _filters.value.streamingProviders.toMutableList()
        currentProviders.removeAll { it.id == providerId }
        updateFilters(_filters.value.copy(streamingProviders = currentProviders))
    }

    fun  updateYearRange(range: IntRange?) {
        updateFilters(_filters.value.copy(yearRange = range))
    }

    fun updateLengthRange(range: IntRange?) {
        updateFilters(_filters.value.copy(lengthRange = range))
    }

    fun addCountryFilter(country: Country) {
        val currentCountries = _filters.value.countries.toMutableList()
        if (!currentCountries.any { it.code == country.code }) {
            currentCountries.add(country)
            updateFilters(_filters.value.copy(countries = currentCountries))
        }
    }

    fun removeCountryFilter(countryCode: String) {
        val currentCountries = _filters.value.countries.toMutableList()
        if (currentCountries.removeAll { it.code == countryCode }) {
            updateFilters(_filters.value.copy(countries = currentCountries))
        }
    }



    fun addMovieStatusFilter(status: MovieStatus) {
        val currentFilters = _filters.value
        val newStatuses = currentFilters.selectedMovieStatuses.toMutableSet()
        // If "all" were previously selected, and we add one, it means we are now specifically selecting.
        // However, the common UX is that if "all" are selected, adding one doesn't change from "all"
        // unless you are in a dedicated selection UI.
        // For chip dismissal, remove is more direct. For adding from a dialog, add is direct.

        // If your default is ALL selected, adding one might not make sense unless you clear others.
        // It's more typical to REMOVE a status to DE-SELECT it from the "all selected" default.
        // Or, if you have a dialog, the dialog would set the *entire* new set of selected statuses.

        // Let's assume for now these are called from a selection dialog or for chip management
        if (newStatuses.add(status)) { // Add if not already present
            updateFilters(currentFilters.copy(selectedMovieStatuses = newStatuses))
        }
    }

    fun removeMovieStatusFilter(status: MovieStatus) {
        val currentFilters = _filters.value
        val newStatuses = currentFilters.selectedMovieStatuses.toMutableSet()
        if (newStatuses.remove(status)) {
            // Allow empty set - don't force reset to all statuses
            updateFilters(currentFilters.copy(selectedMovieStatuses = newStatuses))
            Timber.d("Removed movie status filter: $status. Remaining filters: $newStatuses")
        }
    }

    // This is better if you have a dialog where user confirms their full selection
    fun setMovieStatusFilters(statuses: Set<MovieStatus>) {
        updateFilters(_filters.value.copy(selectedMovieStatuses = statuses))
    }

    // Toggle might be useful if clicking a chip in a "current filters" display area
    // directly toggles its presence, and if it's the last one, it resets to "all".
    fun toggleMovieStatusFilter(status: MovieStatus) {
        val currentFilters = _filters.value
        var newStatuses = currentFilters.selectedMovieStatuses.toMutableSet()

        if (newStatuses.contains(status)) {
            newStatuses.remove(status)
            // Allow empty set - don't force reset to all statuses
        } else {
            newStatuses.add(status)
        }
        
        Timber.d("Toggling movie status filter: $status. Current filters: $newStatuses")
        // Reset loading state before updating filters to prevent stuck loading
        _isLoading.value = false
        updateFilters(currentFilters.copy(selectedMovieStatuses = newStatuses))
        Timber.d("Toggled movie status filter: $status. Current filters: $newStatuses")
    }


    /** Clear error message */
    fun clearError() {
        _errorMessage.value = null
    }
    
    /** Get a human-readable description of current movie status filters */
    fun getMovieStatusFilterDescription(): String {
        val statuses = _filters.value.selectedMovieStatuses
        return when {
            statuses.isEmpty() -> "Showing all movies (no status filter)"
            statuses.size == 1 -> "Showing only ${statuses.first().displayName} movies"
            statuses.size == 2 -> "Showing ${statuses.first().displayName} and ${statuses.last().displayName} movies"
            else -> "Showing ${statuses.size} specific movie statuses"
        }
    }
    
    /** Debug: Log current filter state */
    fun logCurrentFilterState() {
        val filters = _filters.value
        Timber.d("Current filter state:")
        Timber.d("  - Movie statuses: ${filters.selectedMovieStatuses}")
        Timber.d("  - Genres: ${filters.genres}")
        Timber.d("  - Countries: ${filters.countries}")
        Timber.d("  - Year range: ${filters.yearRange}")
        Timber.d("  - Length range: ${filters.lengthRange}")
    }

    private fun updateSearchQuery() {
        val query = SearchQuery(
            text = _searchText.value.takeIf { it.isNotBlank() },
            filters = _filters.value,
            sorting = _sorting.value
        )
        Timber.d("Updating search query: $query")
        
        // Don't reset loading state here - let the flow handle it
        // This prevents the loading state from flickering
        
        _searchQuery.value = query
    }

    private fun loadInitialData() {
        viewModelScope.launch {
            try {
                // Load available genres
                val genres = searchRepository.getAvailableGenres()
                _availableGenres.value = genres
                Timber.d("Loaded ${genres.size} available genres")
                
                // Load available streaming providers
                val providers = searchRepository.getAvailableStreamingProviders()
                _availableStreamingProviders.value = providers
                Timber.d("Loaded ${providers.size} available streaming providers")
                
            } catch (e: Exception) {
                Timber.e(e, "Failed to load initial search data")
                _errorMessage.value = "Failed to load search options"
            }
        }
    }
    
    suspend fun getAvailableGenres(): List<Genre> {
        return try {
            searchRepository.getAvailableGenres()
        } catch (e: Exception) {
            Timber.e(e, "Failed to load genres")
            emptyList()
        }
    }
    
    suspend fun getAvailableStreamingProviders(): List<StreamingProvider> {
        return try {
            searchRepository.getAvailableStreamingProviders()
        } catch (e: Exception) {
            Timber.e(e, "Failed to load streaming providers")
            emptyList()
        }
    }
    
    /** Get count of available streaming providers for UI logic */
    fun getAvailableStreamingProvidersCount(): Int {
        return _availableStreamingProviders.value.size
    }
    
    /** Get count of available movie statuses for UI logic */
    fun getAvailableMovieStatusesCount(): Int {
        return _availableMovieStatuses.value.size
    }
    
    /** Get count of available genres for UI logic */
    fun getAvailableGenresCount(): Int {
        return _availableGenres.value.size
    }
    
    /** Get count of available countries for UI logic */
    fun getAvailableCountriesCount(): Int {
        return Country.getPopularCountries().size
    }
    
    /** Force reset loading state if it gets stuck */
    fun resetLoadingState() {
        Timber.d("Manually resetting loading state")
        _isLoading.value = false
    }
    
    /** Reset search and loading state completely */
    fun resetSearch() {
        Timber.d("Resetting search completely")
        _isLoading.value = false
        _searchQuery.value = SearchQuery()
        _searchText.value = ""
        _filters.value = SearchFilters()
        _sorting.value = SearchSorting()
    }
}
