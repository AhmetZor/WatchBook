package com.example.watchbook.ui.detail

import android.os.Bundle
import android.content.Intent
import android.text.TextUtils
import android.net.Uri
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
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.tabs.TabLayoutMediator
import coil.load
import com.example.watchbook.R
import com.example.watchbook.MainActivity
import com.google.android.material.chip.Chip
import com.google.android.material.tabs.TabLayout
import com.pierfrancescosoffritti.androidyoutubeplayer.core.player.YouTubePlayer
import com.pierfrancescosoffritti.androidyoutubeplayer.core.player.listeners.AbstractYouTubePlayerListener
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import timber.log.Timber
import java.util.Calendar

@AndroidEntryPoint
class DetailFragment : Fragment() {

    private var _binding: FragmentDetailBinding? = null
    private val binding get() = _binding!!
    
    private var movieIdArg: Int = -1
    private val viewModel: DetailViewModel by viewModels()

    // UI Components accessed via binding
    private val loadingOverlay get() = binding.loadingOverlay
    private val youtubePlayerView get() = binding.youtubePlayerView
    private val backdropImage get() = binding.backdropImage
    private val noTrailerOverlay get() = binding.noTrailerOverlay
    private val playTrailerButton get() = binding.playTrailerButton
    private val trailerFadeOverlay get() = binding.trailerFadeOverlay
    // Single action button with expandable menu
    private val actionStateButton get() = binding.actionStateButton
    private val watchStateMenu get() = binding.watchStateMenu
    private val menuWillWatchButton get() = binding.menuWillWatchButton
    private val menuWatchedButton get() = binding.menuWatchedButton
    private val menuNotInterestedButton get() = binding.menuNotInterestedButton
    private val movieTitleLogo get() = binding.movieTitleLogo
    private val movieTitle get() = binding.movieTitle
    private val movieOverview get() = binding.movieOverview
    private val expandOverviewButton get() = binding.expandOverviewButton
    private val yearButton get() = binding.yearButton
    private val genreChips get() = binding.genreChips
    private val bottomTabLayout get() = binding.bottomTabLayout
    private val bottomViewPager get() = binding.bottomViewPager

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
        
