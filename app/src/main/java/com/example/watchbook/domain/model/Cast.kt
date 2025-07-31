package com.example.watchbook.domain.model

data class Cast(
    val id: Int,
    val name: String,
    val character: String,
    val creditId: String,
    val order: Int,
    val profilePath: String?,
    val adult: Boolean,
    val gender: Int?, // 0 = not specified, 1 = female, 2 = male, 3 = non-binary
    val knownForDepartment: String,
    val originalName: String,
    val popularity: Double
) {
    fun getProfileImageUrl(size: String = "w185"): String? {
        return profilePath?.let { "https://image.tmdb.org/t/p/$size$it" }
    }
}

data class Crew(
    val id: Int,
    val name: String,
    val job: String,
    val department: String,
    val creditId: String,
    val profilePath: String?,
    val adult: Boolean,
    val gender: Int?,
    val knownForDepartment: String,
    val originalName: String,
    val popularity: Double
) {
    fun getProfileImageUrl(size: String = "w185"): String? {
        return profilePath?.let { "https://image.tmdb.org/t/p/$size$it" }
    }
}

data class MovieCredits(
    val cast: List<Cast>,
    val crew: List<Crew>
) {
    fun getTopCast(limit: Int = 9): List<Cast> {
        return cast
            .sortedBy { it.order }
            .take(limit)
    }
    
    fun getDirectors(): List<Crew> {
        return crew.filter { it.job.equals("Director", ignoreCase = true) }
    }
    
    fun getProducers(): List<Crew> {
        return crew.filter { it.job.contains("Producer", ignoreCase = true) }
    }
}