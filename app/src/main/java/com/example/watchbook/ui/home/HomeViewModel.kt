package com.example.watchbook.ui.home

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.paging.PagingData
import androidx.paging.cachedIn
import androidx.paging.map
import com.example.watchbook.data.local.entity.WatchState
import com.example.watchbook.domain.model.Movie
import com.example.watchbook.domain.model.MovieCategory
import com.example.watchbook.domain.repository.MovieRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import timber.log.Timber
import javax.inject.Inject

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val repo: MovieRepository,
    private val savedStateHandle: SavedStateHandle
) : ViewModel() {

    // Current selected category
    private val _selectedCategory = MutableStateFlow(
        savedStateHandle.get<String>(KEY_SELECTED_CATEGORY)?.let { com.example.watchbook.domain.model.MovieCategory.fromPath(it) }
            ?: MovieCategory.Popular
    )
    val selectedCategory: StateFlow<MovieCategory> = _selectedCategory

    // All available categories
    val categories = MovieCategory.getAll()

    // State for tracking different watch states
    private val _watchedMovieIds = MutableStateFlow<Set<Int>>(emptySet())
    private val _willWatchMovieIds = MutableStateFlow<Set<Int>>(emptySet())
    private val _notInterestedMovieIds = MutableStateFlow<Set<Int>>(emptySet())
    
    val watchedMovieIds: StateFlow<Set<Int>> = _watchedMovieIds.asStateFlow()
    val willWatchMovieIds: StateFlow<Set<Int>> = _willWatchMovieIds.asStateFlow()
    val notInterestedMovieIds: StateFlow<Set<Int>> = _notInterestedMovieIds.asStateFlow()
    
    // Combined state for all marked movies
    val allMarkedMovieIds: StateFlow<Set<Int>> = combine(
        _watchedMovieIds,
        _willWatchMovieIds,
        _notInterestedMovieIds
    ) { watched, willWatch, notInterested ->
        watched + willWatch + notInterested
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        emptySet()
    )
    
    // View mode state (true = grid sections, false = list)
    private val _isGridView = MutableStateFlow(
        savedStateHandle.get<Boolean>(KEY_IS_GRID_VIEW) ?: true
    )
    val isGridView: StateFlow<Boolean> = _isGridView

    // Sections for grid view
    private val _movieSections = MutableStateFlow<List<MovieSection>>(emptyList())
    val movieSections: StateFlow<List<MovieSection>> = _movieSections
    
    // Cached genres map for quick resolution in UI layer
    private val _genresMap = MutableStateFlow<Map<Int, String>>(emptyMap())
    val genresMap: StateFlow<Map<Int, String>> = _genresMap
    
    // Grid scroll position memory for back navigation
    private var savedGridScrollPosition: Int = 0
    private var savedGridScrollOffset: Int = 0
    private var savedGridScrollY: Int = 0
    private val sectionHorizontalScroll: MutableMap<MovieCategory, Pair<Int, Int>> = mutableMapOf()



    /** Movies flow that changes based on selected category - simple and clean like SearchViewModel */
    @OptIn(ExperimentalCoroutinesApi::class)
    val moviesFlow: Flow<PagingData<Movie>> = _selectedCategory
        .flatMapLatest { category: MovieCategory ->
            Timber.d("Loading movies for category: ${category.displayName}")
            getCachedMoviesForCategory(category)
        }.cachedIn(viewModelScope)
    

    
    init {
        // Load sections once for grid view
        loadMovieSections()
        
        // Initialize watched movie IDs without active collection (like SearchViewModel)
        // The PagingSource will fetch fresh watched IDs for each page
        viewModelScope.launch {
            try {
                val watchedIds = repo.getMovieIdsByWatchState(WatchState.WATCHED).first()
                val willWatchIds = repo.getMovieIdsByWatchState(WatchState.WILL_WATCH).first()
                val notInterestedIds = repo.getMovieIdsByWatchState(WatchState.NOT_INTERESTED).first()
                
                _watchedMovieIds.value = watchedIds.toSet()
                _willWatchMovieIds.value = willWatchIds.toSet()
                _notInterestedMovieIds.value = notInterestedIds.toSet()
                
                Timber.d("Initialized watch state IDs - Watched: ${watchedIds.size}, Will Watch: ${willWatchIds.size}, Not Interested: ${notInterestedIds.size}")
            } catch (e: Exception) {
                Timber.e(e, "Failed to initialize watch state IDs")
                _watchedMovieIds.value = emptySet()
                _willWatchMovieIds.value = emptySet()
                _notInterestedMovieIds.value = emptySet()
            }
        }
        
        // Preload genres once and cache as map
        viewModelScope.launch {
            try {
                val allGenres = repo.getAllGenres()
                _genresMap.value = allGenres.associate { it.id to it.name }
            } catch (_: Exception) {
                _genresMap.value = emptyMap()
            }
        }
    }

    // Removed repository exposure to UI layer
    
    /** Get movies flow for a specific category (for ViewPager2) */
    fun getMoviesForCategory(category: MovieCategory): Flow<PagingData<Movie>> {
        // Create a completely fresh Flow each time to ensure isolation
        val paged = repo.pagedMovies(category)
        // Use precise watch-state sets so we render the correct stamp in list view
        return combine(
            watchedMovieIds,
            willWatchMovieIds,
            notInterestedMovieIds,
            paged
        ) { watched, willWatch, notInterested, paging ->
            paging.map { movie ->
                val state = when (movie.id) {
                    in watched -> WatchState.WATCHED
                    in willWatch -> WatchState.WILL_WATCH
                    in notInterested -> WatchState.NOT_INTERESTED
                    else -> WatchState.NONE
                }
                movie.copy(
                    isWatched = (state == WatchState.WATCHED),
                    watchState = state
                )
            }
        }
    }

    /** Switch to a different movie category */
    fun selectCategory(category: MovieCategory) {
        if (_selectedCategory.value != category) {
            Timber.d("Switching to category: ${category.displayName}")
            _selectedCategory.value = category
            savedStateHandle[KEY_SELECTED_CATEGORY] = category.path
        } else {
            Timber.d("Category ${category.displayName} already selected, no switch needed")
        }
    }

    /** Enhanced stamp collection system with multiple watch states */
    fun setMovieWatchState(movie: Movie, watchState: WatchState) {
        viewModelScope.launch {
            try {
                Timber.d("HomeViewModel: Setting watch state for ${movie.title} (ID: ${movie.id}) to $watchState")
                val success = repo.setMovieWatchState(movie.id, watchState)
                if (success) {
                    Timber.d("HomeViewModel: Successfully set ${movie.title} to $watchState")
                    
                    // Update local state
                    val currentWatchedIds = _watchedMovieIds.value.toMutableSet()
                    val currentWillWatchIds = _willWatchMovieIds.value.toMutableSet()
                    val currentNotInterestedIds = _notInterestedMovieIds.value.toMutableSet()

                    when (watchState) {
                        WatchState.WATCHED -> {
                            currentWatchedIds.add(movie.id)
                            currentWillWatchIds.remove(movie.id)
                            currentNotInterestedIds.remove(movie.id)
                        }
                        WatchState.WILL_WATCH -> {
                            currentWatchedIds.remove(movie.id)
                            currentWillWatchIds.add(movie.id)
                            currentNotInterestedIds.remove(movie.id)
                        }
                        WatchState.NOT_INTERESTED -> {
                            currentWatchedIds.remove(movie.id)
                            currentWillWatchIds.remove(movie.id)
                            currentNotInterestedIds.add(movie.id)
                        }
                        WatchState.NONE -> {
                            currentWatchedIds.remove(movie.id)
                            currentWillWatchIds.remove(movie.id)
                            currentNotInterestedIds.remove(movie.id)
                        }
                    }
                    _watchedMovieIds.value = currentWatchedIds
                    _willWatchMovieIds.value = currentWillWatchIds
                    _notInterestedMovieIds.value = currentNotInterestedIds
                    Timber.d("HomeViewModel: Updated local watched movie IDs: ${currentWatchedIds.size} movies")
                    
                    // Avoid reloading all sections; UI binds stamp from in-memory sets
                    
                    // Trigger a refresh of watch state collections to update list views
                    repo.refreshWatchStateCollections()
                    Timber.d("HomeViewModel: Triggered refresh of watch state collections via repository")
                } else {
                    Timber.w("HomeViewModel: Failed to set ${movie.title} to $watchState")
                }
            } catch (e: Exception) {
                Timber.e(e, "HomeViewModel: Error setting watch state for ${movie.title}")
            }
        }
    }

    // Removed duplicate handler; use setMovieWatchState for all watch state changes
    
    /** Toggle watched status for stamp collection (backward compatibility) */
    fun toggleWatchedStatus(movie: Movie) {
        viewModelScope.launch {
            try {
                val newStatus = repo.toggleWatchedStatus(movie.id)
                Timber.d("Toggled watched status for ${movie.title}: $newStatus")
                
                // Manually update local state (like SearchViewModel approach)
                val currentWatchedIds = _watchedMovieIds.value.toMutableSet()
                val currentWillWatchIds = _willWatchMovieIds.value.toMutableSet()
                val currentNotInterestedIds = _notInterestedMovieIds.value.toMutableSet()

                if (newStatus) {
                    currentWatchedIds.add(movie.id)
                    currentWillWatchIds.remove(movie.id)
                    currentNotInterestedIds.remove(movie.id)
                } else {
                    currentWatchedIds.remove(movie.id)
                    currentWillWatchIds.remove(movie.id)
                    currentNotInterestedIds.remove(movie.id)
                }
                _watchedMovieIds.value = currentWatchedIds
                _willWatchMovieIds.value = currentWillWatchIds
                _notInterestedMovieIds.value = currentNotInterestedIds
                
                Timber.d("Updated local watched movie IDs: ${currentWatchedIds.size} movies")
                
                // Avoid reloading all sections; UI binds stamp from in-memory sets
                
                // Trigger a refresh of watch state collections to update list views
                repo.refreshWatchStateCollections()
                Timber.d("HomeViewModel: Triggered refresh of watch state collections via repository")
            } catch (e: Exception) {
                Timber.e(e, "Failed to toggle watched status for ${movie.title}")
            }
        }
    }
    
    /** Check if a movie is watched */
    fun isMovieWatched(movieId: Int): Boolean {
        return _watchedMovieIds.value.contains(movieId)
    }

    /** Get the current watch state for a movie id using the in-memory sets */
    fun getCurrentWatchState(movieId: Int): WatchState {
        return when {
            _watchedMovieIds.value.contains(movieId) -> WatchState.WATCHED
            _willWatchMovieIds.value.contains(movieId) -> WatchState.WILL_WATCH
            _notInterestedMovieIds.value.contains(movieId) -> WatchState.NOT_INTERESTED
            else -> WatchState.NONE
        }
    }
    
    /** Get watch state for a movie */
    suspend fun getMovieWatchState(movieId: Int): WatchState {
        return repo.getMovieWatchState(movieId)
    }
    
    /** Get movies by watch state */
    fun getMoviesByWatchState(watchState: WatchState): Flow<List<Movie>> {
        return repo.getMoviesByWatchState(watchState)
    }
    
    /** Toggle between grid sections and list view */
    fun toggleViewMode() {
        _isGridView.value = !_isGridView.value
        savedStateHandle[KEY_IS_GRID_VIEW] = _isGridView.value
        Timber.d("View mode toggled to: ${if (_isGridView.value) "Grid Sections" else "List"}")
    }

    /** Set the view mode directly */
    fun setViewMode(isGridView: Boolean) {
        if (_isGridView.value != isGridView) {
            _isGridView.value = isGridView
            savedStateHandle[KEY_IS_GRID_VIEW] = isGridView
            Timber.d("View mode set to: ${if (isGridView) "Grid Sections" else "List"}")
        }
    }
    
    /** Save grid scroll position before navigating away */
    fun saveGridScrollPosition(position: Int, offset: Int) {
        savedGridScrollPosition = position
        savedGridScrollOffset = offset
        Timber.d("Saved grid scroll position: $position, offset: $offset")
    }
    
    /** Get saved grid scroll position for restoration */
    fun getSavedGridScrollPosition(): Pair<Int, Int> {
        return Pair(savedGridScrollPosition, savedGridScrollOffset)
    }
    
    /** Clear saved scroll position (optional, for cleanup) */
    fun clearSavedScrollPosition() {
        savedGridScrollPosition = 0
        savedGridScrollOffset = 0
    }

    /** Save/restore NestedScrollView scroll Y for sections screen */
    fun saveGridScrollY(scrollY: Int) {
        savedGridScrollY = scrollY
    }

    fun getSavedGridScrollY(): Int = savedGridScrollY

    /** Save per-section horizontal scroll (firstVisiblePosition and offset) */
    fun saveSectionHorizontalScroll(category: MovieCategory, position: Int, offset: Int) {
        sectionHorizontalScroll[category] = position to offset
    }

    /** Get per-section horizontal scroll; returns (0,0) if none */
    fun getSectionHorizontalScroll(category: MovieCategory): Pair<Int, Int> =
        sectionHorizontalScroll[category] ?: (0 to 0)
    

    
    /** Load movie sections for grid view */
    private fun loadMovieSections() {
        viewModelScope.launch {
            try {
                Timber.d("Starting to load movie sections...")
                
                // Get current watch states from database
                val watchedIds = repo.getMovieIdsByWatchState(WatchState.WATCHED).first().toSet()
                val willWatchIds = repo.getMovieIdsByWatchState(WatchState.WILL_WATCH).first().toSet()
                val notInterestedIds = repo.getMovieIdsByWatchState(WatchState.NOT_INTERESTED).first().toSet()
                
                Timber.d("Current watch states - Watched: ${watchedIds.size}, Will Watch: ${willWatchIds.size}, Not Interested: ${notInterestedIds.size}")
                
                // PERFORMANCE FIX: Load all categories concurrently instead of sequentially
                val sections = categories.map { category ->
                    async {
                        try {
                            Timber.d("Loading movies for category: ${category.displayName}")
                            val movies = repo.getMoviesForSection(category, limit = 40)
                            
                            // Apply watch states to movies
                            val moviesWithWatchStates = movies.map { movie ->
                                val watchState = when (movie.id) {
                                    in watchedIds -> WatchState.WATCHED
                                    in willWatchIds -> WatchState.WILL_WATCH
                                    in notInterestedIds -> WatchState.NOT_INTERESTED
                                    else -> WatchState.NONE
                                }
                                movie.copy(
                                    isWatched = (watchState == WatchState.WATCHED),
                                    watchState = watchState
                                )
                            }
                            
                            Timber.d("Loaded ${moviesWithWatchStates.size} movies for ${category.displayName} section")
                            
                            // Log first few movie titles for debugging
                            moviesWithWatchStates.take(3).forEach { movie ->
                                Timber.d("  - ${movie.title} (${movie.watchState})")
                            }
                            MovieSection(category, moviesWithWatchStates)
                        } catch (e: Exception) {
                            Timber.e(e, "Failed to load movies for ${category.displayName}")
                            MovieSection(category, emptyList())
                        }
                    }
                }.awaitAll()
                
                _movieSections.value = sections
                Timber.d("Successfully loaded ${sections.size} movie sections with total movies: ${sections.sumOf { it.movies.size }}")
                
            } catch (e: Exception) {
                Timber.e(e, "Failed to load movie sections")
                _movieSections.value = emptyList()
            }
        }
    }

    /** Load watched movies from database */
    private fun loadWatchedMovies() {
        viewModelScope.launch {
            try {
                Timber.d("Loading watched movies from database")
                
                // Load all watch states
                val watchedCount = repo.getMoviesCountByWatchState(WatchState.WATCHED).first()
                val willWatchCount = repo.getMoviesCountByWatchState(WatchState.WILL_WATCH).first()
                val notInterestedCount = repo.getMoviesCountByWatchState(WatchState.NOT_INTERESTED).first()
                
                Timber.d("Loaded watch state counts - Watched: $watchedCount, Will Watch: $willWatchCount, Not Interested: $notInterestedCount")
            } catch (e: Exception) {
                Timber.e(e, "Failed to load watched movies")
            }
        }
    }

    /** Resolve genres to text for adapters */
    fun resolveGenresText(genreIds: List<Int>, max: Int = 3): String {
        if (genreIds.isEmpty()) return ""
        val map = _genresMap.value
        return genreIds.mapNotNull { map[it] }.take(max).joinToString(" • ")
    }
    


    /** Get movies for a category - always create a fresh Flow to prevent collection conflicts */
    fun getCachedMoviesForCategory(category: MovieCategory): Flow<PagingData<Movie>> {
        // Always create a fresh Flow to prevent "collect twice" errors
        // This ensures each fragment gets its own isolated Flow
        // The key is that each call creates a completely new PagingSource instance
        // Add a unique identifier to ensure complete isolation
        val uniqueId = System.currentTimeMillis() + category.hashCode()
        Timber.d("Creating fresh Flow for category: ${category.displayName} with unique ID: $uniqueId")
        return getMoviesForCategory(category)
    }
}

private const val KEY_SELECTED_CATEGORY = "selected_category"
private const val KEY_IS_GRID_VIEW = "is_grid_view"