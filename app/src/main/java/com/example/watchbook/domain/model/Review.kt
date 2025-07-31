package com.example.watchbook.domain.model

import java.text.SimpleDateFormat
import java.util.*

data class Review(
    val id: String,
    val author: String,
    val authorDetails: AuthorDetails,
    val content: String,
    val createdAt: String,
    val updatedAt: String,
    val url: String
) {
    fun getFormattedDate(): String {
        return try {
            val inputFormat = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.getDefault())
            val outputFormat = SimpleDateFormat("MMM d, yyyy", Locale.getDefault())
            val date = inputFormat.parse(createdAt)
            outputFormat.format(date ?: Date())
        } catch (e: Exception) {
            createdAt
        }
    }
    
    fun getShortContent(maxLength: Int = 200): String {
        return if (content.length <= maxLength) {
            content
        } else {
            content.take(maxLength) + "..."
        }
    }
}

data class AuthorDetails(
    val name: String,
    val username: String,
    val avatarPath: String?, 
    val rating: Double?
) {
    fun getAvatarUrl(): String? {
        return avatarPath?.let { 
            if (it.startsWith("/https://")) {
                // Some avatars are external URLs
                it.substring(1)
            } else {
                "https://image.tmdb.org/t/p/w64_and_h64_face$it"
            }
        }
    }
    
    fun getDisplayName(): String {
        return name.takeIf { it.isNotBlank() } ?: username
    }
}