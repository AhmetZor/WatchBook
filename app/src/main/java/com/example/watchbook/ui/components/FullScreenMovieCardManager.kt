package com.example.watchbook.ui.components

import android.content.Context
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.MotionEvent
import androidx.core.view.isVisible
import androidx.activity.OnBackPressedCallback
import androidx.activity.OnBackPressedDispatcherOwner
import com.example.watchbook.databinding.OverlayFullScreenMovieCardBinding
import com.example.watchbook.domain.model.Movie
import com.example.watchbook.domain.model.WatchState
import timber.log.Timber

class FullScreenMovieCardManager(
    private val context: Context,
    private val parentView: ViewGroup
) {
    
    private var overlayBinding: OverlayFullScreenMovieCardBinding? = null
    private var currentMovie: Movie? = null
    private var onWatchStateChanged: ((Movie, WatchState) -> Unit)? = null
    private var onCardClicked: ((Movie) -> Unit)? = null
    private var backPressedCallback: OnBackPressedCallback? = null
    private var backDispatcherOwner: OnBackPressedDispatcherOwner? = null
    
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
        
        // Capture and blur the background
        captureAndBlurBackground()
        
        // Position the card centered on screen for a cleaner look
        positionCardAtTouch(sourceView, initialTouchX, initialTouchY)
        
        // Show the overlay immediately
        overlayBinding?.root?.isVisible = true
        registerBackPressedHandler()
        
        // Bind the movie data
        // Pass helpers via tag for rating/genres resolution inside the card
        overlayBinding?.fullScreenCard?.let { card ->
            // Provide genre resolver function through a view tag to avoid tight coupling
            val resolver = try {
                (parentView.getTag(com.example.watchbook.R.id.tag_genre_resolver) as? (List<Int>) -> String)
            } catch (_: Exception) { null }
            card.setTag(com.example.watchbook.R.id.tag_genre_resolver, resolver)
            // Optionally pass details if available for rating (same tag on parent)
            val details = try { parentView.getTag(com.example.watchbook.R.id.tag_movie_details) as? com.example.watchbook.domain.model.MovieDetails } catch (_: Exception) { null }
            card.setTag(com.example.watchbook.R.id.tag_movie_details, details)
            // Initialize the relative starting point inside the card
            // Use raw coordinates for consistent delta calculations
            card.setInitialTouch(initialTouchX, initialTouchY)
            card.bind(movie)
        }
        
        // Set up listeners
        overlayBinding?.fullScreenCard?.setOnWatchStateChanged { clickedMovie: com.example.watchbook.domain.model.Movie, watchState: com.example.watchbook.domain.model.WatchState ->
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
            // Calculate the delta movement (raw coords)
            val deltaX = touchX - lastTouchX
            val deltaY = touchY - lastTouchY
            
            // Move the card with the finger
            card.translationX += deltaX
            card.translationY += deltaY
            
            // Convert to card-local coordinates before updating feedback
            // Use raw screen coordinates directly; the card knows the raw start
            card.updateDragFeedbackFromManager(touchX, touchY)
            
            lastTouchX = touchX
            lastTouchY = touchY
        }
    }
    
    fun handleTouchUp(touchX: Float, touchY: Float) {
        if (!isSeamlessInteractionActive) return
        
        overlayBinding?.fullScreenCard?.let { card ->
            // End the drag and determine action using card-local coordinates
            // Use raw screen coordinates directly; the card knows the raw start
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
        
        // Add to parent. Keep INVISIBLE until background is captured, so snapshot doesn't include the overlay itself
        overlayBinding?.root?.visibility = View.INVISIBLE
        parentView.addView(overlayBinding?.root)
        overlayBinding?.root?.bringToFront()
        // Card should be above overlays; overlays remain behind
        overlayBinding?.backgroundOverlay?.elevation = 0f
        overlayBinding?.backgroundImage?.elevation = 0f
        overlayBinding?.fullScreenCard?.elevation = 100f
        parentView.requestLayout()
        
        // Set up background click to dismiss
        overlayBinding?.backgroundOverlay?.setOnClickListener {
            hideFullScreenCard()
        }

        // Enable direct swipe interactions on the card after it's shown
        overlayBinding?.fullScreenCard?.setOnTouchListener { view, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    // Start a new drag session relative to this touch
                    isSeamlessInteractionActive = true
                    initialTouchX = event.rawX
                    initialTouchY = event.rawY
                    lastTouchX = initialTouchX
                    lastTouchY = initialTouchY
                    overlayBinding?.fullScreenCard?.setInitialTouch(initialTouchX, initialTouchY)
                    parentView.requestDisallowInterceptTouchEvent(true)
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    if (isSeamlessInteractionActive) {
                        handleTouchMove(event.rawX, event.rawY)
                        true
                    } else false
                }
                MotionEvent.ACTION_UP -> {
                    if (isSeamlessInteractionActive) {
                        handleTouchUp(event.rawX, event.rawY)
                        isSeamlessInteractionActive = false
                        true
                    } else false
                }
                MotionEvent.ACTION_CANCEL -> {
                    if (isSeamlessInteractionActive) {
                        handleTouchCancel()
                        isSeamlessInteractionActive = false
                        true
                    } else false
                }
                else -> false
            }
        }
    }
    
    private fun captureAndBlurBackground() {
        val binding = overlayBinding ?: return
        // Make root invisible while we take the snapshot so it doesn't get captured
        binding.root.visibility = View.INVISIBLE
        try {
            val width = parentView.width.coerceAtLeast(1)
            val height = parentView.height.coerceAtLeast(1)
            val bitmap = android.graphics.Bitmap.createBitmap(width, height, android.graphics.Bitmap.Config.ARGB_8888)
            val canvas = android.graphics.Canvas(bitmap)
            parentView.draw(canvas)
            binding.backgroundImage.setImageBitmap(bitmap)

            // Remove blur effect entirely to eliminate blocky/censored appearance
            // Rely on the overlay for background dimming
            binding.backgroundImage.setRenderEffect(null)

            // Now show root and animate layers
            binding.root.visibility = View.VISIBLE
            binding.backgroundImage.animate().alpha(0.3f).setDuration(250).start()
        } catch (_: Exception) {
            binding.root.visibility = View.VISIBLE
        }

        binding.backgroundOverlay.alpha = 0f
        binding.backgroundOverlay.animate()?.alpha(0.9f)?.setDuration(250)?.start()
    }
    
    private fun positionCardAtTouch(sourceView: View, touchX: Float, touchY: Float) {
        overlayBinding?.fullScreenCard?.let { card ->
            // Position the card centered on screen for a cleaner look
            card.translationX = 0f
            card.translationY = 0f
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
            binding.fullScreenCard.animate()
                .alpha(0f)
                .setDuration(200)
                .withEndAction {
                    binding.root.isVisible = false
                    binding.fullScreenCard.alpha = 1f
                }
                .start()
            
            binding.backgroundOverlay.animate()
                .alpha(0f)
                .setDuration(200)
                .start()
        }
        
        isSeamlessInteractionActive = false
        unregisterBackPressedHandler()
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
        unregisterBackPressedHandler()
    }

    private fun registerBackPressedHandler() {
        if (backPressedCallback != null) return
        val owner = (parentView.context as? OnBackPressedDispatcherOwner)
            ?: (context as? OnBackPressedDispatcherOwner)
        backDispatcherOwner = owner
        val callback = object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (isShowing()) {
                    hideFullScreenCard()
                } else {
                    // Pass through to next handler
                    isEnabled = false
                    backDispatcherOwner?.onBackPressedDispatcher?.onBackPressed()
                }
            }
        }
        backPressedCallback = callback
        owner?.onBackPressedDispatcher?.addCallback(callback)
    }

    private fun unregisterBackPressedHandler() {
        try {
            backPressedCallback?.remove()
        } catch (_: Exception) { }
        backPressedCallback = null
    }
}


