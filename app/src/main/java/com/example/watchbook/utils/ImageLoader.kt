package com.example.watchbook.utils

import android.content.Context
import android.widget.ImageView
import coil.ImageLoader as CoilImageLoader
import coil.load
import coil.request.ImageRequest
import com.example.watchbook.R

/**
 * Utility class for loading images with consistent TMDB configurations.
 * Provides standardized image loading across all adapters.
 */
object ImageLoader {
    
    // TMDB Image base URLs for different sizes
    private const val TMDB_BASE_URL = "https://image.tmdb.org/t/p/"
    
    // Standard image sizes
    const val SIZE_W342 = "w342"      // For movie posters in lists
    const val SIZE_W500 = "w500"      // For larger movie posters
    const val SIZE_W780 = "w780"      // For backdrop images
    const val SIZE_W1280 = "w1280"    // For large backdrop images
    const val SIZE_ORIGINAL = "original" // For full resolution
    
    /**
     * Loads a movie poster image with standard configuration.
     * Uses w342 size for optimal list performance.
     * 
     * @param imageView The ImageView to load the image into
     * @param posterPath The poster path from TMDB (without base URL)
     */
    fun loadMoviePoster(imageView: ImageView, posterPath: String?) {
        val imageUrl = posterPath?.let { "$TMDB_BASE_URL$SIZE_W342$it" } ?: ""
        
        imageView.load(imageUrl) {
            placeholder(R.drawable.placeholder_movie)
            error(R.drawable.placeholder_movie)
            crossfade(300)
            // Enable memory and disk caching for better performance
            memoryCachePolicy(coil.request.CachePolicy.ENABLED)
            diskCachePolicy(coil.request.CachePolicy.ENABLED)
        }
    }
    
    /**
     * Loads a movie poster image with custom size.
     * 
     * @param imageView The ImageView to load the image into
     * @param posterPath The poster path from TMDB (without base URL)
     * @param size The image size (use SIZE_* constants)
     */
    fun loadMoviePoster(imageView: ImageView, posterPath: String?, size: String) {
        val imageUrl = posterPath?.let { "$TMDB_BASE_URL$size$it" } ?: ""
        
        imageView.load(imageUrl) {
            placeholder(R.drawable.placeholder_movie)
            error(R.drawable.placeholder_movie)
            crossfade(300)
            // Enable memory and disk caching for better performance
            memoryCachePolicy(coil.request.CachePolicy.ENABLED)
            diskCachePolicy(coil.request.CachePolicy.ENABLED)
        }
    }
    
    /**
     * Preloads a list of movie posters into cache for smoother scrolling.
     * Call this to preload images that will be visible soon.
     * 
     * @param context The context to use for image loading
     * @param posterPaths List of poster paths to preload
     * @param size The image size to preload (use SIZE_* constants)
     */
    fun preloadMoviePosters(context: Context, posterPaths: List<String?>, size: String = SIZE_W342) {
        val imageLoader = CoilImageLoader(context)
        
        posterPaths.forEach { posterPath ->
            posterPath?.let {
                val imageUrl = "$TMDB_BASE_URL$size$it"
                val request = ImageRequest.Builder(context)
                    .data(imageUrl)
                    .memoryCachePolicy(coil.request.CachePolicy.ENABLED)
                    .diskCachePolicy(coil.request.CachePolicy.ENABLED)
                    .build()
                imageLoader.enqueue(request)
            }
        }
    }
    
    /**
     * Loads a backdrop image for featured/detail views.
     * Uses w1280 size for high quality display.
     * 
     * @param imageView The ImageView to load the image into
     * @param backdropPath The backdrop path from TMDB (without base URL)
     * @param fallbackPosterPath Optional poster path to use if backdrop is null
     */
    fun loadBackdropImage(imageView: ImageView, backdropPath: String?, fallbackPosterPath: String? = null) {
        val imagePath = backdropPath ?: fallbackPosterPath
        val imageUrl = imagePath?.let { "$TMDB_BASE_URL$SIZE_W1280$it" } ?: ""
        
        imageView.load(imageUrl) {
            placeholder(R.drawable.placeholder_movie)
            error(R.drawable.placeholder_movie)
            crossfade(true)
        }
    }
    
    /**
     * Loads a profile image for cast members.
     * Uses w342 size for profile images.
     * 
     * @param imageView The ImageView to load the image into
     * @param profilePath The profile path from TMDB (without base URL)
     */
    fun loadProfileImage(imageView: ImageView, profilePath: String?) {
        val imageUrl = profilePath?.let { "$TMDB_BASE_URL$SIZE_W342$it" } ?: ""
        
        imageView.load(imageUrl) {
            placeholder(R.drawable.placeholder_movie)
            error(R.drawable.placeholder_movie)
            crossfade(true)
        }
    }
}



