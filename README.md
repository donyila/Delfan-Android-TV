# Delfan — Native Android TV Reconstruction

A new, native Android TV application for **Delfan (دلفان)**, rebuilt from the original APK's visual identity and discoverable screen structure. Built with Kotlin and Jetpack Compose, designed for a remote control and a 10-foot viewing distance, with Persian RTL typography.

- New package: `com.delfan.tv`
- Original APK (reference only, untouched): `original-apk/Delfan.apk` (`com.delfan.madp`)
- Analysis: [`analysis/APK_ANALYSIS.md`](analysis/APK_ANALYSIS.md), [`analysis/SCREEN_INVENTORY.md`](analysis/SCREEN_INVENTORY.md), [`analysis/TECHNICAL_LIMITATIONS.md`](analysis/TECHNICAL_LIMITATIONS.md)

## What is reconstructed

| Area | Status |
|---|---|
| Delfan branding (logo, launcher icon, TV banner, blue palette, Vazir font) | From original APK assets |
| Home (featured hero, Continue Watching, latest/popular movies, updated/popular series, nostalgia, collections) | Complete |
| Side navigation menu (9 sections, D-pad focus) | Complete |
| Movies and series catalogues with genre filter chips | Complete |
| Genres, Collections, Collection detail | Complete |
| Search with Persian on-screen keyboard, live results, history | Complete |
| Movie/series details, seasons, episodes, cast, related | Complete |
| Video player (Media3/ExoPlayer, ±10s, play/pause, subtitles/audio track picker, progress) | Complete UI; plays bundled demo clip only |
| Login / registration UI | UI complete; no backend, clear "server unavailable" state |
| Account (guest state, local favorites, local watch history) | Complete for local features |
| Settings (subtitle size, autoplay flag, clear local data, language, about) | Complete |
| Support & news screen | Static info and sample notices only |

**Sample data:** all titles, descriptions, cast, seasons and episodes are demonstration data (`isSample = true`) and are labelled «داده نمونه» in the UI. Artwork is generated locally so the app looks complete offline.

**Playback:** no real stream URLs exist without the Delfan server, so every item plays a bundled, legally usable 5-second sample clip (`assets/demo/sample.mp4`, from samplelib.com) with a «پخش آزمایشی — ویدیوی نمونه» badge. Replace `DemoStreamResolver` with an API-backed `StreamResolver` to play real media.

**Auth, subscription, tickets, downloads, trailers:** require the unavailable Delfan server. The UI shows explicit unavailable states and never fakes success.

## Project structure

```
app/src/main/java/com/delfan/tv/
  MainActivity.kt            RTL host + Compose entry
  DelfanTvApplication.kt     Manual DI container (AppContainer)
  AppContainer.kt
  navigation/Routes.kt
  domain/model/Models.kt
  domain/repository/Repositories.kt
  data/SampleData.kt         Clearly marked sample catalogue
  data/SampleDelfanRepository.kt
  data/LocalSettingsRepository.kt
  data/UnavailableAuthRepository.kt
  player/DemoStreamResolver.kt
  common/Format.kt           Persian digits, durations
  ui/DelfanApp.kt            NavHost + TV side rail
  ui/theme/Theme.kt
  ui/components/             Focusable, buttons, posters, rows, keyboard
  ui/screens/                Home, Catalog, Genres, Collections, Search,
                             Details, Player, Login, Account, Settings, Support
app/src/main/res/            fonts, logo, banner, icons, theme
app/src/main/assets/demo/    sample.mp4 (demo playback)
analysis/                    APK analysis documents
.github/workflows/android-tv-build.yml
```

## Tech stack

- Kotlin 2.0.21, AGP 8.7.3, Gradle 8.11.1, JDK 17
- compileSdk 35, targetSdk 34, minSdk 23
- Jetpack Compose (BOM 2024.12.01), Material 3, Navigation Compose 2.8.5
- AndroidX Media3 ExoPlayer 1.5.1
- TV components (focus scaling, border, glow, D-pad navigation) are custom built on Compose so focus behavior and RTL are fully controlled. No WebView is used.

## Android TV configuration

