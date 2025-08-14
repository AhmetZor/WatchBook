package com.example.watchbook.data.remote

import androidx.paging.PagingSource
import androidx.paging.PagingState
import com.example.watchbook.data.local.dao.MovieStatusDao
import com.example.watchbook.domain.model.WatchState
import com.example.watchbook.data.mapper.toDomain
import com.example.watchbook.data.remote.api.TmdbApiService
import com.example.watchbook.domain.model.Movie
import com.example.watchbook.domain.model.MovieCategory
import kotlinx.coroutines.flow.first
import timber.log.Timber

class HomeMoviesPagingSource(
    private val api: TmdbApiService,
    private val category: MovieCategory,
    private val movieStatusDao: MovieStatusDao
) : PagingSource<Int, Movie>() {
    
    // Add a unique identifier to ensure each PagingSource is completely isolated
    private val uniqueId = System.currentTimeMillis() + category.hashCode() + this.hashCode()
    
    init {
        Timber.d("Created HomeMoviesPagingSource for ${category::class.simpleName} with unique ID: $uniqueId")
    }

    override suspend fun load(params: LoadParams<Int>): LoadResult<Int, Movie> {
        return try {
            val page = params.key ?: 1
            val watchedIds = movieStatusDao.getMovieIdsByWatchState(WatchState.WATCHED).first().toSet()
            val willWatchIds = movieStatusDao.getMovieIdsByWatchState(WatchState.WILL_WATCH).first().toSet()
            val notInterestedIds = movieStatusDao.getMovieIdsByWatchState(WatchState.NOT_INTERESTED).first().toSet()
            val favouriteIds = movieStatusDao.getMovieIdsByWatchState(WatchState.FAVOURITE).first().toSet()
            
            Timber.d("Loading home page: $page for category: ${category::class.simpleName} with PagingSource ID: $uniqueId")
            
			val (fetchedMovies, totalPages) = when (category) {
                MovieCategory.Popular -> api.popularMovies(page).let { resp -> resp.results.map { it.toDomain() } to resp.total_pages }
                MovieCategory.NowPlaying -> api.nowPlayingMovies(page).let { resp -> resp.results.map { it.toDomain() } to resp.total_pages }
                MovieCategory.Upcoming -> api.upcomingMovies(page).let { resp -> resp.results.map { it.toDomain() } to resp.total_pages }
                MovieCategory.TopRated -> api.topRatedMovies(page).let { resp -> resp.results.map { it.toDomain() } to resp.total_pages }
                MovieCategory.ComingSoon -> api.discoverMovies(
                    page = page,
                    sortBy = "popularity.desc",
                    primaryReleaseDateGte = java.time.LocalDate.now().toString(),
                    primaryReleaseDateLte = java.time.LocalDate.now().plusDays(60).toString()
                ).let { resp -> resp.results.map { it.toDomain() } to resp.total_pages }
                MovieCategory.CriticallyAcclaimed -> api.discoverMovies(
                    page = page,
                    sortBy = "vote_average.desc",
                    voteAverageGte = 7.5f,
                    voteCountGte = 1000
                ).let { resp -> resp.results.map { it.toDomain() } to resp.total_pages }
                MovieCategory.HiddenGems -> api.discoverMovies(
                    page = page,
                    sortBy = "vote_average.desc",
                    voteAverageGte = 7.0f,
                    voteCountLte = 500
                ).let { resp -> resp.results.map { it.toDomain() } to resp.total_pages }
                MovieCategory.FamilyNight -> api.discoverMovies(
                    page = page,
                    sortBy = "popularity.desc",
                    withGenres = "10751,16",
                    certificationCountry = java.util.Locale.getDefault().country,
                    certificationLte = "PG"
                ).let { resp -> resp.results.map { it.toDomain() } to resp.total_pages }
                MovieCategory.Thrillers -> api.discoverMovies(
                    page = page,
                    sortBy = "popularity.desc",
                    withGenres = "53",
                    voteAverageGte = 6.8f
                ).let { resp -> resp.results.map { it.toDomain() } to resp.total_pages }
                MovieCategory.RomComs -> api.discoverMovies(
                    page = page,
                    sortBy = "popularity.desc",
                    withGenres = "10749,35"
                ).let { resp -> resp.results.map { it.toDomain() } to resp.total_pages }
                MovieCategory.MindBendingSciFi -> api.discoverMovies(
                    page = page,
                    sortBy = "popularity.desc",
                    withGenres = "878",
                    withKeywords = "1589|4565"
                ).let { resp -> resp.results.map { it.toDomain() } to resp.total_pages }
                MovieCategory.TrueStories -> api.discoverMovies(
                    page = page,
                    sortBy = "popularity.desc",
                    withKeywords = "9672"
                ).let { resp -> resp.results.map { it.toDomain() } to resp.total_pages }
                MovieCategory.ShortAndSweet -> api.discoverMovies(
                    page = page,
                    sortBy = "popularity.desc",
                    withRuntimeLte = 100
                ).let { resp -> resp.results.map { it.toDomain() } to resp.total_pages }
                MovieCategory.EpicAdventures -> api.discoverMovies(
                    page = page,
                    sortBy = "popularity.desc",
                    withRuntimeGte = 150
                ).let { resp -> resp.results.map { it.toDomain() } to resp.total_pages }
                MovieCategory.CultClassics -> api.discoverMovies(
                    page = page,
                    sortBy = "popularity.desc",
                    primaryReleaseDateLte = "2005-12-31",
                    voteAverageGte = 7.0f,
                    voteCountGte = 500
                ).let { resp -> resp.results.map { it.toDomain() } to resp.total_pages }
                MovieCategory.NinetiesFavorites -> api.discoverMovies(
                    page = page,
                    sortBy = "popularity.desc",
                    primaryReleaseDateGte = "1990-01-01",
                    primaryReleaseDateLte = "1999-12-31"
                ).let { resp -> resp.results.map { it.toDomain() } to resp.total_pages }
                MovieCategory.TwoThousandsTimeCapsule -> api.discoverMovies(
                    page = page,
                    sortBy = "popularity.desc",
                    primaryReleaseDateGte = "2000-01-01",
                    primaryReleaseDateLte = "2009-12-31"
                ).let { resp -> resp.results.map { it.toDomain() } to resp.total_pages }
                MovieCategory.DocumentarySpotlight -> api.discoverMovies(
                    page = page,
                    sortBy = "popularity.desc",
                    withGenres = "99"
                ).let { resp -> resp.results.map { it.toDomain() } to resp.total_pages }
                MovieCategory.KoreanSpotlight -> api.discoverMovies(
                    page = page,
                    sortBy = "popularity.desc",
                    withOriginalLanguage = "ko",
                    voteCountGte = 300
                ).let { resp -> resp.results.map { it.toDomain() } to resp.total_pages }
                MovieCategory.JapaneseAnime -> api.discoverMovies(
                    page = page,
                    sortBy = "popularity.desc",
                    withGenres = "16",
                    withOriginalLanguage = "ja"
                ).let { resp -> resp.results.map { it.toDomain() } to resp.total_pages }
                MovieCategory.BollywoodPicks -> api.discoverMovies(
                    page = page,
                    sortBy = "popularity.desc",
                    withOriginalLanguage = "hi",
                    voteCountGte = 300
                ).let { resp -> resp.results.map { it.toDomain() } to resp.total_pages }
                MovieCategory.AvailableOnYourServices -> api.discoverMovies(
                    page = page,
                    sortBy = "popularity.desc",
                    withWatchProviders = null,
                    watchRegion = java.util.Locale.getDefault().country
                ).let { resp -> resp.results.map { it.toDomain() } to resp.total_pages }
                MovieCategory.TopRatedInYourCountry -> api.discoverMovies(
                    page = page,
                    sortBy = "vote_average.desc",
                    voteCountGte = 500,
                    region = java.util.Locale.getDefault().country
                ).let { resp -> resp.results.map { it.toDomain() } to resp.total_pages }
            }

			val annotatedMovies = fetchedMovies.map { movie ->
                val movieId = movie.id
                val watchState = when (movieId) {
                    in watchedIds -> WatchState.WATCHED
                    in willWatchIds -> WatchState.WILL_WATCH
                    in notInterestedIds -> WatchState.NOT_INTERESTED
                    in favouriteIds -> WatchState.FAVOURITE
                    else -> WatchState.NONE
                }
                movie.copy(watchState = watchState)
            }
            
			Timber.d("Loaded ${annotatedMovies.size} movies from API for ${category::class.simpleName} page $page")
            
            LoadResult.Page(
				data = annotatedMovies,
                prevKey = if (page == 1) null else page - 1,
				nextKey = if (annotatedMovies.isEmpty() || page >= totalPages) null else page + 1
            )
            
        } catch (e: Exception) {
            Timber.e(e, "Failed to load home page for category: ${category::class.simpleName}")
            LoadResult.Error(e)
        }
    }

    override fun getRefreshKey(state: PagingState<Int, Movie>): Int? {
        return state.anchorPosition?.let { anchorPosition ->
            val anchorPage = state.closestPageToPosition(anchorPosition)
            anchorPage?.prevKey?.plus(1) ?: anchorPage?.nextKey?.minus(1)
        }
    }
}