package com.example.watchbook.domain.model

data class Video(
    val id: String,
    val key: String,
    val name: String,
    val site: String, // YouTube, Vimeo, etc.
    val size: Int, // 360, 480, 720, 1080
    val type: String, // Trailer, Teaser, Clip, etc.
    val official: Boolean,
    val publishedAt: String
) {
    fun isTrailer(): Boolean = type.equals("Trailer", ignoreCase = true)
    fun isYouTube(): Boolean = site.equals("YouTube", ignoreCase = true)
    
    fun getYouTubeUrl(): String? {
        return if (isYouTube()) {
            "https://www.youtube.com/watch?v=$key"
        } else null
    }
    
    fun getYouTubeThumbnail(): String? {
        return if (isYouTube()) {
            "https://img.youtube.com/vi/$key/maxresdefault.jpg"
        } else null
    }
}