package com.example.watchbook.domain.model

/**
 * Search and filtering models for movie search functionality
 */

enum class MovieStatus(val displayName: String, val dbKey: String) { // Added dbKey for mapping
    FAVOURITE("Favourite", "favourite"),
    WATCHED("Watched", "watched"),
    WILL_WATCH("Will Watch", "will_watch"), // Or "want_to_watch" - match your DB
    NOT_INTERESTED("Not Interested", "not_interested"),
    NOT_MARKED("Not Marked", "not_marked")
    // Consider if you need a status for movies with NO status set yet in your DB
    // UNKNOWN("Unknown", "unknown") // Or similar
}

data class SearchFilters(
    val yearRange: IntRange? = null,
    val lengthRange: IntRange? = null, // Runtime in minutes
    val streamingProviders: List<StreamingProvider> = emptyList(),
    val genres: List<Int> = emptyList(), // Genre IDs for TMDB API
    val countries: List<Country> = emptyList(), // Multiple countries support
    val includeAdult: Boolean = false,
    val selectedMovieStatuses: Set<MovieStatus> = emptySet(), // Empty set means show all movies
    val minRating: Float? = null,
    val maxRating: Float? = null
) {
    fun isEmpty(): Boolean {
        return yearRange == null &&
                lengthRange == null &&
                streamingProviders.isEmpty() &&
                genres.isEmpty() &&
                countries.isEmpty() &&
                minRating == null &&
                maxRating == null &&
                includeAdult == false && // Adult content is always filtered out
                selectedMovieStatuses.isEmpty() // Consider empty status set as "no filters"
    }
    
    fun hasClientSideFilters(): Boolean {
        return lengthRange != null || (selectedMovieStatuses.size != MovieStatus.values().size)
    }
    
    fun getTmdbSupportedFilters(): SearchFilters {
        return copy(
            lengthRange = null, // Not supported by TMDB, handle client-side
        )
    }
}

data class SearchSorting(
    val criteria: SortCriteria = SortCriteria.POPULARITY,
    val order: SortOrder = SortOrder.DESCENDING
) {
    fun toTmdbSortBy(): String {
        val criterion = when (criteria) {
            SortCriteria.RELEASE_DATE -> "primary_release_date"
            SortCriteria.POPULARITY -> "popularity"
            SortCriteria.REVENUE -> "revenue" 
            SortCriteria.VOTE_AVERAGE -> "vote_average"
            SortCriteria.LENGTH -> "popularity" // TMDB doesn't support runtime sorting directly
        }
        val direction = when (order) {
            SortOrder.ASCENDING -> "asc"
            SortOrder.DESCENDING -> "desc"
        }
        return "$criterion.$direction"
    }
    
    fun requiresClientSideSorting(): Boolean {
        return criteria == SortCriteria.LENGTH
    }
}

enum class SortCriteria(val displayName: String) {
    RELEASE_DATE("Release Date"),
    POPULARITY("Popularity"),
    REVENUE("Revenue"),
    VOTE_AVERAGE("Rating"),
    LENGTH("Length")
}

enum class SortOrder(val displayName: String) {
    ASCENDING("Ascending"),
    DESCENDING("Descending")
}

data class StreamingProvider(
    val id: Int,
    val name: String,
    val logoPath: String?
) {
    companion object {
        // Popular streaming providers with their TMDB IDs
        val NETFLIX = StreamingProvider(8, "Netflix", "/t2yyOv40HZeVlLjYsCsPHnWLk4W.jpg")
        val DISNEY_PLUS = StreamingProvider(337, "Disney Plus", "/7rwgEs15tFwyR9NPQ5vpzxTj19Q.jpg")
        val AMAZON_PRIME = StreamingProvider(119, "Amazon Prime Video", "/dQeAar5H991VYporEjUspolDarG.jpg")
        val HULU = StreamingProvider(15, "Hulu", "/giwM8XX4V2AQb9vsoN7yti82tKK.jpg")
        val HBO_MAX = StreamingProvider(384, "HBO Max", "/zxrVdFjIjLqkfnwyghnfywTn3Lh.jpg")
        val APPLE_TV = StreamingProvider(350, "Apple TV Plus", "/6uhKBfmtzFqOcLousHwZuzcrScK.jpg")
        
        fun getPopularProviders() = listOf(
            NETFLIX, DISNEY_PLUS, AMAZON_PRIME, HULU, HBO_MAX, APPLE_TV
        )
    }
}

