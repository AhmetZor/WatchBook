package com.example.watchbook.ui.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.paging.PagingData
import androidx.paging.cachedIn
import com.example.watchbook.domain.model.*
import com.example.watchbook.domain.repository.SearchRepository
import com.example.watchbook.domain.repository.GenresRepository
import com.example.watchbook.domain.repository.MovieRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import timber.log.Timber
import javax.inject.Inject

@HiltViewModel
class SearchViewModel @Inject constructor(
    private val searchRepository: SearchRepository,
    private val movieRepository: MovieRepository,
    private val genresRepository: GenresRepository
) : ViewModel() {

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

    // Search query and text state
    private val _searchText: MutableStateFlow<String> = MutableStateFlow("")
    private val _searchQuery: MutableStateFlow<SearchQuery> = MutableStateFlow(SearchQuery())
    val searchQuery: StateFlow<SearchQuery> = _searchQuery

    // Error message for UI feedback
    private val _errorMessage: MutableStateFlow<String?> = MutableStateFlow(null)
    val errorMessage: StateFlow<String?> = _errorMessage

    // Available options for filters
    private val _availableGenres = MutableStateFlow<List<Genre>>(emptyList())
    val availableGenres: StateFlow<List<Genre>> = _availableGenres

    private val _availableStreamingProviders = MutableStateFlow<List<StreamingProvider>>(emptyList())
    val availableStreamingProviders: StateFlow<List<StreamingProvider>> = _availableStreamingProviders

    private val _availableWatchStates = MutableStateFlow<List<WatchState>>(
        listOf(WatchState.FAVOURITE, WatchState.WATCHED, WatchState.WILL_WATCH, WatchState.NOT_INTERESTED)
    )
    val availableWatchStates: StateFlow<List<WatchState>> = _availableWatchStates

    // Scroll state preservation for RecyclerView (saved across view recreation)
    private var savedListLayoutManagerState: android.os.Parcelable? = null
    private var savedFirstVisiblePosition: Int = -1

    /** Reactive search results that update when search query changes */
    @OptIn(ExperimentalCoroutinesApi::class, kotlinx.coroutines.FlowPreview::class)
    val searchResults: Flow<PagingData<Movie>> = _searchQuery
        .debounce(300)
        .distinctUntilChanged()
        .flatMapLatest { query: SearchQuery ->
            Timber.d("Executing search for: $query")
            searchRepository.searchMovies(query)
                .onStart {
                    _isLoading.value = true
                    Timber.d("Search started for query: $query")
                }
                .onCompletion {
                    _isLoading.value = false
                    Timber.d("Search completed for query: $query")
                }
                .catch { e ->
                    _isLoading.value = false
                    Timber.e(e, "Search failed for query: $query")
                    throw e
                }
        }
        .cachedIn(viewModelScope)

    init {
        loadInitialData()
        
        // Initialize with popular movies
        updateSearchQuery()
    }

    // region Scroll state save/restore
    fun saveListLayoutManagerState(state: android.os.Parcelable?) {
        savedListLayoutManagerState = state
    }

    fun getSavedListLayoutManagerState(): android.os.Parcelable? = savedListLayoutManagerState

    fun saveFirstVisiblePosition(position: Int) {
        savedFirstVisiblePosition = position
    }

    fun getSavedFirstVisiblePosition(): Int = savedFirstVisiblePosition
    // endregion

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

    // Enhanced method to set specific watch state
    fun setMovieWatchState(movie: Movie, watchState: WatchState) {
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


    fun removeCountryFilter(countryCode: String) {
        val currentCountries = _filters.value.countries.toMutableList()
        if (currentCountries.removeAll { it.code == countryCode }) {
            updateFilters(_filters.value.copy(countries = currentCountries))
        }
    }

    fun removeMovieStatusFilter(status: WatchState) {
        val currentFilters = _filters.value
        val newStatuses = currentFilters.selectedWatchStates.toMutableSet()
        if (newStatuses.remove(status)) {
            // Allow empty set - don't force reset to all statuses
            updateFilters(currentFilters.copy(selectedWatchStates = newStatuses))
            Timber.d("Removed movie status filter: $status. Remaining filters: $newStatuses")
        }
    }

    // Aliases for updated UI calls
    fun removeWatchStateFilter(state: WatchState) = removeMovieStatusFilter(state)

    // This is better if you have a dialog where user confirms their full selection
    fun setMovieStatusFilters(statuses: Set<WatchState>) {
        updateFilters(_filters.value.copy(selectedWatchStates = statuses))
    }

    // Alias for updated UI call
    fun setWatchStateFilters(states: Set<WatchState>) = setMovieStatusFilters(states)

    private fun updateSearchQuery() {
        val searchTextValue = _searchText.value
        val query = SearchQuery(
            text = if (searchTextValue.isNotBlank()) searchTextValue else null,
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
                // Load available genres from repository
                val genres = try {
                    genresRepository.getAllGenres()
                } catch (e: Exception) {
                    Timber.w(e, "Failed to fetch genres in loadInitialData; defaulting to empty list")
                    emptyList()
                }
                _availableGenres.value = genres
                Timber.d("Loaded ${genres.size} available genres")
                
                // Load available streaming providers
                val providers = StreamingProvider.getPopularProviders()
                _availableStreamingProviders.value = providers
                Timber.d("Loaded ${providers.size} available streaming providers")
                
            } catch (e: Exception) {
                Timber.e(e, "Failed to load initial search data")
                _errorMessage.value = "Failed to load search options"
            }
        }
    }
    
    suspend fun getAvailableGenres(): List<Genre> {
        // If not loaded yet, fetch synchronously here to ensure callers (like pre-selected genre handling)
        // can proceed reliably.
        if (_availableGenres.value.isEmpty()) {
            return try {
                val genres = genresRepository.getAllGenres()
                _availableGenres.value = genres
                genres
            } catch (e: Exception) {
                Timber.e(e, "getAvailableGenres: failed to fetch genres")
                emptyList()
            }
        }
        return _availableGenres.value
    }
    
    fun getAvailableStreamingProviders(): List<StreamingProvider> = _availableStreamingProviders.value

    /** Get count of available watch states for UI logic */
    fun getAvailableWatchStatesCount(): Int {
        return _availableWatchStates.value.size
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
}
