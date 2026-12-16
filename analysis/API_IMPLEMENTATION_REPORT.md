# Delfan Android TV — API Implementation Report (Phase 3)

Branch: `tv-api-integration` (based on `tv-rebuild`).
Original APK: `original-apk/Delfan.apk` was only read/decompiled; it was not modified or deleted.

## What Was Implemented

### Network layer (`app/src/main/java/com/delfan/tv/data/remote/`)

- `DelfanProtocol.kt` — bootstrap endpoint, fallback URL, app constants, base-URL construction, `an` challenge hash, signed `body` generator, fallback URL parser, API URL builder. The app key is embedded in fragments and is never logged or written to docs.
- `BootstrapConfigProvider.kt` — POSTs the documented bootstrap form, supports a configurable bootstrap URL (`delfanBootstrapUrl` Gradle property, `BuildConfig.DELFAN_BOOTSTRAP_URL`, or `bootstrap_url_override` preference), retries through the plain-text fallback list if the primary fails, and parses tolerant error types.
- `DelfanApiClient.kt` — serialized (Mutex) HTTP client. It signs requests, rotates `q1`/`q2` after every response, performs the required priming `vitrin` call after bootstrap, retries once after re-bootstrap on communication-challenge errors, persists UTF-8 correctly, and never logs secrets. Account/device form fields match the APK.
- `JsonSupport.kt` / `ApiDtos.kt` — tolerant DTO parsing for bootstrap, login/account info, home, media lists, genre/country, collections, cast, news, movie detail, series sessions, stream links, comments, and server errors. Handles both JSON arrays and JSON-encoded strings, null/missing fields, Persian UTF-8, and HTML `<br>` in descriptions.
- `SecureSessionStore.kt` — stores username, token, display name, and subscription labels in `EncryptedSharedPreferences` (AES-256). Passwords are never stored. If encrypted storage cannot open, the session stays in memory only; no plaintext fallback is used.
- `RemoteAuthRepository.kt` — login, registration, session restore, account refresh, logout. It never reports a fake success and blocks password/token transmission over plain HTTP unless the user enables the explicit insecure-login acknowledgement.
- `DelfanRemoteRepository.kt` — implements the catalogue interface with `vp1.php` / `favs.php`: home, movies, series, genres, collections, collection items, detail, related, search, genre filter, cast list, news, remote favorites add/delete/list.
- `DelfanRemoteStreamResolver.kt` — re-resolves `detials` at playback time, enforces server `StatePlay`, selects an allowed online stream, forwards the intermediate play-link URL to Media3 (which follows the server redirect), and forwards the returned SubRip subtitle URL when present. It refuses TFT/TTT modes because the original `g.u` transform is unknown.

### Authentication and settings

- `LocalSettingsRepository.kt` — adds persisted data mode (`REMOTE` default / `SAMPLE`) and explicit `insecureLoginAllowed` flag (default `false`).
- `RemoteAuthRepository` login/register fields match extracted `users.php` flows; registration validates the 11-digit mobile username. `refresh_acc` updates subscription status and clears expired sessions.
- `SettingsScreen.kt` — data mode switch, server endpoint display, HTTP security warning and explicit opt-in toggle.
- `LoginScreen.kt` — real login/register calls in remote mode, async busy state, clear error/credential messages, and an explicit HTTP-risk acknowledgement button. No passwords are shown or logged.
- `AccountScreen.kt` — dynamic account/subscription state, login/register entry, account refresh, logout, remote vs local favorites, local watch history.

### Catalogue, playback and offline fallback UI

- All existing screens were preserved visually and converted from synchronous sample calls to async loading with clear loading/error states and retry. A remote error offers a switch to sample mode.
- `HomeScreen`, `CatalogScreen`, `GenresScreen`, `CollectionsScreen`, `CollectionDetailScreen`, `SearchScreen` (debounced), `DetailsScreen`, `SupportScreen`, `PlayerScreen` use the active repository/resolver for the selected mode.
- `PosterArt` now loads real poster/thumbnail URLs through Coil, with the previous generated gradient as fallback.
- UI labels show `سرور دلفان` for remote data and `داده نمونه` for sample data. The side rail shows the active mode.
- Player still uses the existing Media3/ExoPlayer UI; it now loads async, shows remote vs demo badge, attaches SubRip subtitle configurations, follows server redirects, and displays server/network restriction messages.
- `SampleDelfanRepository`, `SampleData`, `DemoStreamResolver`, and `UnavailableAuthRepository` remain as the offline fallback. They are used only in sample mode and never presented as server content.
- `AndroidManifest.xml` now permits cleartext (needed for the original HTTP backend/CDNs), with a system-trust-only network security config. TLS validation is not disabled or weakened.

### Tests

Added JVM unit tests under `app/src/test/java/com/delfan/tv/`:

- `data/remote/DelfanProtocolTest.kt` — base-URL derivation, API URL construction/paging, MD5 `an` vectors, signed `body` vector, fallback URL parsing.
- `data/remote/DtoParsingTest.kt` — bootstrap JSON/string `infos`, Persian messages/names, login info, error JSON, movie/series detail, stream links + `StatePlay`, subtitle URL, home arrays, malformed/missing JSON.
- `data/OfflineFallbackTest.kt` — sample catalogue/search/collection/genre fallback and unavailable-auth non-fabrication.

