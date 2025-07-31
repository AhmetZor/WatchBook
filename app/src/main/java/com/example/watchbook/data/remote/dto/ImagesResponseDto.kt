package com.example.watchbook.data.remote.dto

import com.google.gson.annotations.SerializedName

data class ImagesResponseDto(
    val id: Int,
    val backdrops: List<ImageDto>,
    val logos: List<ImageDto>,
    val posters: List<ImageDto>
)

data class ImageDto(
    @SerializedName("aspect_ratio") val aspectRatio: Double,
    @SerializedName("file_path") val filePath: String,
    val height: Int,
    val width: Int,
    @SerializedName("iso_639_1") val iso639_1: String?,
    @SerializedName("vote_average") val voteAverage: Double,
    @SerializedName("vote_count") val voteCount: Int
)