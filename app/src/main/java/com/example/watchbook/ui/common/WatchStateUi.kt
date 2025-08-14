package com.example.watchbook.ui.common

import android.content.Context
import com.example.watchbook.domain.model.WatchState

object WatchStateUi {
    fun label(@Suppress("UNUSED_PARAMETER") context: Context, state: WatchState): String = when (state) {
        WatchState.FAVOURITE -> "Favourite"
        WatchState.WATCHED -> "Watched"
        WatchState.WILL_WATCH -> "Will Watch"
        WatchState.NOT_INTERESTED -> "Not Interested"
        WatchState.NONE -> "Not Marked"
    }
}


