package com.example.watchbook.domain.model

data class Image(
    val filePath: String,
    val aspectRatio: Double,
    val height: Int,
    val width: Int,
    val language: String?,
    val voteAverage: Double,
    val voteCount: Int
) {
    fun getFullUrl(baseUrl: String = "https://image.tmdb.org/t/p/original"): String {
        return "$baseUrl$filePath"
    }
    
    fun getThumbnailUrl(size: String = "w300"): String {
        return "https://image.tmdb.org/t/p/$size$filePath"
    }
}

data class MovieImages(
    val backdrops: List<Image>,
    val logos: List<Image>,
    val posters: List<Image>
) {
    fun getBestLogo(): Image? {
        return logos
            .filter { it.language == "en" || it.language == null }
            .maxByOrNull { it.voteAverage * it.voteCount }
    }
    
    fun getBestBackdrop(): Image? {
        return backdrops
            .maxByOrNull { it.voteAverage * it.voteCount }
    }
}