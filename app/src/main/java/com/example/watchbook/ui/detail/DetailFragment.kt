package com.example.watchbook.ui.detail

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import com.example.watchbook.databinding.FragmentDetailBinding
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import androidx.navigation.fragment.navArgs
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import coil.load
import com.example.watchbook.R
import com.example.watchbook.MainActivity
import com.google.android.material.button.MaterialButton
import com.google.android.material.chip.Chip
import com.google.android.material.chip.ChipGroup
import com.google.android.material.tabs.TabLayout
import com.pierfrancescosoffritti.androidyoutubeplayer.core.player.YouTubePlayer
import com.pierfrancescosoffritti.androidyoutubeplayer.core.player.listeners.AbstractYouTubePlayerListener
import com.pierfrancescosoffritti.androidyoutubeplayer.core.player.views.YouTubePlayerView
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import timber.log.Timber
import java.util.Calendar

@AndroidEntryPoint
class DetailFragment : Fragment() {

    private var _binding: FragmentDetailBinding? = null
    private val binding get() = _binding!!
    
    private val args: DetailFragmentArgs by navArgs()
    private val viewModel: DetailViewModel by viewModels()

    // UI Components accessed via binding
    private val loadingOverlay get() = binding.loadingOverlay
    private val youtubePlayerView get() = binding.youtubePlayerView
    private val backdropImage get() = binding.backdropImage
    private val noTrailerOverlay get() = binding.noTrailerOverlay
    private val addToWatchBookButton get() = binding.addToWatchBookButton
    private val movieTitleLogo get() = binding.movieTitleLogo
    private val movieTitle get() = binding.movieTitle
    private val movieOverview get() = binding.movieOverview
    private val expandOverviewButton get() = binding.expandOverviewButton
    private val yearButton get() = binding.yearButton
    private val genreChips get() = binding.genreChips
    private val bottomTabLayout get() = binding.bottomTabLayout
    private val relatedMoviesRecycler get() = binding.relatedMoviesRecycler
    private val castRecycler get() = binding.castRecycler
    private val reviewsRecycler get() = binding.reviewsRecycler

    // YouTube Player
    private var youtubePlayer: YouTubePlayer? = null
    private var currentVideoId: String? = null

