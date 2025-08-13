package com.example.watchbook.ui.components

import android.content.Context
import android.util.AttributeSet
import android.view.LayoutInflater
import android.view.MotionEvent
import android.widget.FrameLayout
import androidx.core.view.isVisible
import com.example.watchbook.databinding.ViewMovieCardBinding
import com.example.watchbook.domain.model.Movie
import com.example.watchbook.utils.HapticUtils
import com.example.watchbook.utils.ImageLoader
import com.example.watchbook.domain.model.WatchState
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sqrt
import timber.log.Timber

class MovieCardView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : FrameLayout(context, attrs, defStyleAttr) {

    private val binding = ViewMovieCardBinding.inflate(LayoutInflater.from(context), this, true)
    
    private var movie: Movie? = null
    private var isInteractive = false
    private var onWatchStateChanged: ((Movie, WatchState) -> Unit)? = null
    private var onCardClicked: ((Movie) -> Unit)? = null
    
    // Drag state
    private var isDragging = false
    private var dragStartX = 0f
    private var dragStartY = 0f
    private var lastTouchX = 0f
    private var lastTouchY = 0f
    private var dragThreshold = 60f // Reduced for grid context
    private var maxDragDistance = 200f // Reduced for grid context
    
    // Animation
    private var originalScale = 1f
    private var originalElevation = 8f
    
    init {
        setupTouchListener()
    }
    
    private fun setupTouchListener() {
        setOnTouchListener { _, event ->
            if (!isInteractive) {
                // Non-interactive mode: just handle clicks
                when (event.action) {
                    MotionEvent.ACTION_UP -> {
                        movie?.let { onCardClicked?.invoke(it) }
                        true
                    }
                    else -> false
                }
            } else {
                // Interactive mode: handle drag gestures
                handleInteractiveTouch(event)
            }
        }
    }
    
    private fun handleInteractiveTouch(event: MotionEvent): Boolean {
        return when (event.action) {
            MotionEvent.ACTION_DOWN -> {
                dragStartX = event.rawX
                dragStartY = event.rawY
                lastTouchX = event.rawX
                lastTouchY = event.rawY
                startDrag()
                true
            }
            
            MotionEvent.ACTION_MOVE -> {
                if (isDragging) {
                    val deltaX = event.rawX - lastTouchX
                    val deltaY = event.rawY - lastTouchY
                    
                    // Move the card
                    translationX += deltaX
                    translationY += deltaY
                    
                    // Update visual feedback
                    updateDragFeedback(event.rawX, event.rawY)
                    
                    lastTouchX = event.rawX
                    lastTouchY = event.rawY
                    true
                } else {
                    // Check if we should start dragging
                    val distance = sqrt(
                        (event.rawX - dragStartX).pow(2) + (event.rawY - dragStartY).pow(2)
                    )
                    if (distance > 20f) { // Small threshold to start dragging
                        isDragging = true
                        startDrag()
                    }
                    true
                }
            }
            
            MotionEvent.ACTION_UP -> {
                if (isDragging) {
                    endDrag(event.rawX, event.rawY)
                } else {
                    // It was just a click
                    movie?.let { onCardClicked?.invoke(it) }
                }
                true
            }
            
            MotionEvent.ACTION_CANCEL -> {
                if (isDragging) {
                    endDrag(event.rawX, event.rawY)
                }
                true
            }
            
            else -> false
        }
    }
    
    private fun startDrag() {
        // Enlarge the card slightly (reduced for grid context)
        animate()
            .scaleX(1.02f)
            .scaleY(1.02f)
            .setDuration(200)
            .start()
        
        // Set elevation directly
        elevation = 16f
        
        // Show info panel
        binding.infoPanel.isVisible = true
        binding.infoPanel.animate()
            .alpha(0.9f)
            .setDuration(200)
            .start()
        
        // Provide haptic feedback
        HapticUtils.performStrongVibration(context)
    }
    
