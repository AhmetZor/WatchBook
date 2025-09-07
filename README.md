# WatchBook

*A movie & TV tracking app that feels like stamp-collecting.*

> **Start destination:** `homeFragment` · **Package:** `com.example.watchbook` · **minSdk 24 · targetSdk 36 · compileSdk 36`

This app uses the **TMDB API** but is not endorsed or certified by TMDB.

---

## Features

- 
**Stamp-based tracking** — mark titles as *Watched*, *Will Watch*, *Favourite*, *Not Interested* with poster overlays.- **Fast browsing** — smooth infinite scroll with **Paging 3**.- **Home & categories** — discover popular, top-rated, upcoming, etc.- **Search & filters** — query TMDB with year/genre and sort by popularity/rating.- **Details screen** — cast, images, reviews, similar titles.- **Stampbook** — a dedicated screen for your stamped movies.- **Provider deep links** — open installed streaming apps; fallback to web.- **Trailers** — in-app YouTube playback.- **Local persistence** — Room stores per-movie watch state.- **DI with Hilt** — modular Network/DB/Repository wiring.- **Optimized images** — Coil with TMDB size presets and placeholders.

---

## Tech Stack

- 
**Kotlin**, Coroutines, Flow- **AndroidX Navigation** (Safe Args) + Fragments- **Paging 3**- **Room** (+ Paging integration)- **Networking:** Retrofit, OkHttp (+ logging), Gson- **Images:** Coil- **UI:** ViewBinding, RecyclerView, Material Components- **DI:** Hilt (+ KSP)- **Logging:** Timber

---

## Project Structure (high-level)

```
app/src/main/java/com/example/watchbook/
├─ data/
│  ├─ local/         # Room DB, DAO, converters
│  ├─ remote/        # Retrofit service, DTOs, paging sources
│  ├─ mapper/        # DTO -> domain mappers
│  └─ repository/    # Repository implementations
├─ domain/           # Models + repository interfaces (if present)
├─ ui/
│  ├─ home/          # Home sections, adapters, viewmodel
│  ├─ search/        # Search screen, filters, adapters
│  ├─ detail/        # Details, cast/related/reviews, trailer dialog
│  ├─ stampbook/     # Your stamped movies
│  └─ components/    # Common widgets, decorators, LoadState adapters
├─ di/               # Hilt modules (Network, Database, Repository)
└─ utils/            # Image loader, helpers
```

Navigation graph: `app/src/main/res/navigation/nav_graph.xml` (start: `homeFragment`).

---

## Setup

### 1) TMDB API key
Add your API key to **`local.properties`** (not committed):
```properties
TMDB_API_KEY=YOUR_TMDB_KEY
```
Expose it in Gradle (already configured in the project if present), then read it as `BuildConfig.TMDB_API_KEY` in code.

### 2) Build & Run
- Open in **Android Studio** (latest stable).
- Sync Gradle and run on a device/emulator.

> Sdk config: **minSdk 24**, **targetSdk 36**, **compileSdk 36**.

---

## Stamps

Stamp overlays typically live in `app/src/main/res/drawable*` (or an `assets/stamps/` folder). Suggested names:

```
ic_stamp_watched.png
ic_stamp_willwatch.png
ic_stamp_favourite.png
ic_stamp_notinterested.png
```

---

## Useful Gradle/ADB

```bash
# Run unit tests
./gradlew test

# Install debug build
./gradlew :app:installDebug
adb shell am start -n com.example.watchbook/.MainActivity
```

---

## Notes

- **TMDB attribution**: follow TMDB terms & logo guidelines.
- **Local state**: Room stores stamp state per movie (no full offline catalog unless implemented).
- **Provider links**: navigator attempts installed streaming apps, then web fallback.

---

## Contributing

PRs welcome. Please avoid committing API keys or large binaries (use Git LFS if needed).

---

## License

Add a license of your choice (e.g., MIT, Apache-2.0) as `LICENSE` in the repo root.
