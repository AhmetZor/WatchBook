package com.example.watchbook.ui.detail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.watchbook.domain.model.Movie
import com.example.watchbook.domain.repository.MovieRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import timber.log.Timber
import javax.inject.Inject

data class DetailUiState(
    val movie: Movie? = null,
    val isLoading: Boolean = true,
    val error: String? = null
)

@HiltViewModel
class DetailViewModel @Inject constructor(
    private val repository: MovieRepository
) : ViewModel() {

    private val _state = MutableStateFlow(DetailUiState())
    val state: StateFlow<DetailUiState> = _state.asStateFlow()

    fun bind(movieId: Int) {
        Timber.d("Loading movie details for ID: $movieId")
        
        viewModelScope.launch {
            try {
                _state.value = _state.value.copy(isLoading = true, error = null)
                
                // For now, we'll create a placeholder since we don't have a getMovieById method
                // In a real app, you'd fetch from repository: repository.getMovieById(movieId)
                
                // TODO: Implement proper movie detail loading from repository
                // This is a temporary placeholder
                val placeholderMovie = Movie(
                    id = movieId,
                    title = "Movie #$movieId",
                    posterPath = null,
                    overview = "This is a placeholder for movie details. Implement proper movie loading from database or API.",
                    releaseDate = "2024"
                )
                
                _state.value = _state.value.copy(
                    movie = placeholderMovie,
                    isLoading = false
                )
                
                Timber.d("Movie details loaded successfully for ID: $movieId")
                
            } catch (e: Exception) {
                Timber.e(e, "Failed to load movie details for ID: $movieId")
                _state.value = _state.value.copy(
                    isLoading = false,
                    error = e.localizedMessage ?: "Failed to load movie details"
                )
            }
        }
    }
}