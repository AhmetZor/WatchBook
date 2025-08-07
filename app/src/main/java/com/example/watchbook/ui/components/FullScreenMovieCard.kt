package com.example.watchbook.ui.components

import android.content.Context
import android.util.AttributeSet
import android.view.LayoutInflater
import android.widget.FrameLayout
import androidx.core.view.isVisible
import com.example.watchbook.databinding.ViewFullScreenMovieCardBinding
import com.example.watchbook.domain.model.Movie
import com.example.watchbook.utils.ImageLoader
import com.example.watchbook.data.local.entity.WatchState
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
    private var dragStartX = 0f
    private var dragStartY = 0f
    private var dragThreshold = 150f // Increased from 100f - harder to trigger
    private var maxDragDistance = 400f // Increased from 300f - more visual feedback area
    
    // Animation
    private var originalScale = 1f
    private var originalElevation = 8f
    
    init {
        // No touch listener needed - touch events are handled by the manager
    }
    
    fun updateDragFeedbackFromManager(currentX: Float, currentY: Float) {
        val centerX = width / 2f
        val centerY = height / 2f
        
        // Calculate distance from center
        val deltaX = currentX - centerX
        val deltaY = currentY - centerY
        val distance = sqrt(deltaX.pow(2) + deltaY.pow(2))
        
        // Normalize distance for alpha calculation
        val normalizedDistance = min(distance / maxDragDistance, 1.0f)
        
        // Update hint visibility based on drag direction - increased trigger areas for left/right, harder for bottom
        when {
            abs(deltaX) > abs(deltaY) && deltaX < -50f -> { // Increased from -30f for left
                // Dragging left (Watched)
                binding.leftHint.alpha = normalizedDistance
                binding.rightHint.alpha = 0f
                binding.bottomHint.alpha = 0f
            }
            abs(deltaX) > abs(deltaY) && deltaX > 50f -> { // Increased from 30f for right
                // Dragging right (Will Watch)
                binding.leftHint.alpha = 0f
                binding.rightHint.alpha = normalizedDistance
                binding.bottomHint.alpha = 0f
            }
            deltaY > 80f -> { // Increased from 30f - much harder to trigger "Not Interested"
                // Dragging down (Not Interested)
                binding.leftHint.alpha = 0f
                binding.rightHint.alpha = 0f
                binding.bottomHint.alpha = normalizedDistance
            }
            else -> {
                // Near center
                binding.leftHint.alpha = 0f
                binding.rightHint.alpha = 0f
                binding.bottomHint.alpha = 0f
            }
        }
        
        // Start dragging if we haven't already
        if (!isDragging) {
            val distanceFromStart = sqrt(
                (currentX - dragStartX).pow(2) + (currentY - dragStartY).pow(2)
            )
            if (distanceFromStart > 10f) {
                isDragging = true
                startDrag()
            }
        }
    }
    
    fun endDragFromManager(endX: Float, endY: Float) {
        val centerX = width / 2f
        val centerY = height / 2f
        
        val deltaX = endX - centerX
        val deltaY = endY - centerY
        val distance = sqrt(deltaX.pow(2) + deltaY.pow(2))
        
        if (distance > dragThreshold) {
            // Determine the action based on drag direction - using increased thresholds
            val watchState = when {
                abs(deltaX) > abs(deltaY) && deltaX < -dragThreshold -> WatchState.WATCHED
                abs(deltaX) > abs(deltaY) && deltaX > dragThreshold -> WatchState.WILL_WATCH
                deltaY > dragThreshold * 1.5f -> WatchState.NOT_INTERESTED // Much harder to trigger
                else -> null
            }
            
            if (watchState != null) {
                // Trigger the action
                movie?.let { movie ->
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
        // Further expand the card when dragging starts
        animate()
            .scaleX(1.03f) // Reduced from 1.05f since card is smaller
            .scaleY(1.03f)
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
        val targetX = if (abs(deltaX) > abs(deltaY)) {
            if (deltaX < 0) -width * 1.5f else width * 1.5f
        } else {
            translationX
        }
        
        val targetY = if (abs(deltaX) <= abs(deltaY)) {
            height * 1.5f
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
                
                // Hide all hints
                binding.leftHint.alpha = 0f
                binding.rightHint.alpha = 0f
                binding.bottomHint.alpha = 0f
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
        binding.infoPanel.alpha = 0.8f
        
        // Hide hints initially
        binding.leftHint.alpha = 0f
        binding.rightHint.alpha = 0f
        binding.bottomHint.alpha = 0f
        
        // Load high-resolution movie poster with original size for better quality
        // This ensures the poster displays at full resolution with proper aspect ratio
        ImageLoader.loadMoviePoster(binding.moviePoster, movie.posterPath, ImageLoader.SIZE_ORIGINAL)
        
        // Set movie info
        binding.movieTitle.text = movie.title
        binding.movieYear.text = movie.releaseDate?.take(4) ?: "Unknown"
        binding.movieRating.text = "8.5" // TODO: Get actual rating from movie details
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



