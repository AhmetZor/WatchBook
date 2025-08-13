package com.example.watchbook.ui.components

import android.content.Context
import android.util.AttributeSet
import android.view.LayoutInflater
import android.widget.FrameLayout
import androidx.core.view.isVisible
import com.example.watchbook.databinding.ViewFullScreenMovieCardBinding
import com.example.watchbook.domain.model.Movie
import com.example.watchbook.utils.ImageLoader
import com.example.watchbook.domain.model.WatchState
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sqrt
import timber.log.Timber

class FullScreenMovieCard @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : FrameLayout(context, attrs, defStyleAttr) {

    private val binding = ViewFullScreenMovieCardBinding.inflate(LayoutInflater.from(context), this, true)
    
    private var movie: Movie? = null
    private var onWatchStateChanged: ((Movie, WatchState) -> Unit)? = null
    private var onCardClicked: ((Movie) -> Unit)? = null
    private var onDismiss: (() -> Unit)? = null
    
    // Drag state
    private var isDragging = false
    private var startRawX = 0f
    private var startRawY = 0f
    private var dragThreshold = 220f // Significantly higher to avoid accidental triggers
    private var maxDragDistance = 480f
    
    // Animation
    private var originalScale = 1f
    private var originalElevation = 8f
    
    init {
        // No touch listener needed - touch events are handled by the manager
    }
    
    // top hint and overlay are optional; resolve by name to avoid hard compile-time id dependency
    private val topHintView: android.view.View?
        get() = try {
            val id = resources.getIdentifier("topHint", "id", context.packageName)
            if (id != 0) findViewById(id) else null
        } catch (_: Exception) { null }
    private val topEdgeOverlayView: android.view.View?
        get() = try {
            val id = resources.getIdentifier("topEdgeOverlay", "id", context.packageName)
            if (id != 0) findViewById(id) else null
        } catch (_: Exception) { null }
    
    fun setInitialTouch(startX: Float, startY: Float) {
        this.startRawX = startX
        this.startRawY = startY
    }
    
    fun updateDragFeedbackFromManager(currentX: Float, currentY: Float) {
        // Calculate distance from finger's starting point using raw coordinates
        val deltaX = currentX - startRawX
        val deltaY = currentY - startRawY
        val distance = sqrt(deltaX.pow(2) + deltaY.pow(2))
        
        // Normalize distance for alpha calculation
        val normalizedDistance = min(distance / maxDragDistance, 1.0f)
        
        // Update hint visibility based on drag direction - increased trigger areas for left/right, harder for bottom
            when {
                abs(deltaX) > abs(deltaY) && deltaX < -80f -> { // require more horizontal intent for left
                // Dragging left (Watched)
                binding.leftHint?.alpha = normalizedDistance
                binding.rightHint?.alpha = 0f
                binding.bottomHint?.alpha = 0f
                topHintView?.alpha = 0f
                // Full-screen hue fade responsiveness (left)
                binding.leftEdgeOverlay.alpha = normalizedDistance
                binding.rightEdgeOverlay.alpha = 0f
                binding.bottomEdgeOverlay.alpha = 0f
                topEdgeOverlayView?.alpha = 0f
            }
            abs(deltaX) > abs(deltaY) && deltaX > 80f -> { // require more horizontal intent for right
                // Dragging right (Will Watch)
                binding.leftHint?.alpha = 0f
                binding.rightHint?.alpha = normalizedDistance
                binding.bottomHint?.alpha = 0f
                topHintView?.alpha = 0f
                binding.leftEdgeOverlay.alpha = 0f
                binding.rightEdgeOverlay.alpha = normalizedDistance
                binding.bottomEdgeOverlay.alpha = 0f
                topEdgeOverlayView?.alpha = 0f
            }
            deltaY > 220f -> { // dramatically harder to trigger "Not Interested"
                // Dragging down (Not Interested)
                binding.leftHint?.alpha = 0f
                binding.rightHint?.alpha = 0f
                binding.bottomHint?.alpha = normalizedDistance
                topHintView?.alpha = 0f
                binding.leftEdgeOverlay.alpha = 0f
                binding.rightEdgeOverlay.alpha = 0f
                binding.bottomEdgeOverlay.alpha = normalizedDistance
                topEdgeOverlayView?.alpha = 0f
            }
            deltaY < -220f -> {
                // Dragging up (Favourite)
                binding.leftHint?.alpha = 0f
                binding.rightHint?.alpha = 0f
                binding.bottomHint?.alpha = 0f
                topHintView?.alpha = normalizedDistance
                binding.leftEdgeOverlay.alpha = 0f
                binding.rightEdgeOverlay.alpha = 0f
                binding.bottomEdgeOverlay.alpha = 0f
                topEdgeOverlayView?.alpha = normalizedDistance
            }
            else -> {
                // Near center
                binding.leftHint?.alpha = 0f
                binding.rightHint?.alpha = 0f
                binding.bottomHint?.alpha = 0f
                topHintView?.alpha = 0f
                binding.leftEdgeOverlay.alpha = 0f
                binding.rightEdgeOverlay.alpha = 0f
                binding.bottomEdgeOverlay.alpha = 0f
                topEdgeOverlayView?.alpha = 0f
            }
        }
        
        // Start dragging if we haven't already (relative to start)
        if (!isDragging) {
            val distanceFromStart = sqrt(
                (currentX - startRawX).pow(2) + (currentY - startRawY).pow(2)
            )
            if (distanceFromStart > 20f) {
                isDragging = true
                startDrag()
            }
        }
    }
    
