package com.example.watchbook.domain.model

/**
 * Domain-layer watch state for a movie. Kept in domain to avoid UI/data coupling.
 */
enum class WatchState {
    WATCHED,
    WILL_WATCH,
    NOT_INTERESTED,
    FAVOURITE,
    NONE
}