    private fun updateDragFeedback(currentX: Float, currentY: Float) {
        val centerX = width / 2f
        val centerY = height / 2f
        
        // Calculate distance from center
        val deltaX = currentX - centerX
        val deltaY = currentY - centerY
        val distance = sqrt(deltaX.pow(2) + deltaY.pow(2))
        
        // Normalize distance for alpha calculation
        val normalizedDistance = min(distance / maxDragDistance, 1.0f)
        
        // Update hint visibility based on drag direction
        when {
            abs(deltaX) > abs(deltaY) && deltaX < -50f -> {
                // Dragging left (Watched)
                binding.leftHint.alpha = normalizedDistance
                binding.rightHint.alpha = 0f
                binding.bottomHint.alpha = 0f
            }
            abs(deltaX) > abs(deltaY) && deltaX > 50f -> {
                // Dragging right (Will Watch)
                binding.leftHint.alpha = 0f
                binding.rightHint.alpha = normalizedDistance
                binding.bottomHint.alpha = 0f
            }
            deltaY > 50f -> {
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
    }
    
    private fun endDrag(endX: Float, endY: Float) {
        val centerX = width / 2f
        val centerY = height / 2f
        
        val deltaX = endX - centerX
        val deltaY = endY - centerY
        val distance = sqrt(deltaX.pow(2) + deltaY.pow(2))
        
        if (distance > dragThreshold) {
            // Determine the action based on drag direction
            val watchState = when {
                abs(deltaX) > abs(deltaY) && deltaX < -dragThreshold -> WatchState.WATCHED
                abs(deltaX) > abs(deltaY) && deltaX > dragThreshold -> WatchState.WILL_WATCH
                deltaY > dragThreshold -> WatchState.NOT_INTERESTED
                else -> null
            }
            
            if (watchState != null) {
                // Trigger the action
                movie?.let { movie ->
                    onWatchStateChanged?.invoke(movie, watchState)
                    Timber.d("MovieCardView: ${movie.title} marked as $watchState")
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
    
    private fun animateCardOffScreen(deltaX: Float, deltaY: Float) {
        val targetX = if (abs(deltaX) > abs(deltaY)) {
            if (deltaX < 0) -width * 1.2f else width * 1.2f
        } else {
            translationX
        }
        
        val targetY = if (abs(deltaX) <= abs(deltaY)) {
            height * 1.2f
        } else {
            translationY
        }
        
        animate()
            .translationX(targetX)
            .translationY(targetY)
            .alpha(0f)
            .setDuration(300)
            .withEndAction {
                // Reset the card for reuse
                resetCard()
            }
            .start()
    }
    
    private fun snapBackToCenter() {
        animate()
            .translationX(0f)
            .translationY(0f)
            .scaleX(originalScale)
            .scaleY(originalScale)
            .setDuration(200)
            .withEndAction {
                // Set elevation directly
                elevation = originalElevation
                
                // Hide info panel
                binding.infoPanel.animate()
                    .alpha(0f)
                    .setDuration(200)
                    .withEndAction {
                        binding.infoPanel.isVisible = false
                    }
                    .start()
                
                // Hide all hints
                binding.leftHint.alpha = 0f
                binding.rightHint.alpha = 0f
                binding.bottomHint.alpha = 0f
            }
            .start()
    }
    
    private fun resetCard() {
        translationX = 0f
        translationY = 0f
        scaleX = originalScale
        scaleY = originalScale
        elevation = originalElevation
        alpha = 1f
        
        binding.infoPanel.isVisible = false
        binding.infoPanel.alpha = 0f
        
        binding.leftHint.alpha = 0f
        binding.rightHint.alpha = 0f
        binding.bottomHint.alpha = 0f
    }
    
    fun bind(movie: Movie) {
        this.movie = movie
        
        Timber.d("MovieCardView: Binding movie ${movie.title} with watch state: ${movie.watchState}")
        
        // Load movie poster
        ImageLoader.loadMoviePoster(binding.moviePoster, movie.posterPath)
        
        // Set movie info
        binding.movieTitle.text = movie.title
        binding.movieYear.text = movie.releaseDate?.take(4) ?: "Unknown"
        binding.movieRating.text = movie.voteAverage?.toString() ?: "N/A"
        
        // Show appropriate stamp based on watch state
        updateStampVisibility(movie.watchState)
        
        // Debug: Check if stamp overlay is visible
        Timber.d("MovieCardView: Stamp overlay visibility after binding: ${binding.stampOverlay.visibility}")
    }
    
    private fun updateStampVisibility(watchState: WatchState) {
        val stampOverlay = binding.stampOverlay
        
        Timber.d("MovieCardView: Updating stamp visibility for ${movie?.title} with watch state: $watchState")
        
        when (watchState) {
            WatchState.WATCHED -> {
                Timber.d("MovieCardView: Setting WATCHED stamp for ${movie?.title}")
                stampOverlay.setImageResource(com.example.watchbook.R.drawable.ic_stamp_watched)
                stampOverlay.visibility = android.view.View.VISIBLE
            }
            WatchState.WILL_WATCH -> {
                Timber.d("MovieCardView: Setting WILL_WATCH stamp for ${movie?.title}")
                stampOverlay.setImageResource(com.example.watchbook.R.drawable.ic_stamp_willwatch)
                stampOverlay.visibility = android.view.View.VISIBLE
            }
            WatchState.NOT_INTERESTED -> {
                Timber.d("MovieCardView: Setting NOT_INTERESTED stamp for ${movie?.title}")
                stampOverlay.setImageResource(com.example.watchbook.R.drawable.ic_stamp_notinterested)
                stampOverlay.visibility = android.view.View.VISIBLE
            }
            WatchState.FAVOURITE -> {
                Timber.d("MovieCardView: Setting FAVOURITE stamp for ${movie?.title}")
                stampOverlay.setImageResource(com.example.watchbook.R.drawable.ic_stamp_favourite)
                stampOverlay.visibility = android.view.View.VISIBLE
            }
            WatchState.NONE -> {
                Timber.d("MovieCardView: Hiding stamp for ${movie?.title}")
                stampOverlay.visibility = android.view.View.GONE
            }
        }
        
        Timber.d("MovieCardView: Stamp overlay visibility set to: ${stampOverlay.visibility}")
    }
    
    fun setInteractive(interactive: Boolean) {
        this.isInteractive = interactive
        isClickable = true
        isFocusable = true
    }
    
    fun setOnWatchStateChanged(listener: (Movie, WatchState) -> Unit) {
        this.onWatchStateChanged = listener
    }
    
    fun setOnCardClicked(listener: (Movie) -> Unit) {
        this.onCardClicked = listener
    }
}

