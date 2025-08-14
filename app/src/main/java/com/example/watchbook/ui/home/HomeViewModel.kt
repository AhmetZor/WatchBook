package com.example.watchbook.ui.home

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.paging.PagingData
import androidx.paging.cachedIn
import androidx.paging.map
import com.example.watchbook.domain.model.WatchState
import com.example.watchbook.domain.model.Movie
import com.example.watchbook.domain.model.MovieCategory
import com.example.watchbook.domain.repository.MovieRepository
import com.example.watchbook.domain.repository.GenresRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import timber.log.Timber
import javax.inject.Inject

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val repo: MovieRepository,
    private val genresRepository: GenresRepository,
    private val savedStateHandle: SavedStateHandle
) : ViewModel() {

    // Current selected category
    private val _selectedCategory = MutableStateFlow<MovieCategory>(
        savedStateHandle.get<String>(KEY_SELECTED_CATEGORY)?.let { name ->
            when (name) {
                MovieCategory.Popular::class.simpleName -> MovieCategory.Popular
                MovieCategory.NowPlaying::class.simpleName -> MovieCategory.NowPlaying
                MovieCategory.Upcoming::class.simpleName -> MovieCategory.Upcoming
                MovieCategory.TopRated::class.simpleName -> MovieCategory.TopRated
                else -> MovieCategory.Popular
            }
        } ?: MovieCategory.Popular
    )
    val selectedCategory: StateFlow<MovieCategory> = _selectedCategory

    // All available categories
    val categories = MovieCategory.getAll()

    // State for tracking different watch states (reactive from Room)
    val watchedMovieIds: StateFlow<Set<Int>> =
        repo.getMovieIdsByWatchState(WatchState.WATCHED)
            .map { it.toSet() }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptySet())
    val willWatchMovieIds: StateFlow<Set<Int>> =
        repo.getMovieIdsByWatchState(WatchState.WILL_WATCH)
            .map { it.toSet() }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptySet())
    val notInterestedMovieIds: StateFlow<Set<Int>> =
        repo.getMovieIdsByWatchState(WatchState.NOT_INTERESTED)
            .map { it.toSet() }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptySet())
    val favouriteMovieIds: StateFlow<Set<Int>> =
        repo.getMovieIdsByWatchState(WatchState.FAVOURITE)
            .map { it.toSet() }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptySet())
    
    // Combined state for all marked movies
    val allMarkedMovieIds: StateFlow<Set<Int>> = combine(
        watchedMovieIds,
        willWatchMovieIds,
        notInterestedMovieIds,
        favouriteMovieIds
    ) { watched, willWatch, notInterested, favourite ->
        watched + willWatch + notInterested + favourite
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
    
    // Grid scroll position memory for back navigation
    private var savedGridScrollPosition: Int = 0
    private var savedGridScrollOffset: Int = 0
    private var savedGridScrollY: Int = 0
    private val sectionHorizontalScroll: MutableMap<MovieCategory, Pair<Int, Int>> = mutableMapOf()
    // Per-category list LayoutManager state for list mode
    private val listLayoutManagerStates: MutableMap<MovieCategory, android.os.Parcelable?> = mutableMapOf()
    private val listFirstVisiblePositions: MutableMap<MovieCategory, Int> = mutableMapOf()

    init {
        // Load sections once for grid view
        loadMovieSections()
        
        // Watch-state IDs are now observed reactively; no one-time initialization needed
        
        // Preload genres once and cache as map for UI resolution
        viewModelScope.launch {
            try {
                val genres = genresRepository.getAllGenres()
                _genresMap.value = genres.associate { it.id to it.name }
            } catch (e: Exception) {
                Timber.w(e, "Failed to preload genres; genres text will be empty")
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
            favouriteMovieIds,
            paged
        ) { watched, willWatch, notInterested, favourite, paging ->
            paging.map { movie ->
                val state = when (movie.id) {
                    in watched -> WatchState.WATCHED
                    in willWatch -> WatchState.WILL_WATCH
                    in notInterested -> WatchState.NOT_INTERESTED
                    in favourite -> WatchState.FAVOURITE
                    else -> WatchState.NONE
                }
                movie.copy(watchState = state)
            }
        }
    }

    /** Switch to a different movie category */
    fun selectCategory(category: MovieCategory) {
        if (_selectedCategory.value != category) {
            Timber.d("Switching to category: ${category::class.simpleName}")
            _selectedCategory.value = category
            savedStateHandle[KEY_SELECTED_CATEGORY] = category::class.simpleName
        } else {
            Timber.d("Category ${category::class.simpleName} already selected, no switch needed")
        }
    }

    /** Enhanced stamp collection system with multiple watch states */
    fun setMovieWatchState(movie: Movie, watchState: WatchState) {
        viewModelScope.launch {
            try {
                Timber.d("HomeViewModel: Setting watch state for ${movie.title} (ID: ${movie.id}) to $watchState")
                repo.setMovieWatchState(movie.id, watchState)
            } catch (e: Exception) {
                Timber.e(e, "HomeViewModel: Error setting watch state for ${movie.title}")
            }
        }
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
    

    /** Save list-mode LayoutManager state for a category page */
    fun saveListLayoutManagerState(category: MovieCategory, state: android.os.Parcelable?) {
        listLayoutManagerStates[category] = state
        Timber.d("Saved list LM state for ${category::class.simpleName}: ${state != null}")
    }

    /** Get saved list-mode LayoutManager state for a category page */
    fun getSavedListLayoutManagerState(category: MovieCategory): android.os.Parcelable? =
        listLayoutManagerStates[category]

    fun saveListFirstVisiblePosition(category: MovieCategory, position: Int) {
        listFirstVisiblePositions[category] = position
    }

    fun getSavedListFirstVisiblePosition(category: MovieCategory): Int? =
        listFirstVisiblePositions[category]

    
    /** Load movie sections for grid view */
    private fun loadMovieSections() {
        viewModelScope.launch {
            try {
                Timber.d("Starting to load movie sections...")
                
                // Get current watch states from database
                val watchedIds = repo.getMovieIdsByWatchState(WatchState.WATCHED).first().toSet()
                val willWatchIds = repo.getMovieIdsByWatchState(WatchState.WILL_WATCH).first().toSet()
                val notInterestedIds = repo.getMovieIdsByWatchState(WatchState.NOT_INTERESTED).first().toSet()
                val favouriteIds = repo.getMovieIdsByWatchState(WatchState.FAVOURITE).first().toSet()
                
                Timber.d("Current watch states - Watched: ${watchedIds.size}, Will Watch: ${willWatchIds.size}, Not Interested: ${notInterestedIds.size}")
                
                // PERFORMANCE FIX: Load all categories concurrently instead of sequentially
                val sections = categories.map { category ->
                    async {
                        try {
                            Timber.d("Loading movies for category: ${category::class.simpleName}")
                            val movies = repo.getMoviesForSection(category, limit = 40)
                            
                            // Apply watch states to movies
                            val moviesWithWatchStates = movies.map { movie ->
                                val watchState = when (movie.id) {
                                    in watchedIds -> WatchState.WATCHED
                                    in willWatchIds -> WatchState.WILL_WATCH
                                    in notInterestedIds -> WatchState.NOT_INTERESTED
                                    in favouriteIds -> WatchState.FAVOURITE
                                    else -> WatchState.NONE
                                }
                                movie.copy(watchState = watchState)
                            }
                            
                            Timber.d("Loaded ${moviesWithWatchStates.size} movies for ${category::class.simpleName} section")
                            
                            // Log first few movie titles for debugging
                            moviesWithWatchStates.take(3).forEach { movie ->
                                Timber.d("  - ${movie.title} (${movie.watchState})")
                            }
                            MovieSection(category, moviesWithWatchStates)
                        } catch (e: Exception) {
                            Timber.e(e, "Failed to load movies for ${category::class.simpleName}")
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

    /** Public refresh trigger for Home to reload sections on connectivity regain */
    fun refreshSections() {
        Timber.d("Manual refresh of movie sections requested")
        loadMovieSections()
    }

    /** Resolve genres to text for adapters */
    fun resolveGenresText(genreIds: List<Int>, max: Int = 3): String {
        if (genreIds.isEmpty()) return ""
        val map = _genresMap.value
        return genreIds.mapNotNull { map[it] }.take(max).joinToString(" • ")
    }
    


    /**
     * Get movies for a category with caching so we don't recreate PagingSources on every return.
     * This significantly improves scroll state restoration reliability.
     */
    private val cachedCategoryFlows: MutableMap<MovieCategory, Flow<PagingData<Movie>>> = mutableMapOf()

    fun getCachedMoviesForCategory(category: MovieCategory): Flow<PagingData<Movie>> {
        return cachedCategoryFlows.getOrPut(category) {
            Timber.d("Creating cached Flow for category: ${category::class.simpleName}")
            // Cache within VM scope so it survives fragment view recreation
            getMoviesForCategory(category).cachedIn(viewModelScope)
        }
    }
}

private const val KEY_SELECTED_CATEGORY = "selected_category"
private const val KEY_IS_GRID_VIEW = "is_grid_view"