- `LEANBACK_LAUNCHER` + `LAUNCHER` intent filters on `MainActivity`
- `android.software.leanback` and `android.hardware.touchscreen` declared with `required="false"`
- TV banner `res/drawable-nodpi/tv_banner.png` (320×180)
- `android:supportsRtl="true"`, UI forced to RTL in Compose
- Landscape activity, `singleTask`, handles configuration changes
- `INTERNET` / `ACCESS_NETWORK_STATE` permissions are declared for a future API, but the app runs fully offline

## Build locally

Requirements: JDK 17 and Android SDK with platform 35 and build-tools 35.0.0.

```bash
export JAVA_HOME=/path/to/jdk17
export ANDROID_HOME=/path/to/android-sdk
./gradlew assembleDebug
# APK: app/build/outputs/apk/debug/app-debug.apk
```

## Build with GitHub Actions (no Android Studio needed)

The workflow `.github/workflows/android-tv-build.yml` runs on pushes to `tv-rebuild`/`main`, pull requests, and manual dispatch:

1. Checkout
2. JDK 17 (Temurin)
3. Android SDK + licenses + platform 35 / build-tools 35.0.0
4. Gradle wrapper validation
5. `./gradlew assembleDebug`
6. `aapt2` check for package, label and leanback launcher
7. Upload `app-debug.apk` as artifact

How to download the APK:

1. Open the repository on GitHub → **Actions** → **Android TV Build** → latest run on `tv-rebuild`.
2. Under **Artifacts**, download **delfan-tv-debug-apk.zip**.
3. Unzip and install `app-debug.apk` on the Android TV device (e.g. with `adb install app-debug.apk` or a file manager).
4. Because the signing key differs from the original app, uninstall the original Delfan first if both use the same package name on your device (this app uses `com.delfan.tv`, so it installs alongside).

Release build: run the workflow manually (**Run workflow**) or push a tag. The release job produces `delfan-tv-release.apk`. Without signing secrets it is unsigned. To sign it, add these repository secrets (never commit keys): `DELFAN_KEYSTORE_BASE64` (base64 of the keystore), `DELFAN_KEYSTORE_PASSWORD`, `DELFAN_KEY_ALIAS`, `DELFAN_KEY_PASSWORD`.

## Manual checks on a TV device or emulator

The build was verified in this environment (`assembleDebug`, `aapt2` manifest check). Runtime behavior was not observed on a TV device or emulator here. Please check on a device:

- Launch from the Android TV home row (banner and app name «دلفان»).
- D-pad navigation: side rail ↔ home hero ↔ rows; focus is always visible (scale + border).
- Back: player controls → close track panel/hide controls → leave player; details → previous screen; top-level sections → Home.
- RTL text and Persian digits alignment on 720p, 1080p and 4K.
- Player: OK shows controls, Left/Right moves between buttons, ±10s seeks, play/pause button and remote Play/Pause keys work, subtitle/audio panel shows the "not available for demo clip" state, leaving the player stores "ادامه تماشا".
- Login shows the unavailable message instead of a fake login.

## v1.1 redesign (branch `pre-v1.1`)

- Cinematic dark Home with a left icon rail, full-bleed hero (TVDB logo/backdrop), red primary actions, and lazy horizontal poster rows.
- New Title Details screen for movies and series: backdrop/logo hero, metadata, local My List / Like / Dislike, direct trailer playback, season selector, and episode rows with TVDB stills, overviews, runtimes, and progress bars.
- Delfan detail descriptions are parsed into original title, genres, country, age rating, cast/director, and a clean story summary. The original title is used for safe TVDB matching (exact normalised title + compatible year + media type; ambiguous results are rejected).
- TVDB v4 enrichment is used only for artwork and supplementary metadata. Delfan stays the source of playback links, qualities, and account features.
- TVDB credentials are read from `TVDB_API_KEY` / `TVDB_PIN` environment variables or local Gradle properties (`tvdbApiKey` / `tvdbPin`). They are never committed. `Tvdb_api.txt` is ignored and must not be added to Git. A client-side key inside an APK can still be extracted; for a public production app use a small backend proxy that holds the TVDB key.
- Positive matches are cached for 7 days and negative results for 24 hours; Coil caches artwork in memory and on disk.
- CI publishes `release/Delfan-Android-TV-v1.1.apk` as the `delfan-tv-v1.1-apk` artifact. Configure repository secrets `TVDB_API_KEY` (and optional `TVDB_PIN`) to enable TVDB in CI builds.