    fun endDragFromManager(endX: Float, endY: Float) {
        // Compute relative movement from the finger's starting point (raw)
        val deltaX = endX - startRawX
        val deltaY = endY - startRawY
        val distance = sqrt(deltaX.pow(2) + deltaY.pow(2))
        
        Timber.d("FullScreenMovieCard: endDragFromManager called - deltaX: $deltaX, deltaY: $deltaY, distance: $distance, threshold: $dragThreshold")
        
        if (distance > dragThreshold) {
            // Determine the action based on drag direction - using increased thresholds
            val watchState = when {
                abs(deltaX) > abs(deltaY) && deltaX < -dragThreshold -> WatchState.WATCHED
                abs(deltaX) > abs(deltaY) && deltaX > dragThreshold -> WatchState.WILL_WATCH
                deltaY > dragThreshold * 1.4f -> WatchState.NOT_INTERESTED // Still very deliberate
                deltaY < -dragThreshold * 1.2f -> WatchState.FAVOURITE
                else -> null
            }
            
            Timber.d("FullScreenMovieCard: Determined watch state: $watchState")
            
            if (watchState != null) {
                // Trigger the action
                movie?.let { movie ->
                    Timber.d("FullScreenMovieCard: Invoking onWatchStateChanged for ${movie.title} with state $watchState")
                    onWatchStateChanged?.invoke(movie, watchState)
                    Timber.d("FullScreenMovieCard: ${movie.title} marked as $watchState")
                }
                
                // Animate card off screen
                animateCardOffScreen(deltaX, deltaY)
            } else {
                // Snap back to center
                snapBackToCenter()
            }
        } else {
            // Snap back to center
            snapBackToCenter()
        }
        
        // Reset drag state
        isDragging = false
    }
    
    fun cancelDragFromManager() {
        snapBackToCenter()
        isDragging = false
    }
    
    private fun startDrag() {
        // Slight scale effect when dragging starts
        animate()
            .scaleX(1.02f)
            .scaleY(1.02f)
            .setDuration(100) // Quick transition
            .start()
        
        // Increase elevation for dragging
        elevation = 32f
        
        // Ensure info panel is fully visible
        binding.infoPanel.animate()
            .alpha(0.95f)
            .setDuration(100)
            .start()
    }
    