        movieIdArg = arguments?.getInt("movieId") ?: -1
        Timber.d("DetailFragment created for movie ID: $movieIdArg")
        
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
        viewModel.bind(movieIdArg)
    }
    




    private fun setupAdapters() {
        relatedMoviesAdapter = RelatedMoviesAdapter(
            onMovieClick = { movie -> navigateToMovieDetail(movie.id) },
            isWatched = { _ -> false }
        )
        castAdapter = CastAdapter()
        reviewsAdapter = ReviewsAdapter()

        bottomViewPager.adapter = object : RecyclerView.Adapter<RecyclerView.ViewHolder>() {
            override fun getItemCount(): Int = 3
            override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
                val container = FrameLayout(parent.context).apply {
                    layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
                }
                return object : RecyclerView.ViewHolder(container) {}
            }
            override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
                val context = holder.itemView.context
                val frame = holder.itemView as FrameLayout
                frame.removeAllViews()
                when (position) {
                    0 -> {
                        val rv = RecyclerView(context).apply {
                            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT)
                            layoutManager = GridLayoutManager(context, 3)
                            adapter = relatedMoviesAdapter
                            clipToPadding = false
                            setPadding(16, 0, 16, 0)
                            isNestedScrollingEnabled = false
                        }
                        frame.addView(rv)
                    }
                    1 -> {
                        val rv = RecyclerView(context).apply {
                            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT)
                            layoutManager = GridLayoutManager(context, 3)
                            adapter = castAdapter
                            clipToPadding = false
                            setPadding(16, 0, 16, 0)
                            isNestedScrollingEnabled = false
                        }
                        frame.addView(rv)
                    }
                    2 -> {
                        val rv = RecyclerView(context).apply {
                            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT)
                            layoutManager = LinearLayoutManager(context)
                            adapter = reviewsAdapter
                            clipToPadding = false
                            setPadding(16, 0, 16, 0)
                            isNestedScrollingEnabled = false
                        }
                        frame.addView(rv)
                    }
                }
            }
        }

        TabLayoutMediator(bottomTabLayout, bottomViewPager) { tab, pos ->
            tab.text = when (pos) {
                0 -> "Related"
                1 -> "Credits"
                else -> "Reviews"
            }
        }.attach()
    }

    private fun setupListeners() {
        // Main action button: expand menu when no state; delete when a state is set
        actionStateButton.setOnClickListener {
            val current = viewModel.state.value.movieDetails?.watchState
                ?: com.example.watchbook.data.local.entity.WatchState.NONE
            if (current == com.example.watchbook.data.local.entity.WatchState.NONE) {
                watchStateMenu.isVisible = !watchStateMenu.isVisible
            } else {
                // Delete from the current list
                viewModel.setWatchState(com.example.watchbook.data.local.entity.WatchState.NONE)
                watchStateMenu.isVisible = false
            }
        }

        // Menu buttons to set state
        menuWillWatchButton.setOnClickListener {
            viewModel.setWatchState(com.example.watchbook.data.local.entity.WatchState.WILL_WATCH)
            watchStateMenu.isVisible = false
        }
        menuWatchedButton.setOnClickListener {
            viewModel.setWatchState(com.example.watchbook.data.local.entity.WatchState.WATCHED)
            watchStateMenu.isVisible = false
        }
        menuNotInterestedButton.setOnClickListener {
            viewModel.setWatchState(com.example.watchbook.data.local.entity.WatchState.NOT_INTERESTED)
            watchStateMenu.isVisible = false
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

        // Prevent ViewPager2 internal RecyclerView from intercepting scroll
        bottomViewPager.getChildAt(0)?.let { inner ->
            if (inner is RecyclerView) {
                inner.isNestedScrollingEnabled = false
                inner.overScrollMode = View.OVER_SCROLL_NEVER
            }
        }

        // YouTube player is handled in setupYouTubePlayer()

        // Play trailer overlay button
        playTrailerButton.setOnClickListener {
            viewModel.playTrailer()
        }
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
        
        // Update main button text/appearance based on current watchState
        updateActionButtonForState(movieDetails.watchState)

        // Overview with proper expand/collapse behavior
        val overviewText = movieDetails.overview ?: "No overview available"
        val isLongOverview = overviewText.length > 150
        if (state.isOverviewExpanded) {
            movieOverview.text = overviewText
            movieOverview.maxLines = Integer.MAX_VALUE
            movieOverview.ellipsize = null
            expandOverviewButton.isVisible = isLongOverview
            if (isLongOverview) expandOverviewButton.text = "Show less"
        } else {
            movieOverview.text = overviewText
            movieOverview.maxLines = 3
            movieOverview.ellipsize = TextUtils.TruncateAt.END
            expandOverviewButton.isVisible = isLongOverview
            if (isLongOverview) expandOverviewButton.text = "Read more"
        }

        // Year button
        val year = movieDetails.releaseDate?.take(4) ?: Calendar.getInstance().get(Calendar.YEAR).toString()
        yearButton.text = year

        // Basic meta is handled via simple chips in layout; update if present
        binding.root.findViewById<TextView>(R.id.ratingChip)?.let { chip ->
            chip.text = "★ ${String.format("%.1f", movieDetails.voteAverage)} (${movieDetails.voteCount})"
        }
        binding.root.findViewById<TextView>(R.id.originalLanguageChip)?.let { chip ->
            chip.text = movieDetails.originalLanguageCode.uppercase()
        }
        renderProviders(movieDetails)
    }

    private fun updateActionButtonForState(state: com.example.watchbook.data.local.entity.WatchState) {
        val actionStateButton = binding.actionStateButton
        val watchStateMenu = binding.watchStateMenu
        when (state) {
            com.example.watchbook.data.local.entity.WatchState.NONE -> {
                actionStateButton.text = "Add to list"
                actionStateButton.setIconResource(com.example.watchbook.R.drawable.ic_add)
                actionStateButton.setBackgroundColor(resources.getColor(android.R.color.holo_orange_light, null))
                actionStateButton.setTextColor(resources.getColor(android.R.color.black, null))
                watchStateMenu.isVisible = false
            }
            com.example.watchbook.data.local.entity.WatchState.WILL_WATCH -> {
                actionStateButton.text = "Delete from Will Watch"
                actionStateButton.icon = null
                actionStateButton.setBackgroundColor(resources.getColor(android.R.color.darker_gray, null))
                actionStateButton.setTextColor(resources.getColor(android.R.color.white, null))
                watchStateMenu.isVisible = false
            }
            com.example.watchbook.data.local.entity.WatchState.WATCHED -> {
                actionStateButton.text = "Delete from Watched"
                actionStateButton.icon = null
                actionStateButton.setBackgroundColor(resources.getColor(android.R.color.darker_gray, null))
                actionStateButton.setTextColor(resources.getColor(android.R.color.white, null))
                watchStateMenu.isVisible = false
            }
            com.example.watchbook.data.local.entity.WatchState.NOT_INTERESTED -> {
                actionStateButton.text = "Delete from Not Interested"
                actionStateButton.icon = null
                actionStateButton.setBackgroundColor(resources.getColor(android.R.color.darker_gray, null))
                actionStateButton.setTextColor(resources.getColor(android.R.color.white, null))
                watchStateMenu.isVisible = false
            }
        }
    }

    private fun renderTrailer(state: DetailUiState) {
        val trailer = state.mainTrailer
        if (trailer != null && trailer.isYouTube()) {
            if (state.isTrailerPlaying) {
                // Show YouTube player only when playing
                youtubePlayerView.isVisible = true
                backdropImage.isVisible = false
                trailerFadeOverlay.isVisible = false
                playTrailerButton.isVisible = false
                noTrailerOverlay.isVisible = false
                // When playing, push title fully below trailer
                (movieTitle.layoutParams as ViewGroup.MarginLayoutParams).apply {
                    topMargin = resources.getDimensionPixelSize(R.dimen.detail_title_margin_playing)
                }.also { movieTitle.layoutParams = it }

                val videoId = trailer.key
                if (currentVideoId != videoId) {
                    currentVideoId = videoId
                    youtubePlayer?.loadVideo(videoId, 0f)
                        ?: run { Timber.d("YouTube player not ready yet, will load video when ready") }
                }
            } else {
                // Show static backdrop with play overlay
                youtubePlayerView.isVisible = false
                backdropImage.isVisible = true
                trailerFadeOverlay.isVisible = true
                playTrailerButton.isVisible = true
                noTrailerOverlay.isVisible = false
                // Overlap title with trailer a bit
                (movieTitle.layoutParams as ViewGroup.MarginLayoutParams).apply {
                    topMargin = resources.getDimensionPixelSize(R.dimen.detail_title_margin_overlapping)
                }.also { movieTitle.layoutParams = it }
                showBackdropFallback(state)
            }
        } else {
            // Show backdrop image fallback and hide play button if no trailer
            playTrailerButton.isVisible = false
            trailerFadeOverlay.isVisible = false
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
            // Show logo below trailer; hide text title
            movieTitleLogo.isVisible = true
            movieTitle.isVisible = false
            movieTitleLogo.load(logo.getFullUrl()) {
                placeholder(R.drawable.ic_launcher_background)
                error(R.drawable.ic_launcher_background)
                crossfade(true)
            }
        } else {
            // Fallback to text title below trailer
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

    private fun renderProviders(details: com.example.watchbook.domain.model.MovieDetails) {
        val row = binding.root.findViewById<LinearLayout>(R.id.providersRow)
        val titleView = binding.root.findViewById<TextView>(R.id.providersTitle)
        row.removeAllViews()
        val providers = details.userRegionProviders
        if (providers == null) {
            titleView?.isVisible = false
            return
        }
        val context = requireContext()
        val logoSize = resources.displayMetrics.density.times(32).toInt()

        val groups = listOf(providers.flatrate, providers.rent, providers.buy)
        val firstNonEmpty = groups.firstOrNull { it.isNotEmpty() } ?: emptyList()

        // Toggle title visibility based on whether there are any providers
        titleView?.isVisible = firstNonEmpty.isNotEmpty()

        firstNonEmpty.forEach { provider ->
            val iv = ImageView(context).apply {
                layoutParams = LinearLayout.LayoutParams(logoSize, logoSize).apply {
                    rightMargin = (resources.displayMetrics.density * 8).toInt()
                }
                scaleType = ImageView.ScaleType.FIT_CENTER
                contentDescription = provider.name
            }
            // Use generic loader for logos (same base URL works)
            iv.load(provider.logoPath?.let { "https://image.tmdb.org/t/p/w154$it" } ?: "") {
                placeholder(R.drawable.ic_launcher_background)
                error(R.drawable.ic_launcher_background)
                crossfade(true)
            }
            iv.setOnClickListener {
                openProviderApp(provider, details.userRegionProviders?.link)
            }
            row.addView(iv)
        }
    }

    private fun openProviderLink(url: String?) {
        if (url.isNullOrBlank()) {
            Timber.w("No provider link available to open")
            return
        }
        try {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
            startActivity(intent)
        } catch (e: Exception) {
            Timber.e(e, "Failed to open provider link: $url")
        }
    }

    private fun openProviderApp(provider: com.example.watchbook.domain.model.WatchProvider, fallbackUrl: String?) {
        val lower = provider.name.lowercase()
        val (packages, deepLinkUrl) = getProviderPackagesAndDeepLink(lower)

        // 1) Try App Links via https with setPackage
        if (deepLinkUrl != null) {
            for (pkg in packages) {
                try {
                    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(deepLinkUrl)).apply { setPackage(pkg) }
                    if (intent.resolveActivity(requireContext().packageManager) != null) {
                        startActivity(intent)
                        return
                    }
                } catch (_: Exception) { }
            }
        }

        // 2) Try to launch the app normally
        for (pkg in packages) {
            try {
                val intent = requireContext().packageManager.getLaunchIntentForPackage(pkg)
                if (intent != null) {
                    startActivity(intent)
                    return
                }
            } catch (_: Exception) { }
        }

        // 3) Play Store fallback
        val firstCandidate = packages.firstOrNull()
        if (firstCandidate != null) {
            try {
                startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$firstCandidate")))
                return
            } catch (_: Exception) {
                try {
                    startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://play.google.com/store/apps/details?id=$firstCandidate")))
                    return
                } catch (_: Exception) { }
            }
        }

        // 4) Web link fallback
        openProviderLink(fallbackUrl)
    }

    private fun getProviderPackagesAndDeepLink(providerNameLower: String): Pair<List<String>, String?> {
        return when {
            providerNameLower.contains("netflix") -> listOf("com.netflix.mediaclient") to "https://www.netflix.com/"
            providerNameLower.contains("prime") || providerNameLower.contains("amazon") -> listOf("com.amazon.avod.thirdpartyclient") to "https://www.primevideo.com/"
            providerNameLower.contains("disney") -> listOf("com.disney.disneyplus") to "https://www.disneyplus.com/"
            providerNameLower.contains("hulu") -> listOf("com.hulu.plus") to "https://www.hulu.com/"
            providerNameLower.contains("max") || providerNameLower.contains("hbo") -> listOf("com.wbd.stream", "com.hbo.hbomax") to "https://play.max.com/"
            providerNameLower.contains("youtube tv") -> listOf("com.google.android.apps.youtube.unplugged") to "https://tv.youtube.com/"
            providerNameLower.contains("youtube") -> listOf("com.google.android.youtube") to "https://www.youtube.com/"
            providerNameLower.contains("google play") || providerNameLower.contains("google tv") -> listOf("com.google.android.videos") to "https://play.google.com/store/movies"
            providerNameLower.contains("peacock") -> listOf("com.peacocktv.peacockandroid") to "https://www.peacocktv.com/"
            providerNameLower.contains("paramount") -> listOf("com.cbs.app", "com.cbs.ott", "com.cbs.ca") to "https://www.paramountplus.com/"
            providerNameLower.contains("tubi") -> listOf("com.tubitv") to "https://tubitv.com/"
            providerNameLower.contains("rakuten") -> listOf("com.rakuten.tv") to "https://rakuten.tv/"
            providerNameLower.contains("mubi") -> listOf("com.mubi") to "https://mubi.com/"
            providerNameLower.contains("crunchyroll") -> listOf("com.crunchyroll.crunchyroid") to "https://www.crunchyroll.com/"
            providerNameLower.contains("starz") -> listOf("com.starz.starzplay") to "https://www.starz.com/"
            providerNameLower.contains("apple tv") || providerNameLower.contains("itunes") -> emptyList<String>() to "https://tv.apple.com/"
            else -> emptyList<String>() to null
        }
    }

    private fun renderBottomContent(state: DetailUiState) {
        when (state.selectedBottomTab) {
            DetailBottomTab.RELATED -> bottomViewPager.currentItem = 0
            DetailBottomTab.CAST -> bottomViewPager.currentItem = 1
            DetailBottomTab.REVIEWS -> bottomViewPager.currentItem = 2
        }
        // Update lists
        relatedMoviesAdapter.submitList(state.similarMovies)
        castAdapter.submitList(state.topCast)
        reviewsAdapter.submitList(state.reviews)

        // Update Reviews tab title with count
        bottomTabLayout.getTabAt(2)?.text = "Reviews (${state.reviews.size})"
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
            val bundle = Bundle().apply {
                putString("preSelectedGenre", genreName)
                putInt("preSelectedYear", -1)
            }
            findNavController().navigate(R.id.action_detail_to_search, bundle)
            Timber.d("Navigating to search with genre: $genreName (ID: $genreId)")
        } catch (e: Exception) {
            Timber.e(e, "Failed to navigate to search with genre")
        }
    }
    
    private fun navigateToSearchWithYear(year: Int) {
        try {
            val bundle = Bundle().apply {
                putString("preSelectedGenre", null)
                putInt("preSelectedYear", year)
            }
            findNavController().navigate(R.id.action_detail_to_search, bundle)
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