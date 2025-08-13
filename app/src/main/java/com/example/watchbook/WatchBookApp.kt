package com.example.watchbook      // ← keep exactly this line

import android.app.Application
import com.example.watchbook.ui.settings.ThemeManager
import dagger.hilt.android.HiltAndroidApp

@HiltAndroidApp
class WatchBookApp : Application() {
    override fun onCreate() {
        super.onCreate()
        // Apply saved theme preference early (defaults to system)
        ThemeManager.applySavedTheme(this)
    }
}
