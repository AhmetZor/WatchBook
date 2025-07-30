package com.example.watchbook.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.paging.PagingData
import androidx.paging.cachedIn
import androidx.paging.map
import com.example.watchbook.domain.model.Movie
import com.example.watchbook.domain.model.MovieCategory
import com.example.watchbook.domain.repository.MovieRepository
import com.example.watchbook.ui.home.MovieSection
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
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

    /** Movies flow that changes based on selected category - kept pure without watched status */
    @OptIn(ExperimentalCoroutinesApi::class)
    val moviesFlow: Flow<PagingData<Movie>> = _selectedCategory.flatMapLatest { category ->
        Timber.d("Loading movies for category: ${category.displayName}")
        repo.pagedMovies(category).cachedIn(viewModelScope)
    }
    
    init {
        // Observe watched movie IDs and update local state
        viewModelScope.launch {
            repo.getWatchedMovieIds().collect { watchedIds ->
                _watchedMovieIds.value = watchedIds.toSet()
                Timber.d("Updated watched movie IDs: ${watchedIds.size} movies")
            }
        }
        
        // Load sections for grid view
        loadMovieSections()
    }

    /** Switch to a different movie category */
    fun selectCategory(category: MovieCategory) {
        if (_selectedCategory.value != category) {
            Timber.d("Switching to category: ${category.displayName}")
            _selectedCategory.value = category
        }
    }

    /** Toggle watched status for stamp collection */
    fun toggleWatchedStatus(movie: Movie) {
        viewModelScope.launch {
            try {
                val newStatus = repo.toggleWatchedStatus(movie.id)
                Timber.d("Toggled watched status for ${movie.title}: $newStatus")
                // The watched IDs flow will automatically update through the init block
            } catch (e: Exception) {
                Timber.e(e, "Failed to toggle watched status for ${movie.title}")
            }
        }
    }
    
    /** Check if a movie is watched */
    fun isMovieWatched(movieId: Int): Boolean {
        return _watchedMovieIds.value.contains(movieId)
    }
    
    /** Toggle between grid sections and list view */
    fun toggleViewMode() {
        _isGridView.value = !_isGridView.value
        Timber.d("View mode toggled to: ${if (_isGridView.value) "Grid Sections" else "List"}")
    }
    
    /** Load movie sections for grid view */
    private fun loadMovieSections() {
        viewModelScope.launch {
            try {
                Timber.d("Starting to load movie sections...")
                val sections = mutableListOf<MovieSection>()
                
                // Load movies for each category
                categories.forEach { category ->
                    try {
                        Timber.d("Loading movies for category: ${category.displayName}")
                        val movies = repo.getMoviesForSection(category, limit = 10)
                        sections.add(MovieSection(category, movies))
                        Timber.d("Loaded ${movies.size} movies for ${category.displayName} section")
                        
                        // Log first few movie titles for debugging
                        movies.take(3).forEach { movie ->
                            Timber.d("  - ${movie.title}")
                        }
                    } catch (e: Exception) {
                        Timber.e(e, "Failed to load movies for ${category.displayName}")
                        sections.add(MovieSection(category, emptyList()))
                    }
                }
                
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
                            overview = "Test overview for movie 1", 
                            releaseDate = "2024-01-01", 
                            isWatched = false
                        ),
                        Movie(
                            id = 2 + category.hashCode(), 
                            title = "Test Movie 2 - ${category.displayName}", 
                            posterPath = "/test2.jpg", 
                            overview = "Test overview for movie 2", 
                            releaseDate = "2024-01-02", 
                            isWatched = false
                        ),
                        Movie(
                            id = 3 + category.hashCode(), 
                            title = "Test Movie 3 - ${category.displayName}", 
                            posterPath = "/test3.jpg", 
                            overview = "Test overview for movie 3", 
                            releaseDate = "2024-01-03", 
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