data class SearchQuery(
    val text: String? = null,
    val filters: SearchFilters = SearchFilters(),
    val sorting: SearchSorting = SearchSorting()
) {
    fun isTextSearch(): Boolean = !text.isNullOrBlank()
    fun hasFilters(): Boolean = !filters.isEmpty()
    fun isEmptyQuery(): Boolean = text.isNullOrBlank() && filters.isEmpty()
}

data class SearchResult(
    val movies: List<Movie>,
    val totalResults: Int,
    val currentPage: Int,
    val totalPages: Int,
    val hasNextPage: Boolean = currentPage < totalPages
)

/**
 * Country model for filtering
 */
data class Country(
    val code: String, // ISO 3166-1 alpha-2 code
    val name: String
) {
    companion object {
        fun getPopularCountries() = listOf(
            Country("US", "United States"),
            Country("GB", "United Kingdom"), 
            Country("CA", "Canada"),
            Country("FR", "France"),
            Country("DE", "Germany"),
            Country("IT", "Italy"),
            Country("ES", "Spain"),
            Country("JP", "Japan"),
            Country("KR", "South Korea"),
            Country("IN", "India"),
            Country("AU", "Australia"),
            Country("BR", "Brazil"),
            Country("MX", "Mexico"),
            Country("TR", "Turkey"),
            Country("RU", "Russia"),
            Country("CN", "China"),
            Country("AR", "Argentina"),
            Country("CL", "Chile"),
            Country("CO", "Colombia"),
            Country("PE", "Peru"),
            Country("VE", "Venezuela"),
            Country("EG", "Egypt"),
            Country("ZA", "South Africa"),
            Country("NG", "Nigeria"),
            Country("KE", "Kenya"),
            Country("MA", "Morocco"),
            Country("TH", "Thailand"),
            Country("ID", "Indonesia"),
            Country("MY", "Malaysia"),
            Country("PH", "Philippines"),
            Country("SG", "Singapore"),
            Country("VN", "Vietnam"),
            Country("NL", "Netherlands"),
            Country("BE", "Belgium"),
            Country("CH", "Switzerland"),
            Country("AT", "Austria"),
            Country("SE", "Sweden"),
            Country("NO", "Norway"),
            Country("DK", "Denmark"),
            Country("FI", "Finland"),
            Country("PL", "Poland"),
            Country("CZ", "Czech Republic"),
            Country("HU", "Hungary"),
            Country("RO", "Romania"),
            Country("BG", "Bulgaria"),
            Country("HR", "Croatia"),
            Country("SI", "Slovenia"),
            Country("SK", "Slovakia"),
            Country("LT", "Lithuania"),
            Country("LV", "Latvia"),
            Country("EE", "Estonia"),
            Country("IE", "Ireland"),
            Country("PT", "Portugal"),
            Country("GR", "Greece"),
            Country("IL", "Israel"),
            Country("SA", "Saudi Arabia"),
            Country("AE", "United Arab Emirates"),
            Country("QA", "Qatar"),
            Country("KW", "Kuwait"),
            Country("BH", "Bahrain"),
            Country("OM", "Oman"),
            Country("JO", "Jordan"),
            Country("LB", "Lebanon"),
            Country("IQ", "Iraq"),
            Country("IR", "Iran"),
            Country("PK", "Pakistan"),
            Country("BD", "Bangladesh"),
            Country("LK", "Sri Lanka"),
            Country("NP", "Nepal"),
            Country("MM", "Myanmar"),
            Country("KH", "Cambodia"),
            Country("LA", "Laos"),
            Country("NZ", "New Zealand"),
            Country("FJ", "Fiji"),
            Country("TW", "Taiwan"),
            Country("HK", "Hong Kong"),
            Country("MO", "Macau")
        )
    }
}