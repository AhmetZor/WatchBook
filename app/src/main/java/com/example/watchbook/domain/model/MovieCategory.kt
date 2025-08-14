package com.example.watchbook.domain.model

sealed class MovieCategory {
    object Popular     : MovieCategory()
    object NowPlaying  : MovieCategory()
    object Upcoming    : MovieCategory()
    object TopRated    : MovieCategory()
    // New discover-backed categories
    object ComingSoon : MovieCategory()
    object CriticallyAcclaimed : MovieCategory()
    object HiddenGems : MovieCategory()
    object FamilyNight : MovieCategory()
    object Thrillers : MovieCategory()
    object RomComs : MovieCategory()
    object MindBendingSciFi : MovieCategory()
    object TrueStories : MovieCategory()
    object ShortAndSweet : MovieCategory()
    object EpicAdventures : MovieCategory()
    object CultClassics : MovieCategory()
    object NinetiesFavorites : MovieCategory()
    object TwoThousandsTimeCapsule : MovieCategory()
    object DocumentarySpotlight : MovieCategory()
    object KoreanSpotlight : MovieCategory()
    object JapaneseAnime : MovieCategory()
    object BollywoodPicks : MovieCategory()
    object AvailableOnYourServices : MovieCategory()
    object TopRatedInYourCountry : MovieCategory()
    
    companion object {
        fun getAll() = listOf(
            Popular,
            NowPlaying,
            // From Coming Soon to the end (skip legacy Upcoming/TopRated in Home list)
            ComingSoon,
            CriticallyAcclaimed,
            HiddenGems,
            FamilyNight,
            Thrillers,
            RomComs,
            MindBendingSciFi,
            TrueStories,
            ShortAndSweet,
            EpicAdventures,
            CultClassics,
            NinetiesFavorites,
            TwoThousandsTimeCapsule,
            DocumentarySpotlight,
            KoreanSpotlight,
            JapaneseAnime,
            BollywoodPicks,
            AvailableOnYourServices,
            TopRatedInYourCountry
        )
    }
}
