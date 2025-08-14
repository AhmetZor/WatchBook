package com.example.watchbook.data.mapper

import com.example.watchbook.data.remote.dto.AuthorDetailsDto
import com.example.watchbook.data.remote.dto.CastDto
import com.example.watchbook.data.remote.dto.CreditsResponseDto
import com.example.watchbook.data.remote.dto.GenreDto
import com.example.watchbook.data.remote.dto.ImageDto
import com.example.watchbook.data.remote.dto.ImagesResponseDto
import com.example.watchbook.data.remote.dto.MovieDetailsDto
import com.example.watchbook.data.remote.dto.ReviewDto
import com.example.watchbook.data.remote.dto.ReviewsResponseDto
import com.example.watchbook.data.remote.dto.VideoDto
import com.example.watchbook.data.remote.dto.VideosResponseDto
import com.example.watchbook.data.remote.dto.ProductionCompanyDto
import com.example.watchbook.data.remote.dto.CountryProvidersDto
import com.example.watchbook.data.remote.dto.ProviderDto
import com.example.watchbook.domain.model.AuthorDetails
import com.example.watchbook.domain.model.Cast
import com.example.watchbook.domain.model.Crew
import com.example.watchbook.domain.model.Genre
import com.example.watchbook.domain.model.Image
import com.example.watchbook.domain.model.MovieCredits
import com.example.watchbook.domain.model.MovieDetails
import com.example.watchbook.domain.model.MovieImages
import com.example.watchbook.domain.model.ProductionCompany
import com.example.watchbook.domain.model.Review
import com.example.watchbook.domain.model.Video
import com.example.watchbook.domain.model.WatchState
import com.example.watchbook.domain.model.WatchProvider
import com.example.watchbook.domain.model.WatchProviders
import com.example.watchbook.data.remote.dto.CrewDto

// MovieDetails Mapping
fun MovieDetailsDto.toDomain(isWatched: Boolean = false, watchState: WatchState = WatchState.NONE): MovieDetails {
    return MovieDetails(
        id = id,
        title = title,
        posterPath = posterPath,
        backdropPath = backdropPath,
        overview = overview,
        releaseDate = releaseDate,
        runtime = runtime,
        genres = genres.map { it.toGenreDomain() },
        voteAverage = voteAverage,
        voteCount = voteCount,
        tagline = tagline,
        budget = budget,
        revenue = revenue,
        status = status,
        originalLanguage = originalLanguage,
        originalTitle = originalTitle,
        adult = adult,
        video = video,
        homepage = homepage,
        imdbId = imdbId,
        productionCompanies = productionCompanies.map { it.toProductionCompanyDomain() },
        isWatched = isWatched,
        watchState = watchState
    )
}

fun GenreDto.toGenreDomain(): Genre {
    return Genre(
        id = id,
        name = name
    )
}

fun ProductionCompanyDto.toProductionCompanyDomain(): ProductionCompany {
    return ProductionCompany(
        id = id,
        name = name,
        logoPath = logoPath,
        originCountry = originCountry
    )
}

// Watch Providers Mapping (detail screen specific)
fun ProviderDto.toWatchProvider(): WatchProvider {
    return WatchProvider(
        id = providerId,
        name = providerName,
        logoPath = logoPath,
        displayPriority = displayPriority
    )
}

fun CountryProvidersDto.toWatchProviders(): WatchProviders {
    return WatchProviders(
        link = link,
        flatrate = (flatrate ?: emptyList()).map { it.toWatchProvider() }.sortedBy { it.displayPriority },
        rent = (rent ?: emptyList()).map { it.toWatchProvider() }.sortedBy { it.displayPriority },
        buy = (buy ?: emptyList()).map { it.toWatchProvider() }.sortedBy { it.displayPriority }
    )
}

// Video Mapping
fun VideosResponseDto.toDomain(): List<Video> {
    return results.map { it.toVideoDomain() }
}

fun VideoDto.toVideoDomain(): Video {
    return Video(
        id = id,
        key = key,
        name = name,
        site = site,
        size = size,
        type = type,
        official = official,
        publishedAt = publishedAt
    )
}

// Images Mapping
fun ImagesResponseDto.toDomain(): MovieImages {
    return MovieImages(
        backdrops = backdrops.map { it.toImageDomain() },
        logos = logos.map { it.toImageDomain() },
        posters = posters.map { it.toImageDomain() }
    )
}

fun ImageDto.toImageDomain(): Image {
    return Image(
        filePath = filePath,
        aspectRatio = aspectRatio,
        height = height,
        width = width,
        language = iso639_1,
        voteAverage = voteAverage,
        voteCount = voteCount
    )
}

// Credits Mapping
fun CreditsResponseDto.toDomain(): MovieCredits {
    return MovieCredits(
        cast = cast.map { it.toCastDomain() },
        crew = crew.map { it.toCrewDomain() }
    )
}

fun CastDto.toCastDomain(): Cast {
    return Cast(
        id = id,
        name = name,
        character = character,
        creditId = creditId,
        order = order,
        profilePath = profilePath,
        adult = adult,
        gender = gender,
        knownForDepartment = knownForDepartment,
        originalName = originalName,
        popularity = popularity
    )
}

fun CrewDto.toCrewDomain(): Crew {
    return Crew(
        id = id,
        name = name,
        job = job,
        department = department,
        creditId = creditId,
        profilePath = profilePath,
        adult = adult,
        gender = gender,
        knownForDepartment = knownForDepartment,
        originalName = originalName,
        popularity = popularity
    )
}

// Reviews Mapping
fun ReviewsResponseDto.toDomain(): List<Review> {
    return results.map { it.toReviewDomain() }
}

fun ReviewDto.toReviewDomain(): Review {
    return Review(
        id = id,
        author = author,
        authorDetails = authorDetails.toDomain(),
        content = content,
        createdAt = createdAt,
        updatedAt = updatedAt,
        url = url
    )
}

fun AuthorDetailsDto.toDomain(): AuthorDetails {
    return AuthorDetails(
        name = name,
        username = username,
        avatarPath = avatarPath,
        rating = rating
    )
}