    private fun animateCardOffScreen(deltaX: Float, deltaY: Float) {
        val horizontalDominant = abs(deltaX) > abs(deltaY)
        val targetX = if (horizontalDominant) {
            if (deltaX < 0) -width * 1.5f else width * 1.5f
        } else {
            translationX
        }
        
        val targetY = if (!horizontalDominant) {
            // vertical swipe: up for Favourite, down for Not Interested
            if (deltaY < 0) -height * 1.5f else height * 1.5f
        } else {
            translationY
        }
        
        animate()
            .translationX(targetX)
            .translationY(targetY)
            .alpha(0f)
            .setDuration(300)
            .withEndAction {
                // Dismiss the overlay
                onDismiss?.invoke()
            }
            .start()
    }
    
    private fun snapBackToCenter() {
        animate()
            .translationX(0f)
            .translationY(0f)
            .scaleX(1.0f) // Back to normal scale
            .scaleY(1.0f)
            .setDuration(200)
            .withEndAction {
                // Set elevation back to expanded state
                elevation = 16f
                
                // Ensure info panel is visible
                binding.infoPanel.animate()
                    .alpha(0.8f)
                    .setDuration(200)
                    .start()
                
                // Hide all hints and overlays
                binding.leftHint?.alpha = 0f
                binding.rightHint?.alpha = 0f
                binding.bottomHint?.alpha = 0f
                topHintView?.alpha = 0f
                binding.leftEdgeOverlay.alpha = 0f
                binding.rightEdgeOverlay.alpha = 0f
                binding.bottomEdgeOverlay.alpha = 0f
                topEdgeOverlayView?.alpha = 0f
            }
            .start()
    }
    
    fun bind(movie: Movie) {
        this.movie = movie
        
        // Reset card state but start in expanded state
        isDragging = false
        translationX = 0f
        translationY = 0f
        scaleX = 1.0f // Start at normal scale since card is now smaller
        scaleY = 1.0f
        elevation = 16f // Start with elevated state
        
        // Show info panel immediately
        binding.infoPanel.isVisible = true
        binding.infoPanel.alpha = 0.95f
        
        // Hide hints initially
        binding.leftHint?.alpha = 0f
        binding.rightHint?.alpha = 0f
        binding.bottomHint?.alpha = 0f
        
        // Load high-resolution movie poster with larger size for quality/perf balance
        ImageLoader.loadMoviePoster(binding.moviePoster, movie.posterPath, ImageLoader.SIZE_W780)
        
        // Poster overlay info
        binding.posterTitle.text = movie.title
        binding.posterYear.text = movie.releaseDate?.take(4) ?: "Unknown"
        // Real rating: if Movie has no rating, fallback to 0.0 (extend Movie if needed)
        val rating = movie.voteAverage ?: try {
            (this.getTag(com.example.watchbook.R.id.tag_movie_details) as? com.example.watchbook.domain.model.MovieDetails)?.voteAverage
        } catch (_: Exception) { null }
        binding.posterRating.text = String.format("%.1f", rating ?: 0.0)

        // Genres: resolve via genre ids map; fallback to details if available
        var genreText: String? = null
        if (movie.genreIds.isNotEmpty()) {
            genreText = try {
                (this.getTag(com.example.watchbook.R.id.tag_genre_resolver) as? (List<Int>) -> String)?.invoke(movie.genreIds)
            } catch (_: Exception) { null }
        }
        if (genreText.isNullOrEmpty()) {
            val details = try { this.getTag(com.example.watchbook.R.id.tag_movie_details) as? com.example.watchbook.domain.model.MovieDetails } catch (_: Exception) { null }
            genreText = details?.genres?.joinToString(separator = " • ") { it.name }
        }
        if (!genreText.isNullOrEmpty()) {
            binding.posterGenres.isVisible = true
            binding.posterGenres.text = genreText
        } else {
            binding.posterGenres.isVisible = false
        }

        // Full overview
        binding.movieOverview.text = movie.overview ?: "No overview available"
    }
    
    fun setOnWatchStateChanged(listener: (Movie, WatchState) -> Unit) {
        this.onWatchStateChanged = listener
    }
    
    fun setOnCardClicked(listener: (Movie) -> Unit) {
        this.onCardClicked = listener
    }
    
    fun setOnDismiss(listener: () -> Unit) {
        this.onDismiss = listener
    }
}



