package com.example.watchbook.data.remote.dto

import com.google.gson.annotations.SerializedName

data class VideosResponseDto(
    val id: Int,
    val results: List<VideoDto>
)

data class VideoDto(
    val id: String,
    @SerializedName("iso_639_1") val iso639_1: String,
    @SerializedName("iso_3166_1") val iso3166_1: String,
    val key: String,
    val name: String,
    val site: String,
    val size: Int,
    val type: String,
    val official: Boolean,
    @SerializedName("published_at") val publishedAt: String
)