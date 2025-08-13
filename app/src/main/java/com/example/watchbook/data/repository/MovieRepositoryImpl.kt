// data/repository/MovieRepositoryImpl.kt
package com.example.watchbook.data.repository

import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.PagingData
import com.example.watchbook.data.local.dao.MovieStatusDao
import com.example.watchbook.data.local.entity.MovieStatusEntity
import com.example.watchbook.data.local.entity.WatchState
import com.example.watchbook.data.mapper.*
import com.example.watchbook.data.remote.HomeMoviesPagingSource
import com.example.watchbook.data.remote.api.TmdbApiService
import com.example.watchbook.domain.model.*
import com.example.watchbook.domain.repository.MovieRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import timber.log.Timber
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class MovieRepositoryImpl @Inject constructor(
    private val api: TmdbApiService,
    private val movieStatusDao: MovieStatusDao
) : MovieRepository {

    // Refresh trigger for watch state collections
    private val _refreshTrigger = MutableStateFlow(0L)
    
    // Cache for movie sections to avoid repeated API calls
    private val movieSectionCache = mutableMapOf<MovieCategory, List<Movie>>()

    override fun pagedMovies(category: MovieCategory): Flow<PagingData<Movie>> {
        // Create a fresh Pager instance each time to ensure complete isolation
        return Pager(
            config = PagingConfig(
                pageSize = 20,
                prefetchDistance = 5,
                initialLoadSize = 20
            ),
            pagingSourceFactory = { 
                // Create a completely new PagingSource instance each time
                HomeMoviesPagingSource(api, category, movieStatusDao) 
            }
        ).flow
    }

    // Enhanced Stamp Collection System Implementation
    override suspend fun toggleWatchedStatus(movieId: Int): Boolean {
        val currentState = movieStatusDao.getMovieWatchState(movieId)
        
        return when (currentState) {
            WatchState.WATCHED -> {
                // Remove from watched list
                movieStatusDao.removeWatchedMovie(movieId)
                false
            }
            else -> {
                // Add to watched list
                movieStatusDao.insertWatchedMovie(MovieStatusEntity(movieId, WatchState.WATCHED))
                true
            }
        }
    }

    override suspend fun setMovieWatchState(movieId: Int, watchState: WatchState): Boolean {
        return try {
            Timber.d("Repository: Setting watch state for movie $movieId to $watchState")
            val result = when (watchState) {
                WatchState.NONE -> {
                    Timber.d("Repository: Removing movie $movieId from watched list")
                    movieStatusDao.removeWatchedMovie(movieId)
                    Timber.d("Repository: Successfully removed movie $movieId from watched list")
                    false
                }
                else -> {
                    Timber.d("Repository: Adding movie $movieId to watched list with state $watchState")
                    val entity = MovieStatusEntity(movieId, watchState)
                    Timber.d("Repository: Created entity: $entity")
                    movieStatusDao.insertWatchedMovie(entity)
                    Timber.d("Repository: Successfully inserted movie $movieId with state $watchState")
                    true
                }
            }
            
            // Trigger refresh of watch state collections for any change, including NONE
            _refreshTrigger.value = System.currentTimeMillis()
            Timber.d("Repository: Triggered refresh of watch state collections")
            
            result
        } catch (e: Exception) {
            Timber.e(e, "Repository: Failed to set watch state for movie $movieId to $watchState")
            false
        }
    }

    override suspend fun getMovieWatchState(movieId: Int): WatchState {
        return movieStatusDao.getMovieWatchState(movieId) ?: WatchState.NONE
    }

    override fun getMoviesByWatchState(watchState: WatchState): Flow<List<Movie>> {
        return combine(
            movieStatusDao.getMovieIdsByWatchState(watchState),
            _refreshTrigger
        ) { movieIds, _ ->
            Timber.d("getMoviesByWatchState: Found ${movieIds.size} movies with state $watchState (refresh triggered)")
            if (movieIds.isEmpty()) {
                emptyList()
            } else {
                try {
                    // Try to get movies from popular movies first (most likely to have the watched movies)
                    val popularMovies = getMoviesForSection(MovieCategory.Popular, 100)
                    val nowPlayingMovies = getMoviesForSection(MovieCategory.NowPlaying, 100)
                    val topRatedMovies = getMoviesForSection(MovieCategory.TopRated, 100)
                    
                    // Combine all movies and filter by the requested watch state
                    val allMovies = popularMovies + nowPlayingMovies + topRatedMovies
                    
                    // Use distinctBy to remove duplicates based on movie ID
                    val uniqueMovies = allMovies.distinctBy { it.id }
                    Timber.d("Combined ${allMovies.size} movies, found ${uniqueMovies.size} unique movies")
                    
                    val moviesWithWatchState = uniqueMovies.filter { movie ->
                        movieIds.contains(movie.id)
                    }.map { movie ->
                        // Get the actual current watch state from the database for this specific movie
                        val actualWatchState = movieStatusDao.getMovieWatchState(movie.id) ?: WatchState.NONE
                        Timber.d("Repository: Movie ${movie.title} (ID: ${movie.id}) - requested state: $watchState, actual state: $actualWatchState")
                        movie.copy(
                            isWatched = (actualWatchState == WatchState.WATCHED),
                            watchState = actualWatchState
                        )
                    }
                    
                    Timber.d("Found ${moviesWithWatchState.size} movies with watch state $watchState from cached data")
                    moviesWithWatchState
                } catch (e: Exception) {
                    Timber.e(e, "Failed to fetch movies for watch state $watchState")
                    emptyList()
                }
            }
        }
    }

    override fun getMoviesCountByWatchState(watchState: WatchState): Flow<Int> {
        return movieStatusDao.getMoviesCountByWatchState(watchState)
    }
    
    override fun getMovieIdsByWatchState(watchState: WatchState): Flow<List<Int>> {
        return movieStatusDao.getMovieIdsByWatchState(watchState)
    }
    
    /**
     * Force refresh of watch state collections
     * This ensures that getMoviesByWatchState flows emit new data immediately
     */
    override fun refreshWatchStateCollections() {
        _refreshTrigger.value = System.currentTimeMillis()
        Timber.d("Repository: Manually triggered refresh of watch state collections")
    }

    override suspend fun getMovieById(movieId: Int): Movie? {
        // This method can't work without MovieDao, so we'll return null for now
        // In a real implementation, you'd either fetch from API or store movies locally
        Timber.w("getMovieById not implemented - MovieDao was removed")
        return null
    }

    override fun getWatchedMovies(): Flow<List<Movie>> {
        // Delegate to the unified method to avoid code duplication
        return getMoviesByWatchState(WatchState.WATCHED)
    }

    override fun getWatchedMoviesCount(): Flow<Int> {
        // Delegate to the unified method to avoid code duplication
        return getMoviesCountByWatchState(WatchState.WATCHED)
    }
    
    override fun getWatchedMovieIds(): Flow<List<Int>> {
        // Delegate to the unified method to avoid code duplication
        return getMovieIdsByWatchState(WatchState.WATCHED)
    }
    
    override suspend fun getMoviesForSection(category: MovieCategory, limit: Int): List<Movie> {
        try {
            Timber.d("Loading movies for section ${category.displayName} with limit $limit")
            
            val allMovies = mutableListOf<Movie>()
            var currentPage = 1
            
            // TMDB returns 20 movies per page, so calculate how many pages we need
            while (allMovies.size < limit && currentPage <= 5) { // Max 5 pages to avoid excessive API calls
                val response = when (category) {
                    MovieCategory.Popular -> api.popularMovies(page = currentPage)
                    MovieCategory.NowPlaying -> api.nowPlayingMovies(page = currentPage)
                    MovieCategory.Upcoming -> api.upcomingMovies(page = currentPage)
                    MovieCategory.TopRated -> api.topRatedMovies(page = currentPage)
                }
                
                if (response.results.isEmpty()) break // No more results
                
                val pageMovies = response.results.map { movieDto -> movieDto.toDomain() }
                allMovies.addAll(pageMovies)
                
                Timber.d("Loaded ${pageMovies.size} movies from page $currentPage for ${category.displayName}")
                currentPage++
            }
            
            val finalMovies = allMovies.take(limit)
            Timber.d("Final result: ${finalMovies.size} movies for section ${category.displayName}")
            return finalMovies
        } catch (e: Exception) {
            Timber.e(e, "Failed to load movies for section ${category.displayName}")
            return emptyList()
        }
    }

    // Movie Details Implementation
    override suspend fun getMovieDetails(movieId: Int): MovieDetails? {
        return try {
            val detailsDto = api.movieDetails(movieId)
            val watchState = movieStatusDao.getMovieWatchState(movieId) ?: WatchState.NONE
            val isWatched = watchState == WatchState.WATCHED
            val base = detailsDto.toDomain(isWatched, watchState)
            // Attach region-specific watch providers if available
            val providersResponse = try { api.movieWatchProviders(movieId) } catch (_: Exception) { null }
            val userRegion = java.util.Locale.getDefault().country
            val regionDto = providersResponse?.results?.get(userRegion)
            val providers = regionDto?.let { region ->
                com.example.watchbook.domain.model.WatchProviders(
                    link = region.link,
                    flatrate = (region.flatrate ?: emptyList()).map { dto ->
                        com.example.watchbook.domain.model.WatchProvider(
                            id = dto.providerId,
                            name = dto.providerName,
                            logoPath = dto.logoPath,
                            displayPriority = dto.displayPriority
                        )
                    }.sortedBy { it.displayPriority },
                    rent = (region.rent ?: emptyList()).map { dto ->
                        com.example.watchbook.domain.model.WatchProvider(
                            id = dto.providerId,
                            name = dto.providerName,
                            logoPath = dto.logoPath,
                            displayPriority = dto.displayPriority
                        )
                    }.sortedBy { it.displayPriority },
                    buy = (region.buy ?: emptyList()).map { dto ->
                        com.example.watchbook.domain.model.WatchProvider(
                            id = dto.providerId,
                            name = dto.providerName,
                            logoPath = dto.logoPath,
                            displayPriority = dto.displayPriority
                        )
                    }.sortedBy { it.displayPriority }
                )
            }
            base.copy(userRegionProviders = providers)
        } catch (e: Exception) {
            Timber.e(e, "Failed to load movie details for ID: $movieId")
            null
        }
    }

    override suspend fun getMovieVideos(movieId: Int): List<Video> {
        return try {
            val videosResponse = api.movieVideos(movieId)
            videosResponse.toDomain()
        } catch (e: Exception) {
            Timber.e(e, "Failed to load movie videos for ID: $movieId")
            emptyList()
        }
    }

    override suspend fun getMovieImages(movieId: Int): MovieImages? {
        return try {
            val imagesResponse = api.movieImages(movieId)
            imagesResponse.toDomain()
        } catch (e: Exception) {
            Timber.e(e, "Failed to load movie images for ID: $movieId")
            null
        }
    }

    override suspend fun getMovieCredits(movieId: Int): MovieCredits? {
        return try {
            val creditsResponse = api.movieCredits(movieId)
            creditsResponse.toDomain()
        } catch (e: Exception) {
            Timber.e(e, "Failed to load movie credits for ID: $movieId")
            null
        }
    }

    override suspend fun getSimilarMovies(movieId: Int): List<Movie> {
        return try {
            val response = api.similarMovies(movieId)
            response.results.map { it.toDomain() }
        } catch (e: Exception) {
            Timber.e(e, "Failed to load similar movies for ID: $movieId")
            emptyList()
        }
    }

    override suspend fun getMovieReviews(movieId: Int): List<Review> {
        return try {
            val reviewsResponse = api.movieReviews(movieId)
            reviewsResponse.toDomain()
        } catch (e: Exception) {
            Timber.e(e, "Failed to load movie reviews for ID: $movieId")
            emptyList()
        }
    }

    override suspend fun getAllGenres(): List<Genre> {
        // 1) Try in-memory cache
        // genresCache?.let { return it } // Removed genresCache

        // 2) Try DB cache
        // val dbGenres = try { genreDao.getAll() } catch (_: Exception) { emptyList() }
        // if (dbGenres.isNotEmpty()) {
        //     val domain = dbGenres.map { Genre(it.id, it.name) }
        //     genresCache = domain
        //     return domain
        // }

        // 3) Fallback to API and persist
        return try {
            val genresResponse = api.movieGenres()
            val genres = genresResponse.toDomain()
            // genresCache = genres // Removed genresCache
            // persist
            // try { genreDao.upsertAll(genres.map { GenreEntity(it.id, it.name) }) } catch (_: Exception) {}
            genres
        } catch (e: Exception) {
            Timber.e(e, "❌ Failed to load genres from API")
            emptyList()
        }
    }

    override suspend fun getGenresByIds(genreIds: List<Int>): List<Genre> {
        if (genreIds.isEmpty()) {
            Timber.d("🎭 getGenresByIds: Empty genre IDs provided")
            return emptyList()
        }
        
        Timber.d("🎭 getGenresByIds: Looking for genres with IDs: $genreIds")
        val allGenres = getAllGenres()
        val foundGenres = allGenres.filter { genre -> genreIds.contains(genre.id) }
        Timber.d("🎭 getGenresByIds: Found ${foundGenres.size} matching genres: ${foundGenres.map { "${it.id}:${it.name}" }}")
        return foundGenres
    }
}