    // Adapters
    private lateinit var relatedMoviesAdapter: RelatedMoviesAdapter
    private lateinit var castAdapter: CastAdapter
    private lateinit var reviewsAdapter: ReviewsAdapter

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentDetailBinding.inflate(inflater, container, false)
        return binding.root
    }
    
    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        
        Timber.d("DetailFragment created for movie ID: ${args.movieId}")
        
        // Configure toolbar for back navigation; title will update with data
        (requireActivity() as? androidx.appcompat.app.AppCompatActivity)?.supportActionBar?.apply {
            setDisplayHomeAsUpEnabled(true)
            title = ""
        }
        val toolbar = (requireActivity() as MainActivity).getToolbar()
        val backIcon = androidx.appcompat.content.res.AppCompatResources.getDrawable(requireContext(), R.drawable.ic_arrow_left)
        if (toolbar.navigationIcon !== backIcon) {
            toolbar.setNavigationIcon(R.drawable.ic_arrow_left)
        }
        toolbar.setNavigationOnClickListener { findNavController().navigateUp() }

        setupAdapters()
        setupListeners()
        observeState()
        setupYouTubePlayer()
        
        // Load movie details
        viewModel.bind(args.movieId)
    }
    




    private fun setupAdapters() {
        relatedMoviesAdapter = RelatedMoviesAdapter(
            onMovieClick = { movie -> navigateToMovieDetail(movie.id) },
            isWatched = { _ -> false } // We'll refresh this when data loads
        )
        
        castAdapter = CastAdapter()
        reviewsAdapter = ReviewsAdapter()

        relatedMoviesRecycler.apply {
            adapter = relatedMoviesAdapter
            layoutManager = LinearLayoutManager(context, LinearLayoutManager.HORIZONTAL, false)
        }

        castRecycler.apply {
            adapter = castAdapter
            layoutManager = GridLayoutManager(context, 3)
        }

        reviewsRecycler.apply {
            adapter = reviewsAdapter
            layoutManager = LinearLayoutManager(context)
        }
    }

    private fun setupListeners() {
        // Add to WatchBook button
        addToWatchBookButton.setOnClickListener {
            viewModel.toggleWatchedStatus()
        }

        // Expand overview button
        expandOverviewButton.setOnClickListener {
            viewModel.toggleOverviewExpansion()
        }

        // Year button (navigate to search with year filter)
        yearButton.setOnClickListener {
            val year = yearButton.text.toString().toIntOrNull()
            if (year != null) {
                navigateToSearchWithYear(year)
            } else {
                navigateToSearch()
            }
        }

        // Bottom tabs
        bottomTabLayout.addOnTabSelectedListener(object : TabLayout.OnTabSelectedListener {
            override fun onTabSelected(tab: TabLayout.Tab?) {
                when (tab?.position) {
                    0 -> viewModel.selectBottomTab(DetailBottomTab.RELATED)
                    1 -> viewModel.selectBottomTab(DetailBottomTab.CAST)
                    2 -> viewModel.selectBottomTab(DetailBottomTab.REVIEWS)
                }
            }

            override fun onTabUnselected(tab: TabLayout.Tab?) {}
            override fun onTabReselected(tab: TabLayout.Tab?) {}
        })

        // YouTube player is handled in setupYouTubePlayer()
    }

    private fun setupYouTubePlayer() {
        lifecycle.addObserver(youtubePlayerView)
        
        youtubePlayerView.addYouTubePlayerListener(object : AbstractYouTubePlayerListener() {
            override fun onReady(youTubePlayer: YouTubePlayer) {
                youtubePlayer = youTubePlayer
                Timber.d("YouTube player is ready")
                
                // Load video if we have one
                currentVideoId?.let { videoId ->
                    youTubePlayer.cueVideo(videoId, 0f)
                }
            }
            
            override fun onStateChange(youTubePlayer: YouTubePlayer, state: com.pierfrancescosoffritti.androidyoutubeplayer.core.player.PlayerConstants.PlayerState) {
                Timber.d("YouTube player state changed: $state")
            }
            
            override fun onError(youTubePlayer: YouTubePlayer, error: com.pierfrancescosoffritti.androidyoutubeplayer.core.player.PlayerConstants.PlayerError) {
                Timber.e("YouTube player error: $error")
                // Show fallback backdrop image
                showBackdropFallback()
            }
        })
    }

    private fun observeState() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewModel.state.collectLatest { state ->
                render(state)
            }
        }
    }

    private fun render(state: DetailUiState) {
        loadingOverlay.isVisible = state.isLoading

        if (state.error != null) {
            Timber.e("Error loading movie details: ${state.error}")
            return
        }

        state.movieDetails?.let { movieDetails ->
            renderMovieDetails(movieDetails, state)
            renderTrailer(state)
            renderTitleLogo(state)
            renderGenres(movieDetails)
            renderBottomContent(state)
        }
    }

    private fun renderMovieDetails(movieDetails: com.example.watchbook.domain.model.MovieDetails, state: DetailUiState) {
        movieTitle.text = movieDetails.title
        (requireActivity() as? androidx.appcompat.app.AppCompatActivity)?.supportActionBar?.title = movieDetails.title
        
        // Update WatchBook button text
        addToWatchBookButton.text = if (movieDetails.isWatched) {
            "Remove from WatchBook"
        } else {
            "Add to the WatchBook"
        }

        // Overview with expansion
        if (state.isOverviewExpanded || (movieDetails.overview?.length ?: 0) <= 150) {
            movieOverview.text = movieDetails.overview ?: "No overview available"
            expandOverviewButton.isVisible = false
        } else {
            val shortOverview = movieDetails.overview?.take(150) + "..."
            movieOverview.text = shortOverview
            expandOverviewButton.isVisible = true
            expandOverviewButton.text = "Read more"
        }

        // Year button
        val year = movieDetails.releaseDate?.take(4) ?: Calendar.getInstance().get(Calendar.YEAR).toString()
        yearButton.text = year
    }

    private fun renderTrailer(state: DetailUiState) {
        val trailer = state.mainTrailer
        if (trailer != null && trailer.isYouTube()) {
            // Show YouTube player and load video
            youtubePlayerView.isVisible = true
            backdropImage.isVisible = false
            noTrailerOverlay.isVisible = false
            
            val videoId = trailer.key
            if (currentVideoId != videoId) {
                currentVideoId = videoId
                youtubePlayer?.cueVideo(videoId, 0f)
                    ?: run {
                        Timber.d("YouTube player not ready yet, will load video when ready")
                    }
            }
        } else {
            // Show backdrop image fallback
            showBackdropFallback(state)
        }
    }

    private fun showBackdropFallback(state: DetailUiState? = null) {
        youtubePlayerView.isVisible = false
        backdropImage.isVisible = true
        
        val currentState = state ?: viewModel.state.value
        currentState.movieDetails?.backdropPath?.let { backdropPath ->
            backdropImage.load("https://image.tmdb.org/t/p/w780$backdropPath") {
                placeholder(R.drawable.ic_launcher_background)
                error(R.drawable.ic_launcher_background)
                crossfade(true)
            }
            noTrailerOverlay.isVisible = false
        } ?: run {
            // No backdrop either, show no trailer message
            backdropImage.load(R.drawable.ic_launcher_background)
            noTrailerOverlay.isVisible = true
        }
    }

    private fun renderTitleLogo(state: DetailUiState) {
        val logo = state.titleLogo
        if (logo != null) {
            movieTitleLogo.isVisible = true
            movieTitle.isVisible = false
            movieTitleLogo.load(logo.getFullUrl()) {
                placeholder(R.drawable.ic_launcher_background)
                error(R.drawable.ic_launcher_background)
                crossfade(true)
            }
        } else {
            movieTitleLogo.isVisible = false
            movieTitle.isVisible = true
        }
    }

    private fun renderGenres(movieDetails: com.example.watchbook.domain.model.MovieDetails) {
        genreChips.removeAllViews()
        movieDetails.genres.forEach { genre ->
            val chip = Chip(requireContext()).apply {
                text = genre.name
                setChipBackgroundColorResource(android.R.color.transparent)
                setTextColor(resources.getColor(android.R.color.white, null))
                chipStrokeWidth = 2f
                chipStrokeColor = resources.getColorStateList(android.R.color.white, null)
                setOnClickListener {
                    navigateToSearchWithGenre(genre.id, genre.name)
                }
            }
            genreChips.addView(chip)
        }
    }

    private fun renderBottomContent(state: DetailUiState) {
        when (state.selectedBottomTab) {
            DetailBottomTab.RELATED -> {
                relatedMoviesRecycler.isVisible = true
                castRecycler.isVisible = false
                reviewsRecycler.isVisible = false
                relatedMoviesAdapter.submitList(state.similarMovies)
            }
            DetailBottomTab.CAST -> {
                relatedMoviesRecycler.isVisible = false
                castRecycler.isVisible = true
                reviewsRecycler.isVisible = false
                castAdapter.submitList(state.topCast)
            }
            DetailBottomTab.REVIEWS -> {
                relatedMoviesRecycler.isVisible = false
                castRecycler.isVisible = false
                reviewsRecycler.isVisible = true
                reviewsAdapter.submitList(state.reviews)
            }
        }
    }

    private fun navigateToMovieDetail(movieId: Int) {
        val bundle = Bundle().apply {
            putInt("movieId", movieId)
        }
        findNavController().navigate(R.id.action_detail_to_detail, bundle)
    }

    private fun navigateToSearch() {
        findNavController().navigate(R.id.action_detail_to_search)
    }

    private fun navigateToSearchWithGenre(genreId: Int, genreName: String) {
        try {
            val action = DetailFragmentDirections.actionDetailToSearch(
                preSelectedGenre = genreName,
                preSelectedYear = -1  // -1 means no year pre-selected
            )
            findNavController().navigate(action)
            Timber.d("Navigating to search with genre: $genreName (ID: $genreId)")
        } catch (e: Exception) {
            Timber.e(e, "Failed to navigate to search with genre")
        }
    }
    
    private fun navigateToSearchWithYear(year: Int) {
        try {
            val action = DetailFragmentDirections.actionDetailToSearch(
                preSelectedGenre = null,
                preSelectedYear = year
            )
            findNavController().navigate(action)
            Timber.d("Navigating to search with year: $year")
        } catch (e: Exception) {
            Timber.e(e, "Failed to navigate to search with year")
        }
    }

    override fun onDestroyView() {
        // Release YouTube player before destroying the view
        _binding?.youtubePlayerView?.release()
        youtubePlayer = null
        currentVideoId = null
        
        // Clean up binding
        _binding = null
        super.onDestroyView()
    }
}