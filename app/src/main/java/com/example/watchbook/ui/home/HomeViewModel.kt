package com.example.watchbook.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.paging.PagingData
import androidx.paging.cachedIn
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
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.launch
import timber.log.Timber
import javax.inject.Inject

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val repo: MovieRepository
) : ViewModel() {

    // Current selected category
    private val _selectedCategory = MutableStateFlow<MovieCategory>(MovieCategory.Popular)
    val selectedCategory: StateFlow<MovieCategory> = _selectedCategory

    // All available categories
    val categories = MovieCategory.getAll()

    // Set to store watched movie IDs for quick lookup
    private val _watchedMovieIds = MutableStateFlow<Set<Int>>(emptySet())
    val watchedMovieIds: StateFlow<Set<Int>> = _watchedMovieIds

    // View mode state (true = grid sections, false = list)
    private val _isGridView = MutableStateFlow(true)
    val isGridView: StateFlow<Boolean> = _isGridView

    // Sections for grid view
    private val _movieSections = MutableStateFlow<List<MovieSection>>(emptyList())
    val movieSections: StateFlow<List<MovieSection>> = _movieSections
    
    // Grid scroll position memory for back navigation
    private var savedGridScrollPosition: Int = 0
    private var savedGridScrollOffset: Int = 0

    /** Movies flow that changes based on selected category - simple and clean like SearchViewModel */
    @OptIn(ExperimentalCoroutinesApi::class)
    val moviesFlow: Flow<PagingData<Movie>> = _selectedCategory
        .flatMapLatest { category: MovieCategory ->
            Timber.d("Loading movies for category: ${category.displayName}")
            repo.pagedMovies(category).cachedIn(viewModelScope)
        }
    

    
    init {
        // Load sections once for grid view
        loadMovieSections()
        
        // Initialize watched movie IDs without active collection (like SearchViewModel)
        // The PagingSource will fetch fresh watched IDs for each page
        viewModelScope.launch {
            try {
                val watchedIds = repo.getWatchedMovieIds().first()
                _watchedMovieIds.value = watchedIds.toSet()
                Timber.d("Initialized watched movie IDs: ${watchedIds.size} movies")
            } catch (e: Exception) {
                Timber.e(e, "Failed to initialize watched movie IDs")
                _watchedMovieIds.value = emptySet()
            }
        }
    }

    /** Expose repository for genre resolution */
    fun getRepository(): MovieRepository = repo
    
    /** Get movies flow for a specific category (for ViewPager2) */
    fun getMoviesForCategory(category: MovieCategory): Flow<PagingData<Movie>> {
        return repo.pagedMovies(category).cachedIn(viewModelScope)
    }

    /** Switch to a different movie category */
    fun selectCategory(category: MovieCategory) {
        if (_selectedCategory.value != category) {
            Timber.d("Switching to category: ${category.displayName}")
            _selectedCategory.value = category
        } else {
            Timber.d("Category ${category.displayName} already selected, no switch needed")
        }
    }

    /** Enhanced stamp collection system with multiple watch states */
    fun setMovieWatchState(movie: Movie, watchState: WatchState) {
        viewModelScope.launch {
            try {
                val success = repo.setMovieWatchState(movie.id, watchState)
                if (success) {
                    Timber.d("Successfully set ${movie.title} to $watchState")
                    
                    // Update local state
                    val currentWatchedIds = _watchedMovieIds.value.toMutableSet()
                    when (watchState) {
                        WatchState.WATCHED -> currentWatchedIds.add(movie.id)
                        WatchState.WILL_WATCH, WatchState.NOT_INTERESTED -> {
                            // For now, we'll keep the old behavior where only WATCHED is tracked
                            // In a full implementation, you might want separate tracking for each state
                        }
                        WatchState.NONE -> currentWatchedIds.remove(movie.id)
                    }
                    _watchedMovieIds.value = currentWatchedIds
                } else {
                    Timber.w("Failed to set ${movie.title} to $watchState")
                }
            } catch (e: Exception) {
                Timber.e(e, "Error setting watch state for ${movie.title}")
            }
        }
    }

    /** Handle watch state changes from MovieCardView */
    fun handleMovieCardWatchStateChange(movie: Movie, watchState: WatchState) {
        viewModelScope.launch {
            try {
                val success = repo.setMovieWatchState(movie.id, watchState)
                if (success) {
                    Timber.d("Successfully set ${movie.title} to $watchState via MovieCardView")
                    
                    // Update local state
                    val currentWatchedIds = _watchedMovieIds.value.toMutableSet()
                    when (watchState) {
                        WatchState.WATCHED -> currentWatchedIds.add(movie.id)
                        WatchState.WILL_WATCH, WatchState.NOT_INTERESTED -> {
                            // For now, we'll keep the old behavior where only WATCHED is tracked
                            // In a full implementation, you might want separate tracking for each state
                        }
                        WatchState.NONE -> currentWatchedIds.remove(movie.id)
                    }
                    _watchedMovieIds.value = currentWatchedIds
                } else {
                    Timber.w("Failed to set ${movie.title} to $watchState via MovieCardView")
                }
            } catch (e: Exception) {
                Timber.e(e, "Error setting watch state for ${movie.title} via MovieCardView")
            }
        }
    }
    
    /** Toggle watched status for stamp collection (backward compatibility) */
    fun toggleWatchedStatus(movie: Movie) {
        viewModelScope.launch {
            try {
                val newStatus = repo.toggleWatchedStatus(movie.id)
                Timber.d("Toggled watched status for ${movie.title}: $newStatus")
                
                // Manually update local state (like SearchViewModel approach)
                val currentWatchedIds = _watchedMovieIds.value.toMutableSet()
                if (newStatus) {
                    currentWatchedIds.add(movie.id)
                } else {
                    currentWatchedIds.remove(movie.id)
                }
                _watchedMovieIds.value = currentWatchedIds
                
                Timber.d("Updated local watched movie IDs: ${currentWatchedIds.size} movies")
            } catch (e: Exception) {
                Timber.e(e, "Failed to toggle watched status for ${movie.title}")
            }
        }
    }
    
    /** Check if a movie is watched */
    fun isMovieWatched(movieId: Int): Boolean {
        return _watchedMovieIds.value.contains(movieId)
    }
    
    /** Get watch state for a movie */
    suspend fun getMovieWatchState(movieId: Int): WatchState {
        return repo.getMovieWatchState(movieId)
    }
    
    /** Toggle between grid sections and list view */
    fun toggleViewMode() {
        _isGridView.value = !_isGridView.value
        Timber.d("View mode toggled to: ${if (_isGridView.value) "Grid Sections" else "List"}")
    }

    /** Set the view mode directly */
    fun setViewMode(isGridView: Boolean) {
        if (_isGridView.value != isGridView) {
            _isGridView.value = isGridView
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
    
    /** Load movie sections for grid view */
    private fun loadMovieSections() {
        viewModelScope.launch {
            try {
                Timber.d("Starting to load movie sections...")
                
                // PERFORMANCE FIX: Load all categories concurrently instead of sequentially
                val sections = categories.map { category ->
                    async {
                        try {
                            Timber.d("Loading movies for category: ${category.displayName}")
                            val movies = repo.getMoviesForSection(category, limit = 40)
                            Timber.d("Loaded ${movies.size} movies for ${category.displayName} section")
                            
                            // Log first few movie titles for debugging
                            movies.take(3).forEach { movie ->
                                Timber.d("  - ${movie.title}")
                            }
                            MovieSection(category, movies)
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
                // Provide fallback with test data
                val testSections = categories.map { category ->
                    val testMovies = listOf(
                        Movie(
                            id = 1 + category.hashCode(), 
                            title = "Test Movie 1 - ${category.displayName}", 
                            posterPath = "/test1.jpg", 
                            backdropPath = "/test1_backdrop.jpg",
                            overview = "Test overview for movie 1", 
                            releaseDate = "2024-01-01",
                            genreIds = listOf(28, 12, 14), // Action, Adventure, Fantasy 
                            isWatched = false
                        ),
                        Movie(
                            id = 2 + category.hashCode(), 
                            title = "Test Movie 2 - ${category.displayName}", 
                            posterPath = "/test2.jpg", 
                            backdropPath = "/test2_backdrop.jpg",
                            overview = "Test overview for movie 2", 
                            releaseDate = "2024-01-02",
                            genreIds = listOf(18, 53, 9648), // Drama, Thriller, Mystery
                            isWatched = false
                        ),
                        Movie(
                            id = 3 + category.hashCode(), 
                            title = "Test Movie 3 - ${category.displayName}", 
                            posterPath = "/test3.jpg", 
                            backdropPath = "/test3_backdrop.jpg",
                            overview = "Test overview for movie 3", 
                            releaseDate = "2024-01-03",
                            genreIds = listOf(35, 10749, 10751), // Comedy, Romance, Family
                            isWatched = false
                        )
                    )
                    MovieSection(category, testMovies)
                }
                _movieSections.value = testSections
                Timber.d("Set ${testSections.size} test sections as fallback")
            }
        }
    }
}