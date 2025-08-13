package com.example.watchbook.ui.detail

import android.content.Intent
import android.net.Uri
import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import timber.log.Timber

@Singleton
class ProviderNavigator @Inject constructor(
    @ApplicationContext private val appContext: Context
) {
    fun openProvider(provider: com.example.watchbook.domain.model.WatchProvider, fallbackUrl: String?) {
        val lower = provider.name.lowercase()
        val (packages, deepLinkUrl) = getProviderPackagesAndDeepLink(lower)

        // 1) Try App Links via https with setPackage
        if (deepLinkUrl != null) {
            for (pkg in packages) {
                try {
                    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(deepLinkUrl)).apply { setPackage(pkg) }
                    if (intent.resolveActivity(appContext.packageManager) != null) {
                        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        appContext.startActivity(intent)
                        return
                    }
                } catch (_: Exception) { }
            }
        }

        // 2) Try to launch the app normally
        for (pkg in packages) {
            try {
                val intent = appContext.packageManager.getLaunchIntentForPackage(pkg)
                if (intent != null) {
                    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    appContext.startActivity(intent)
                    return
                }
            } catch (_: Exception) { }
        }

        // 3) Play Store fallback
        val firstCandidate = packages.firstOrNull()
        if (firstCandidate != null) {
            try {
                appContext.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$firstCandidate")).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                })
                return
            } catch (_: Exception) {
                try {
                    appContext.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://play.google.com/store/apps/details?id=$firstCandidate")).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    })
                    return
                } catch (_: Exception) { }
            }
        }

        // 4) Web link fallback
        openProviderLink(fallbackUrl)
    }

    private fun openProviderLink(url: String?) {
        if (url.isNullOrBlank()) {
            Timber.w("No provider link available to open")
            return
        }
        try {
            appContext.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            })
        } catch (e: Exception) {
            Timber.e(e, "Failed to open provider link: $url")
        }
    }

    private fun getProviderPackagesAndDeepLink(providerNameLower: String): Pair<List<String>, String?> {
        return when {
            providerNameLower.contains("netflix") -> listOf("com.netflix.mediaclient") to "https://www.netflix.com/"
            providerNameLower.contains("prime") || providerNameLower.contains("amazon") -> listOf("com.amazon.avod.thirdpartyclient") to "https://www.primevideo.com/"
            providerNameLower.contains("disney") -> listOf("com.disney.disneyplus") to "https://www.disneyplus.com/"
            providerNameLower.contains("hulu") -> listOf("com.hulu.plus") to "https://www.hulu.com/"
            providerNameLower.contains("max") || providerNameLower.contains("hbo") -> listOf("com.wbd.stream", "com.hbo.hbomax") to "https://play.max.com/"
            providerNameLower.contains("youtube tv") -> listOf("com.google.android.apps.youtube.unplugged") to "https://tv.youtube.com/"
            providerNameLower.contains("youtube") -> listOf("com.google.android.youtube") to "https://www.youtube.com/"
            providerNameLower.contains("google play") || providerNameLower.contains("google tv") -> listOf("com.google.android.videos") to "https://play.google.com/store/movies"
            providerNameLower.contains("peacock") -> listOf("com.peacocktv.peacockandroid") to "https://www.peacocktv.com/"
            providerNameLower.contains("paramount") -> listOf("com.cbs.app", "com.cbs.ott", "com.cbs.ca") to "https://www.paramountplus.com/"
            providerNameLower.contains("tubi") -> listOf("com.tubitv") to "https://tubitv.com/"
            providerNameLower.contains("rakuten") -> listOf("com.rakuten.tv") to "https://rakuten.tv/"
            providerNameLower.contains("mubi") -> listOf("com.mubi") to "https://mubi.com/"
            providerNameLower.contains("crunchyroll") -> listOf("com.crunchyroll.crunchyroid") to "https://www.crunchyroll.com/"
            providerNameLower.contains("starz") -> listOf("com.starz.starzplay") to "https://www.starz.com/"
            providerNameLower.contains("apple tv") || providerNameLower.contains("itunes") -> emptyList<String>() to "https://tv.apple.com/"
            else -> emptyList<String>() to null
        }
    }
}



