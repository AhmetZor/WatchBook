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
import javax.inject.Inject

@HiltViewModel
class HomeViewModel @Inject constructor(
    repo: MovieRepository
) : ViewModel() {

    /** Popular list only for now – others later */
    val popularFlow: Flow<PagingData<Movie>> =
        repo.pagedMovies(MovieCategory.Popular)
            .cachedIn(viewModelScope)
}