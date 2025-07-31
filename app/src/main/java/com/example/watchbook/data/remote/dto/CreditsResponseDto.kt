package com.example.watchbook.data.remote.dto

import com.google.gson.annotations.SerializedName

data class CreditsResponseDto(
    val id: Int,
    val cast: List<CastDto>,
    val crew: List<CrewDto>
)

data class CastDto(
    val id: Int,
    val name: String,
    val character: String,
    @SerializedName("credit_id") val creditId: String,
    val order: Int,
    @SerializedName("profile_path") val profilePath: String?,
    val adult: Boolean,
    val gender: Int?,
    @SerializedName("known_for_department") val knownForDepartment: String,
    @SerializedName("original_name") val originalName: String,
    val popularity: Double
)

data class CrewDto(
    val id: Int,
    val name: String,
    val job: String,
    val department: String,
    @SerializedName("credit_id") val creditId: String,
    @SerializedName("profile_path") val profilePath: String?,
    val adult: Boolean,
    val gender: Int?,
    @SerializedName("known_for_department") val knownForDepartment: String,
    @SerializedName("original_name") val originalName: String,
    val popularity: Double
)