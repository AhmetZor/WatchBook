package com.example.watchbook.data.remote.dto

data class PagedResponseDto<T>(
    val page: Int,
    val results: List<T>,
    val total_pages: Int
)
