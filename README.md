# WatchBook

*A movie & TV tracking app that feels like stamp‑collecting.*

<p align="center">
<!-- Replace these with your own images -->
<img src="docs/hero.png" alt="WatchBook hero" width="800"/>
</p>

## Highlights

- **Track with stamps**: mark titles as **Watched**, **Will Watch**, **Favourite**, **Not Interested** — rendered as overlay stamps on posters.
- **Powerful discovery**: search and filter via TMDB (title, year, genre, sort by popularity/rating, etc.).
- **Fast lists**: infinite scrolling with Paging 3; quick **grid ⇄ list** toggle.
- **Solid offline UX**: Room cache + remote‑mediator keeps lists usable with poor connectivity.
- **Clean architecture**: Kotlin **MVVM** with **Hilt** DI, repository pattern, and a thin UI layer.
- **Polished UI**: poster‑first layout, accessible colors, and lightweight vector/PNG stamp assets.

> **Disclaimer**: This product uses the **TMDB API** but is not endorsed or certified by TMDB. Please follow their terms and attribution rules.

---

## Tech Stack

- **Language:** Kotlin (Coroutines + Flow)
- **Architecture:** MVVM, Repository pattern
- **DI:** Hilt
- **Persistence:** Room
- **Paging:** Paging 3 (with RemoteMediator)
- **Networking:** Retrofit + OkHttp (JSON via Moshi/Gson)
- **UI:** RecyclerView + ViewBinding (Compose migration friendly)
- **Other:** Coil/Glide for images, Timber for logging (optional)

> If your project differs, tweak the bullets above to match the actual libs in `build.gradle`.

---

## Project Structure (example)

```
com.ahmetzor.watchbook
├─ data
│  ├─ local/           # Room entities, DAO
│  ├─ remote/          # TMDB service, DTOs, interceptors
│  ├─ repo/            # Repositories (combine local + remote)
│  └─ paging/          # PagingSource / RemoteMediator
├─ domain              # Models, use-cases (if used)
├─ ui
│  ├─ home/            # Lists, grid/list toggle
│  ├─ details/         # Title details, cast, similar
│  ├─ search/          # Search + filters
│  └─ widgets/         # Common views, adapters, decorations
├─ di/                 # Hilt modules
├─ util/               # Mappers, ext functions, result wrappers
└─ assets/
   └─ stamps/          # PNG/SVG overlays (Watched, Favourite, ...)
```

> Package names are illustrative. Adjust to your actual namespaces (e.g., `com.yourname.watchbook`).

---

## Getting Started

### 1) Prerequisites
- **Android Studio** (Ladybug+ recommended)
- **JDK 17** (matching your Gradle toolchain)
- A **TMDB API key**: https://www.themoviedb.org/settings/api

### 2) Configure your TMDB key
Add the key to `local.properties` (not committed):
```
TMDB_API_KEY=YOUR_KEY_HERE
```

Expose it to the app in your `app/build.gradle`:
```gradle
android {
  defaultConfig {
    // ...
    buildConfigField("String", "TMDB_API_KEY", "\"${TMDB_API_KEY}\"")
  }
}
```

Then read it in code:
```kotlin
val apiKey = BuildConfig.TMDB_API_KEY
```

### 3) Run
- Open the project in **Android Studio**.
- Sync Gradle, select a device, and **Run ▶**.

---

## Stamps System

- Stamp assets live under `app/src/main/res/drawable*` (or `/assets/stamps`).
- Example set (tweak names/colors to your actual assets):
  - `stamp_watched.png`
  - `stamp_will_watch.png`
  - `stamp_favourite.png`
  - `stamp_not_interested.png`
- Overlays are applied in adapters (poster item decoration) with alpha & blend to stay readable on all posters.
- To add a new stamp: add the asset → register in the enum/sealed class → update adapter binding.

---

## Key Flows

**Search & Discover**
- Query TMDB endpoints (search + discover).
- Cache results (Room) so back/forward navigation is instant.
- Present paged lists with `PagingDataAdapter`.

**Details**
- Fetch full title details + credits + similar.
- Allow stamp toggling from details & list items.

**Offline**
- Read‑through cache; write network → DB → UI.
- RemoteMediator keeps DB and network in sync; UI only observes DB.

---

## Scripts & Useful Commands

```bash
# Lint & format (if using ktlint/spotless)
./gradlew ktlintCheck
./gradlew spotlessApply

# Unit tests
./gradlew test

# Instrumentation tests
./gradlew connectedAndroidTest
```

---

## Screenshots

Add your images to `docs/` and reference them here:

| Home (Grid) | Home (List) | Details | Search |
| --- | --- | --- | --- |
| ![Grid](docs/screen_home_grid.png) | ![List](docs/screen_home_list.png) | ![Details](docs/screen_details.png) | ![Search](docs/screen_search.png) |

---

## Roadmap

- [ ] Smart collections (watchlists, custom lists)
- [ ] Compose UI migration (incremental)
- [ ] More filters (language, runtime, providers)
- [ ] Ratings & notes per title
- [ ] In‑app backup/restore
- [ ] Unit/UI tests coverage expansion

---

## Contributing

1. Fork the repo & create a feature branch.
2. Commit with clear messages.
3. Open a PR describing **what** and **why**.
4. Please avoid committing API keys or large media files; use **Git LFS** for big assets if needed.

---

## License

This project is licensed under the **MIT License** — see [`LICENSE`](LICENSE) for details.

---

## Acknowledgments

- **TMDB** (The Movie Database) for data & images.
- Libraries by the Android/Kotlin community ♥
