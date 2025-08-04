package com.example.watchbook.ui.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.paging.PagingData
import androidx.paging.cachedIn
import com.example.watchbook.domain.model.*
import com.example.watchbook.domain.repository.SearchRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import timber.log.Timber
import javax.inject.Inject

@HiltViewModel
class SearchViewModel @Inject constructor(
    private val searchRepository: SearchRepository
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

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading

    // Available options for filters
    private val _availableGenres = MutableStateFlow<List<Genre>>(emptyList())
    val availableGenres: StateFlow<List<Genre>> = _availableGenres

    private val _availableStreamingProviders = MutableStateFlow<List<StreamingProvider>>(emptyList())
    val availableStreamingProviders: StateFlow<List<StreamingProvider>> = _availableStreamingProviders

    // Error state
    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage

    /** Reactive search results that update when search query changes */
    @OptIn(ExperimentalCoroutinesApi::class)
    val searchResults: Flow<PagingData<Movie>> = _searchQuery
        .debounce(300) // Debounce to avoid too many API calls
        .distinctUntilChanged()
        .flatMapLatest { query ->
            Timber.d("Executing search for: $query")
            _isLoading.value = true
            searchRepository.searchMovies(query)
                .cachedIn(viewModelScope)
                .onEach { _isLoading.value = false }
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
    }

    /** Clear all filters */
    fun clearFilters() {
        _filters.value = SearchFilters()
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



    fun updateWatchedFilter(watchedFilter: WatchedFilter) {
        updateFilters(_filters.value.copy(watchedFilter = watchedFilter))
    }

    /** Clear error message */
    fun clearError() {
        _errorMessage.value = null
    }

    private fun updateSearchQuery() {
        val query = SearchQuery(
            text = _searchText.value.takeIf { it.isNotBlank() },
            filters = _filters.value,
            sorting = _sorting.value
        )
        _searchQuery.value = query
    }

    private fun loadInitialData() {
        viewModelScope.launch {
            try {
                // Load available genres
                val genres = searchRepository.getAvailableGenres()
                _availableGenres.value = genres
                
                // Load available streaming providers
                val providers = searchRepository.getAvailableStreamingProviders()
                _availableStreamingProviders.value = providers
                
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
}