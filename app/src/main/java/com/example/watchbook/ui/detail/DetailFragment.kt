package com.example.watchbook.ui.detail

import android.os.Bundle
import androidx.fragment.app.Fragment
import android.view.View
import android.widget.TextView
import androidx.fragment.app.viewModels
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.navArgs
import com.example.watchbook.R
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import timber.log.Timber

@AndroidEntryPoint
class DetailFragment : Fragment(R.layout.fragment_detail) {

    private val args: DetailFragmentArgs by navArgs()
    private val viewModel: DetailViewModel by viewModels()

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        
        Timber.d("DetailFragment created for movie ID: ${args.movieId}")
        
        // Load movie details
        viewModel.bind(args.movieId)
        
        // Observe state changes
        viewLifecycleOwner.lifecycleScope.launch {
            viewModel.state.collectLatest { state ->
                render(view, state)
            }
        }
    }
    
    private fun render(view: View, state: DetailUiState) {
        val textView = view.findViewById<TextView>(R.id.detailText)
        
        when {
            state.isLoading -> {
                textView.text = "Loading movie details..."
                Timber.d("Showing loading state")
            }
            state.error != null -> {
                textView.text = "Error: ${state.error}"
                Timber.e("Showing error state: ${state.error}")
            }
            state.movie != null -> {
                val movie = state.movie
                textView.text = """
                    Movie Details
                    
                    Title: ${movie.title}
                    ID: ${movie.id}
                    Release Date: ${movie.releaseDate ?: "Unknown"}
                    
                    Overview: ${movie.overview ?: "No overview available"}
                """.trimIndent()
                Timber.d("Showing movie details for: ${movie.title}")
            }
        }
    }
}