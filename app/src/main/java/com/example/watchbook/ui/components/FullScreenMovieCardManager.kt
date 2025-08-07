package com.example.watchbook.ui.components

import android.content.Context
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.view.isVisible
import com.example.watchbook.databinding.OverlayFullScreenMovieCardBinding
import com.example.watchbook.domain.model.Movie
import com.example.watchbook.data.local.entity.WatchState
import timber.log.Timber

class FullScreenMovieCardManager(
    private val context: Context,
    private val parentView: ViewGroup
) {
    
    private var overlayBinding: OverlayFullScreenMovieCardBinding? = null
    private var currentMovie: Movie? = null
    private var onWatchStateChanged: ((Movie, WatchState) -> Unit)? = null
    private var onCardClicked: ((Movie) -> Unit)? = null
    
    // Seamless touch tracking
    private var isSeamlessInteractionActive = false
    private var initialTouchX = 0f
    private var initialTouchY = 0f
    private var lastTouchX = 0f
    private var lastTouchY = 0f
    
    fun startSeamlessInteraction(
        movie: Movie,
        initialTouchX: Float,
        initialTouchY: Float,
        sourceView: View,
        onWatchStateChanged: ((Movie, WatchState) -> Unit)? = null,
        onCardClicked: ((Movie) -> Unit)? = null
    ) {
        this.currentMovie = movie
        this.onWatchStateChanged = onWatchStateChanged
        this.onCardClicked = onCardClicked
        this.initialTouchX = initialTouchX
        this.initialTouchY = initialTouchY
        this.lastTouchX = initialTouchX
        this.lastTouchY = initialTouchY
        this.isSeamlessInteractionActive = true
        
        // Create overlay if it doesn't exist
        if (overlayBinding == null) {
            createOverlay()
        }
        
        // Prevent parent from intercepting touch events
        parentView.requestDisallowInterceptTouchEvent(true)
        
        // Capture the background
        captureAndBlurBackground()
        
        // Position the card at the exact touch location
        positionCardAtTouch(sourceView, initialTouchX, initialTouchY)
        
        // Show the overlay immediately
        overlayBinding?.root?.isVisible = true
        
        // Bind the movie data
        overlayBinding?.fullScreenCard?.bind(movie)
        
        // Set up listeners
        overlayBinding?.fullScreenCard?.setOnWatchStateChanged { clickedMovie, watchState ->
            Timber.d("FullScreenMovieCardManager: ${clickedMovie.title} marked as $watchState")
            onWatchStateChanged?.invoke(clickedMovie, watchState)
        }
        
        overlayBinding?.fullScreenCard?.setOnCardClicked { clickedMovie ->
            Timber.d("FullScreenMovieCardManager: Card clicked: ${clickedMovie.title}")
            onCardClicked?.invoke(clickedMovie)
        }
        
        overlayBinding?.fullScreenCard?.setOnDismiss {
            hideFullScreenCard()
        }
        
        Timber.d("Started seamless interaction for ${movie.title}")
    }
    
    fun handleTouchMove(touchX: Float, touchY: Float) {
        if (!isSeamlessInteractionActive) return
        
        overlayBinding?.fullScreenCard?.let { card ->
            // Calculate the delta movement
            val deltaX = touchX - lastTouchX
            val deltaY = touchY - lastTouchY
            
            // Move the card with the finger
            card.translationX += deltaX
            card.translationY += deltaY
            
            // Update the card's drag feedback
            card.updateDragFeedbackFromManager(touchX, touchY)
            
            lastTouchX = touchX
            lastTouchY = touchY
        }
    }
    
    fun handleTouchUp(touchX: Float, touchY: Float) {
        if (!isSeamlessInteractionActive) return
        
        overlayBinding?.fullScreenCard?.let { card ->
            // End the drag and determine action
            card.endDragFromManager(touchX, touchY)
        }
        
        isSeamlessInteractionActive = false
        parentView.requestDisallowInterceptTouchEvent(false)
        
        Timber.d("Ended seamless interaction")
    }
    
    fun handleTouchCancel() {
        if (!isSeamlessInteractionActive) return
        
        overlayBinding?.fullScreenCard?.let { card ->
            // Cancel the drag
            card.cancelDragFromManager()
        }
        
        isSeamlessInteractionActive = false
        parentView.requestDisallowInterceptTouchEvent(false)
        
        Timber.d("Cancelled seamless interaction")
    }
    
    private fun createOverlay() {
        overlayBinding = OverlayFullScreenMovieCardBinding.inflate(LayoutInflater.from(context), parentView, false)
        
        // Add to parent
        parentView.addView(overlayBinding?.root)
        
        // Set up background click to dismiss
        overlayBinding?.backgroundOverlay?.setOnClickListener {
            hideFullScreenCard()
        }
    }
    
    private fun captureAndBlurBackground() {
        // For now, we'll use a simple dark overlay
        overlayBinding?.backgroundOverlay?.alpha = 0f
        overlayBinding?.backgroundOverlay?.animate()
            ?.alpha(0.8f)
            ?.setDuration(300)
            ?.start()
    }
    
    private fun positionCardAtTouch(sourceView: View, touchX: Float, touchY: Float) {
        overlayBinding?.fullScreenCard?.let { card ->
            // Get the source view's position relative to the parent
            val location = IntArray(2)
            sourceView.getLocationInWindow(location)
            
            // Calculate the center position
            val centerX = parentView.width / 2f
            val centerY = parentView.height / 2f
            
            // Position the card at the exact touch location
            card.translationX = location[0] - centerX + sourceView.width / 2f
            card.translationY = location[1] - centerY + sourceView.height / 2f
            
            // Start at normal size since card is now smaller
            card.scaleX = 1.0f
            card.scaleY = 1.0f
            card.elevation = 16f
        }
    }
    
    fun hideFullScreenCard() {
        overlayBinding?.let { binding ->
            // Re-enable parent touch events
            parentView.requestDisallowInterceptTouchEvent(false)
            
            // Animate out
            binding.fullScreenCard?.animate()
                ?.alpha(0f)
                ?.setDuration(200)
                ?.withEndAction {
                    binding.root.isVisible = false
                    binding.fullScreenCard?.alpha = 1f
                }
                ?.start()
            
            binding.backgroundOverlay?.animate()
                ?.alpha(0f)
                ?.setDuration(200)
                ?.start()
        }
        
        isSeamlessInteractionActive = false
    }
    
    fun isShowing(): Boolean {
        return overlayBinding?.root?.isVisible == true
    }
    
    fun destroy() {
        overlayBinding?.let { binding ->
            parentView.removeView(binding.root)
            overlayBinding = null
        }
        isSeamlessInteractionActive = false
    }
}


