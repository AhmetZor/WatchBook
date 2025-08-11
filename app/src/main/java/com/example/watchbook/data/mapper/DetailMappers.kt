package com.example.watchbook.data.mapper

import com.example.watchbook.data.remote.dto.*
import com.example.watchbook.domain.model.*
import com.example.watchbook.data.local.entity.WatchState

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
        genres = genres.map { it.toDomain() },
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
        productionCompanies = productionCompanies.map { it.toDomain() },
        isWatched = isWatched,
        watchState = watchState
    )
}

fun GenreDto.toDomain(): Genre {
    return Genre(
        id = id,
        name = name
    )
}

fun ProductionCompanyDto.toDomain(): ProductionCompany {
    return ProductionCompany(
        id = id,
        name = name,
        logoPath = logoPath,
        originCountry = originCountry
    )
}

// Video Mapping
fun VideosResponseDto.toDomain(): List<Video> {
    return results.map { it.toDomain() }
}

fun VideoDto.toDomain(): Video {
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
        backdrops = backdrops.map { it.toDomain() },
        logos = logos.map { it.toDomain() },
        posters = posters.map { it.toDomain() }
    )
}

fun ImageDto.toDomain(): Image {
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
        cast = cast.map { it.toDomain() },
        crew = crew.map { it.toDomain() }
    )
}

fun CastDto.toDomain(): Cast {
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

fun CrewDto.toDomain(): Crew {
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
    return results.map { it.toDomain() }
}

fun ReviewDto.toDomain(): Review {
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