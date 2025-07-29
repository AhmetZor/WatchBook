package com.example.watchbook.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.paging.PagingData
import androidx.paging.cachedIn
import com.example.watchbook.domain.model.Movie
import com.example.watchbook.domain.model.MovieCategory
import com.example.watchbook.domain.repository.MovieRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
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

    /** Movies flow that changes based on selected category */
    val moviesFlow: Flow<PagingData<Movie>> = _selectedCategory.flatMapLatest { category ->
        Timber.d("Loading movies for category: ${category.displayName}")
        repo.pagedMovies(category).cachedIn(viewModelScope)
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
            } catch (e: Exception) {
                Timber.e(e, "Failed to toggle watched status for ${movie.title}")
            }
        }
    }
}