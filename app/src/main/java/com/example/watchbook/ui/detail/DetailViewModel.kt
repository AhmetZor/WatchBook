package com.example.watchbook.ui.detail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.watchbook.domain.model.*
import com.example.watchbook.domain.repository.MovieRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import timber.log.Timber
import javax.inject.Inject

data class DetailUiState(
    val movieDetails: MovieDetails? = null,
    val videos: List<Video> = emptyList(),
    val images: MovieImages? = null,
    val credits: MovieCredits? = null,
    val similarMovies: List<Movie> = emptyList(),
    val reviews: List<Review> = emptyList(),
    val selectedBottomTab: DetailBottomTab = DetailBottomTab.RELATED,
    val isOverviewExpanded: Boolean = false,
    val isLoading: Boolean = true,
    val error: String? = null,
    val isTrailerPlaying: Boolean = false
) {
    val mainTrailer: Video?
        get() = videos.find { it.isTrailer() && it.isYouTube() && it.official }
            ?: videos.find { it.isTrailer() && it.isYouTube() }
            ?: videos.find { it.isYouTube() }

    val titleLogo: Image?
        get() = images?.getBestLogo()

    val topCast: List<Cast>
        get() = credits?.getTopCast(9) ?: emptyList()
}

enum class DetailBottomTab {
    RELATED, CAST, REVIEWS
}

@HiltViewModel
class DetailViewModel @Inject constructor(
    private val repository: MovieRepository
) : ViewModel() {

    private val _state = MutableStateFlow(DetailUiState())
    val state: StateFlow<DetailUiState> = _state.asStateFlow()

    fun bind(movieId: Int) {
        Timber.d("Loading movie details for ID: $movieId")
        loadMovieData(movieId)
    }

    private fun loadMovieData(movieId: Int) {
        viewModelScope.launch {
            try {
                _state.value = _state.value.copy(isLoading = true, error = null)
                
                // Load all movie data in parallel
                val movieDetails = repository.getMovieDetails(movieId)
                val videos = repository.getMovieVideos(movieId)
                val images = repository.getMovieImages(movieId)
                val credits = repository.getMovieCredits(movieId)
                val similarMovies = repository.getSimilarMovies(movieId)
                val reviews = repository.getMovieReviews(movieId)
                
                if (movieDetails != null) {
                    _state.value = DetailUiState(
                        movieDetails = movieDetails,
                        videos = videos,
                        images = images,
                        credits = credits,
                        similarMovies = similarMovies, // No limit
                        reviews = reviews, // No limit on reviews
                        isLoading = false
                    )
                    
                    Timber.d("Movie details loaded successfully for ID: $movieId")
                    Timber.d("Loaded ${videos.size} videos, ${credits?.cast?.size ?: 0} cast members, ${reviews.size} reviews")
                } else {
                    _state.value = _state.value.copy(
                        isLoading = false,
                        error = "Movie not found"
                    )
                }
                
            } catch (e: Exception) {
                Timber.e(e, "Failed to load movie details for ID: $movieId")
                _state.value = _state.value.copy(
                    isLoading = false,
                    error = e.localizedMessage ?: "Failed to load movie details"
                )
            }
        }
    }

    fun setWatchState(watchState: com.example.watchbook.data.local.entity.WatchState) {
        val currentState = _state.value
        val details = currentState.movieDetails ?: return

        viewModelScope.launch {
            try {
                repository.setMovieWatchState(details.id, watchState)
                _state.value = currentState.copy(
                    movieDetails = details.copy(
                        isWatched = (watchState == com.example.watchbook.data.local.entity.WatchState.WATCHED),
                        watchState = watchState
                    )
                )
                Timber.d("Set watch state for ${details.title} to $watchState")
            } catch (e: Exception) {
                Timber.e(e, "Failed to set watch state for ${details.title}")
            }
        }
    }

    fun selectBottomTab(tab: DetailBottomTab) {
        _state.value = _state.value.copy(selectedBottomTab = tab)
    }

    fun toggleOverviewExpansion() {
        _state.value = _state.value.copy(isOverviewExpanded = !_state.value.isOverviewExpanded)
    }

    fun playTrailer() {
        _state.value = _state.value.copy(isTrailerPlaying = true)
    }

    fun stopTrailer() {
        _state.value = _state.value.copy(isTrailerPlaying = false)
    }
}