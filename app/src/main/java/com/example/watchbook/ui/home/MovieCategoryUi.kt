package com.example.watchbook.ui.home

import android.content.Context
import com.example.watchbook.R
import com.example.watchbook.domain.model.MovieCategory

object MovieCategoryUi {
    fun label(category: MovieCategory): String = when (category) {
        MovieCategory.Popular -> "Popular"
        MovieCategory.NowPlaying -> "Now Playing"
        MovieCategory.Upcoming -> "Upcoming"
        MovieCategory.TopRated -> "Top Rated"
        MovieCategory.ComingSoon -> "Coming Soon"
        MovieCategory.CriticallyAcclaimed -> "Critically Acclaimed"
        MovieCategory.HiddenGems -> "Hidden Gems"
        MovieCategory.FamilyNight -> "Family Night"
        MovieCategory.Thrillers -> "Thrillers"
        MovieCategory.RomComs -> "Rom‑Coms"
        MovieCategory.MindBendingSciFi -> "Mind‑Bending Sci‑Fi"
        MovieCategory.TrueStories -> "True Stories"
        MovieCategory.ShortAndSweet -> "Short & Sweet"
        MovieCategory.EpicAdventures -> "Epic Adventures"
        MovieCategory.CultClassics -> "Cult Classics"
        MovieCategory.NinetiesFavorites -> "90s Favorites"
        MovieCategory.TwoThousandsTimeCapsule -> "2000s Time Capsule"
        MovieCategory.DocumentarySpotlight -> "Documentary Spotlight"
        MovieCategory.KoreanSpotlight -> "Korean Spotlight"
        MovieCategory.JapaneseAnime -> "Japanese Anime"
        MovieCategory.BollywoodPicks -> "Bollywood Picks"
        MovieCategory.AvailableOnYourServices -> "Available on Your Services"
        MovieCategory.TopRatedInYourCountry -> "Top Rated in Your Country"
    }

    fun labelRes(category: MovieCategory): Int = when (category) {
        MovieCategory.Popular -> R.string.category_label_popular
        MovieCategory.NowPlaying -> R.string.category_label_now_playing
        MovieCategory.Upcoming -> R.string.category_label_upcoming
        MovieCategory.TopRated -> R.string.category_label_top_rated
        MovieCategory.ComingSoon -> R.string.category_label_coming_soon
        MovieCategory.CriticallyAcclaimed -> R.string.category_label_critically_acclaimed
        MovieCategory.HiddenGems -> R.string.category_label_hidden_gems
        MovieCategory.FamilyNight -> R.string.category_label_family_night
        MovieCategory.Thrillers -> R.string.category_label_thrillers
        MovieCategory.RomComs -> R.string.category_label_romcoms
        MovieCategory.MindBendingSciFi -> R.string.category_label_mind_bending_sci_fi
        MovieCategory.TrueStories -> R.string.category_label_true_stories
        MovieCategory.ShortAndSweet -> R.string.category_label_short_and_sweet
        MovieCategory.EpicAdventures -> R.string.category_label_epic_adventures
        MovieCategory.CultClassics -> R.string.category_label_cult_classics
        MovieCategory.NinetiesFavorites -> R.string.category_label_90s_favorites
        MovieCategory.TwoThousandsTimeCapsule -> R.string.category_label_2000s_time_capsule
        MovieCategory.DocumentarySpotlight -> R.string.category_label_documentary_spotlight
        MovieCategory.KoreanSpotlight -> R.string.category_label_korean_spotlight
        MovieCategory.JapaneseAnime -> R.string.category_label_japanese_anime
        MovieCategory.BollywoodPicks -> R.string.category_label_bollywood_picks
        MovieCategory.AvailableOnYourServices -> R.string.category_label_available_on_your_services
        MovieCategory.TopRatedInYourCountry -> R.string.category_label_top_rated_in_your_country
    }

    fun label(context: Context, category: MovieCategory): String = context.getString(labelRes(category))
}


