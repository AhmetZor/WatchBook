package com.example.watchbook.utils

sealed class Resource<out T> {
    object Loading : Resource<Nothing>()
    data class Success<T>(val data: T) : Resource<T>()
    data class Error(
        val throwable: Throwable,
        val message: String? = throwable.message
    ) : Resource<Nothing>()
}