Command run:

```
JAVA_HOME=/tmp/tools/jdk17 ANDROID_HOME=/tmp/tools/android-sdk ANDROID_SDK_ROOT=/tmp/tools/android-sdk GRADLE_USER_HOME=/tmp/gradle-home ./gradlew --no-daemon testDebugUnitTest assembleDebug
```

Result: **BUILD SUCCESSFUL** (unit tests passed; `app/build/outputs/apk/debug/app-debug.apk` produced). CI workflow was updated to run on `tv-api-integration` and to run `testDebugUnitTest assembleDebug`.

## Verification Status (separate from build success)

| Item | Status | Evidence / limits |
|---|---|---|
| Static reverse engineering | **Completed** | JADX inspection of splash, main, login, signup, detail, show_links, player, fragments, filters, casts, collections, favorites, tickets, comments, and utility classes. Details in `analysis/EXTRACTED_API_SPEC.md`. |
| Bootstrap request | **Verified live** | Guest POST returned HTTP 200 JSON with `allow=T`, `auth`, `q1/q2`, `protocol/dtile/sim/chart` → `http://tahlilgaraan.ir`. Fallback URL returned an empty body. |
| Catalogue API | **Verified live (listed actions)** | Live guest checks succeeded for `vitrin`, `movie_list` (movie and serie), `detials` (movie 36970 and series 36670), `last_sekons`, `collection_list`, `list_genre_country`, `Filter_Option`, `mazamin`, `filter_search` (search text and genre), `cast_list` with `cast_type=cast`, and `favs.php?action=show` (array response). `collection_show` and several secondary actions remain static-only. |
| Challenge priming rule | **Verified live** | Fresh bootstrap → direct `movie_list`/`filter_search`/`cast_list` returned `2 - خطا در شناسایی ارتباط!`; after one `vitrin` call the same actions returned `state_all=T`. The client now primes with `vitrin` after every bootstrap. |
| Authentication | **Not verified with a real account** | Login/register/refresh flows extracted and implemented, but no user credentials were requested or used. HTTP credential transmission is blocked by default until explicit user acknowledgement. Invalid-credential UI path was not exercised against the live server. |
| Real stream playback | **Not verified end-to-end in-app** | Earlier URL-level check followed `download_link[0].link` through a 302 chain to an MKV with `Accept-Ranges: bytes`. The live guest detail returned `StatePlay=F`, so the app correctly refuses playback for that account state. Playback with an authorized account, in-app media decode, and subtitle rendering were not tested. |
| Debug APK | **Built locally** | `app/build/outputs/apk/debug/app-debug.apk`. GitHub Actions artifact pending push run. |

## Remaining Unknowns / Blockers

1. **No real account test:** authenticated catalogue, favorites, `StatePlay=T` playback, subscription status refresh, registration/SMS activation, and password reset were not exercised. Credentials must be entered by the user inside the app only.
2. **HTTP-only backend:** passwords and tokens cannot be sent confidentially. The app blocks them by default and requires an explicit settings/login acknowledgement. An HTTPS endpoint or secure proxy would remove this risk.
3. **Playback restrictions:** guest detail responses show `StatePlay=F`. The resolver enforces this and does not bypass it. Some items may be free; that was not confirmed.
4. **`UseTrmPlay` modes (`TFT`/`TTT`):** the `g.u(url + end + "&s=mpp")` transform could not be reconstructed, so those streams are refused instead of guessed. Live `BtnPlayOnline` was `TFF`.
5. **Static-only endpoints/UI:** `collection_show`, cast search/detail screens, `last_sekons`, comments posting, tickets, votes, `set_filter_show_gc`, `last_view_movie`, account purchase/price UI, trailer playback, and password reset are extracted/documented but not wired into UI, and some remain unverified live.
6. **Pagination:** catalogue screens currently load page 1. The API supports `pageno`; infinite scroll/load-more is not implemented.
7. **Favorites list quirk:** `favs.php?action=show` returned a top-level array without `q1`/`q2` in a guest check; whether the server rotates the challenge on that action is unconfirmed.
8. **Parameters with incomplete value domains:** `movie_list` `c` values beyond `2`, `filter_search` filter value sets, `cast_type` values beyond `cast`, and `accountprice` `user_id` semantics.
9. **Multi-session:** series sessions are mapped to one season of episodes for the existing UI. Multi-season separation and `IsMultiSession` behavior are not modeled.
10. **`langueg` parameter:** the implementation sends `fa`; the original uses the account's `langueg_title_movies` value after login and empty for guest. The server accepted `fa` in live checks, but exact semantics are unconfirmed.

## Important Notes

- Build success alone is not proof of connectivity; the table above lists what was actually checked live.
- No app key, account password, token, or request signature is written to logs or committed in documentation. The key exists only in protocol code, as in the original APK.
- The push and GitHub Actions run are performed after this report is committed; check the workflow run for the final debug APK artifact.
