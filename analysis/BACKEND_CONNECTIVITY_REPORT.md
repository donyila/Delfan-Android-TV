# Delfan Backend Connectivity Report

**Date:** 2026-12-16  
**Scope:** Static analysis of `original-apk/Delfan.apk` and review of the reconstructed Android TV project on branch `tv-rebuild`.  
**Method:** JADX 1.5.1 decompilation, APK/asset inspection, DEX and resource string analysis, and public web searches.  
**Live requests:** No HTTP request was sent to the Delfan bootstrap host, the GitHub configuration URL, or any Delfan API endpoint. All statements about server behavior are marked as **verified from APK** or **unverified/hypothesis**.

## 1. Executive summary

The APK contains more startup information than the first analysis recorded. It contains:

1. A hardcoded bootstrap host assembled from string fragments: `http://googfilmazappfordownfilmmedis.xyz`.
2. A first startup request to `/app-plus/users.php?key=<redacted>&action=login` on that host.
3. A fallback configuration URL embedded as fragments: `https://raw.githubusercontent.com/fj2016/delfa/main/list`.
4. Code that reads `protocol`, `dtile`, `sim`, and `chart` from the JSON response received by the login request and concatenates them to form the final API base URL.

This is enough to identify the **candidate bootstrap entry points and the API route structure**. It is not enough to prove that any endpoint is live, authorized, or usable. The final API base URL and the content data still exist only on the server side.

**Verdict:** No. The existing Android TV app cannot retrieve real Delfan movies and series using only the original APK, without source code, API documentation, credentials, or server access. Additional authorization and server-side information are required. Details are in [Section 10](#10-final-verdict).

## 2. Initial bootstrap request findings

### 2.1 Startup path (verified from APK)

`activity_splash` is exported with `MAIN`, `LAUNCHER`, and `LEANBACK_LAUNCHER` intent filters, so it runs at startup. Its `onCreate` method performs network work before opening the main screen.

The sequence is:

1. **Choose a bootstrap base URL.**
   - If `MyPrefers` contains a non-empty value under the key `"TextSize"` with length greater than 10, the app uses that value as the base URL.
   - Otherwise it builds the default base URL from split strings and the resource string `Txt804`.

2. **Build the default URL.**

   The fragments join in this order:

   ```text
   ht + tp + :// + googf + ilmazapp + Txt804("for") + downfilm + medis. + x + yz
   = http://googfilmazappfordownfilmmedis.xyz
   ```

   The default URL uses cleartext HTTP. The APK allows cleartext traffic in both the manifest and `res/xml/network_security_config.xml`.

3. **Send the first request.**
   - The endpoint builder adds `/app-plus/users.php?key=<static-app-key>&action=`.
   - `CheckUser` appends `login`.
   - Resulting request (static key redacted):

     ```text
     POST http://googfilmazappfordownfilmmedis.xyz/app-plus/users.php?key=<redacted>&action=login
     Content-Type: application/x-www-form-urlencoded; charset=UTF-8
     ```

   - The request is sent with HTTP method `1` (POST), caching disabled, and a 50-second timeout.
   - Form fields on a fresh install:

     | Field | Value source | Fresh-install value |
     |---|---|---|
     | `user_name` | `MyPrefers` username | empty |
     | `token` | `MyPrefers` token | empty |
     | `android_id` | Android `Settings.Secure.ANDROID_ID` | device value |
     | `app_verion` | Resource string | app version |
     | `version_sp` | Resource string | version value |
     | `is_tv` | TV-mode check | `"Yes"` or `"No"` |
     | `apname` | Constant `Other.b.X` | `"Delfan"` |

4. **Retry on failure.**
   - On the first failure, the app waits about 1.5 seconds and sends `CheckUser` again to the same base URL.
   - On the second failure, it calls `GtCheckAcc`.

5. **Fallback configuration request.**

   `GtCheckAcc` builds this URL from split literals:

   ```text
   https://raw.githubusercontent.com/fj2016/delfa/main/list
   ```

   It sends a **GET** request with an empty parameter map and no custom headers or user token.

6. **Process the fallback response.**
   - The response body is whitespace-trimmed.
   - `URLUtil.isValidUrl` validates the result.
   - The body is assigned as the base URL, saved to `MyPrefers` under `"TextSize"`, and used to build the users endpoint again.
   - The app then calls `CheckUser` against the new base URL.

7. **Process the login/config response.**
   - The response body is interpreted as JSON after `ISO-8859-1` to `UTF-8` conversion.
   - Expected keys are: `tapcell_enable_video`, `tapcell_main_key`, `tapcell_video_key`, `tapcell_any_banner_key`, `tapcell_count_show_video`, `tapcell_enable_any_banner`, `infos`, `ch_vp`, `q1`, `iirn`, `forse`, `protocol`, `dtile`, `sim`, `chart`, `allow`, `q2`, `night_mode`, and `tx_size`.
   - If `forse` is `"TT"` or `"TF"`, the final base URL is built as described in Section 4.
   - If `allow` is `"T"`, the app parses `infos[0]`, waits about 2.5 seconds, then opens `activity_main`.
   - Otherwise it opens `activity_off_filtershekan`.

### 2.2 Does the initial configuration require authentication?

**Verified from APK:**

- On a fresh install, the first request sends **no user account password or bearer token**. `user_name` and `token` are empty.
- The primary request does include a **static application key** in the URL query string. That key is derived from constants and resources in the APK and is redacted in this report.
- The fallback request to GitHub has **no parameters, headers, or credentials**.
- The primary request is actually the `login` action. The server can treat it as both a configuration request and a session check.
- The response supplies an `auth` value that later API requests send as the `body` form field.

**Not verified:** Whether the server accepts the embedded app key today, whether it requires a newer app version, or whether it requires an account even for configuration. No request was sent to the server.

## 3. Discovered domains, hosts, URLs, and identifiers

### 3.1 Application-specific findings (verified from APK)

| Value | Location | Purpose | Notes |
|---|---|---|---|
| `http://googfilmazappfordownfilmmedis.xyz` | DEX, split string fields in `Other.h`, `Other.TouchImageView`, `Other.e`, `Other.g`, `Other.i`, `Other.a`; resource `Txt804` | Default bootstrap host | Cleartext HTTP. Not present as one literal string. |
| `https://raw.githubusercontent.com/fj2016/delfa/main/list` | DEX, split string fields in the same classes | Fallback configuration source | Expected to return a literal base URL as plain text. Ownership of `fj2016/delfa` is unknown. |
| `<base>/app-plus/users.php?key=<redacted>&action=login` | `activity_splash.CheckUser`, `Other.f.d()`, `Other.g.a()`, `Other.g.j()` | First startup request, login, account actions | `action` varies; key is redacted. |
| `<base>/app-plus/video.php?key=<redacted>&action=<action>` | `Other.f.f()` and callers | Catalogue, details, search, comments, filters | Base URL comes from runtime configuration. |
| `<base>/app-plus/favs.php?key=<redacted>&action=<action>` | `Other.f.a()` and callers | Favorites | Base URL comes from runtime configuration. |
| `<base>/app-plus/tiket.php?key=<redacted>&action=<action>` | `Other.f.e()` and callers | Support tickets | Base URL comes from runtime configuration. |
| `<base>/app-plus/msgs.php?key=<redacted>&action=<action>` | `Other.f.b()` and callers | App update, subscription price, messages | Base URL comes from runtime configuration. |
| `<base>/app-plus/connection.php?key=<redacted>&action=<action>` | `Other.f.c()` | Connection state helper | Present in endpoint builder. |
| `<pay_url>request.php?id=<user>&post=1..4` | `activity_account_list` | Subscription purchase pages | `pay_url` comes from the `url` field of the `accountprice` response. |
| `https://play.google.com/store/apps/details?id=com.delfan.appmr` | `res/values/strings.xml`, `TitleMsg71` | Public app listing link | Not an API endpoint. |
| `https://t.me/Delfan_sup` | `res/values/strings.xml`, `Txt366` | Public support link | Not an API endpoint. |
| `https://t.me/apkclub` | `res/values/strings.xml`, `Txt367` | Public channel link | Not an API endpoint. |
| `delfan://` | Manifest deep-link scheme | In-app deep link | Not a network host. |

Remote configuration identifiers found in the APK:

- SharedPreferences file `MyPrefers`, key `"TextSize"` — actually caches the base URL.
- JSON keys listed in Section 2.1.
- Account/session fields stored under `MyPrefers` (`username`, `t`, `pass`).
- Advertising placement keys arrive in the startup response: `tapcell_main_key`, `tapcell_video_key`, `tapcell_any_banner_key`, and related flags. Their values are not in the APK.

### 3.2 Other embedded hosts (third-party libraries)

DEX strings also contain third-party SDK endpoints. They are not Delfan API entry points:

- Tapsell: `api.tapsell.ir`, `plus.tapsell.ir`, `play.tapsell.ir`.
- Google Play services/ads/auth: `accounts.google.com`, `www.googleapis.com`, `pagead2.googlesyndication.com`.
- Sentry: `sentry.pegah.tech` (SDK DSN strings are present but not reproduced here).
- Tapsell storage: `storage.backtory.com`.
- Cafe Bazaar: `cafebazaar.ir`.

### 3.3 Files and formats checked

- **DEX:** `classes.dex`, `classes2.dex`, `classes3.dex`, `classes4.dex`. No full literal for the primary Delfan host or the raw GitHub URL exists; both are assembled from fragments.
- **Resources:** `resources.arsc` and decoded XML. Only the Google Play and Telegram links above are app-specific URLs.
- **Assets:** only Persian font files (`Vazir`, `sans`, `yekan`). No JSON, text, or remote-config asset.
- **Native libraries:** none in the APK; therefore no native configuration file.
- **IP addresses:** no public IP literal was found. Only library constants `127.0.0.1` and `0.0.0.0` appear.

### 3.4 Public documentation search

Public web searches were run for the exact hostname, the GitHub path, and Delfan API documentation.

- No official Delfan API documentation, developer portal, or public description of these endpoints was found.
- The exact hostname search returned no official page or API reference.
- The GitHub path search returned no relevant public documentation.
- A third-party API aggregator page lists an API named "Delfan" at `majidapi.ir`. Nothing found connects it to this APK, its package `com.delfan.madp`, or its backend. It was **not** used and must not be treated as the original service without proof of ownership and authorization.

## 4. How `protocol`, `dtile`, `sim`, and `chart` are used

**Verified from APK, in `activity_splash` inner class `b`:**

- Source: the JSON response to the startup `action=login` request.
- Retrieval: all four values are read with `JSONObject.getString(...)`.
- Application condition: only when `forse` is `"TT"` or `"TF"`.
- Construction:

  ```text
  Other.b.f2894u = protocol + dtile + sim + chart
  ```

  There are no separators added between the fields. The server must return fragments that already contain the needed punctuation.

- Caching: only when `forse` equals `"TT"`, the built URL is saved to `MyPrefers` under `"TextSize"`.
- Later use: `activity_main` creates an `Other.f` URL builder from this value and derives the five endpoint bases used by the app:
  - `uf1` → `users.php`
  - `uf2` → `video.php`
  - `uf3` → `favs.php`
  - `uf4` → `tiket.php`
  - `uf5` → `msgs.php`
- Validation: unlike the GitHub fallback response, this concatenated value is not passed through `URLUtil.isValidUrl` before use.

The names suggest a scheme and parts of a host and path, but this is a **hypothesis**. The APK contains no values for these fields. Without a real response, the final base URL cannot be known.

## 5. API architecture

**Verified from APK:**

- **Transport:** custom Volley-style stack built into the app. Requests are mostly `POST` with `application/x-www-form-urlencoded; charset=UTF-8`.
- **Response encoding:** responses are converted from `ISO-8859-1` bytes to UTF-8, which is consistent with Persian JSON text.
- **Base URL:** selected at startup from cache, hardcoded default, or the GitHub fallback, then replaced by `protocol + dtile + sim + chart` from the config response when `forse` is `TT` or `TF`.
- **Fixed query parameter:** every API endpoint template includes `key=<static-app-key>`. The value is redacted.
- **Common form parameters on catalogue/account calls:**

  | Parameter | Source |
  |---|---|
  | `user_name` | Stored username, or empty for guest |
  | `token` | Stored session token, or empty for guest |
  | `body` | `auth` field from `infos[0]` in the startup response |
  | `an` | Value computed from server-supplied `q1`, `q2`, and other values |
  | `langueg` | Server-supplied title language setting |
  | `u_s` | Server-supplied night-mode setting |
  | `s_n` | Server-supplied text-size setting |
  | `apname` | `"Delfan"` |
  | `is_mobile` / `is_tv` | Device mode |

- **Platform actions:** endpoints are PHP files selected by an `action` query parameter. Observed action families include:
  - `users.php`: `login`, `new`, `change_pass`, `ReGetUserInfo`, `refresh_acc`, `SetLanguegTitleMovies`, `enable`, `resend_encode`.
  - `video.php`: `vitrin`, `movie_list`, `detials`, `last_sekons`, `collection_list`, `collection_show`, `mazamin`, `Filter_Option`, `filter_search`, `send_comment`, `last_view_movie`, `list_genre_country`, `set_filter_show_gc`, actor-related actions, and others.
  - `favs.php`: `show`, `new`, `del`, and related actions.
  - `tiket.php`: `all`, `select_tiket`, and related actions.
  - `msgs.php`: `appupdate`, `accountprice`, and related actions.
- **Pagination/filtering:** carried in the query string, for example `&pageno=1`, plus form fields for filters.
- **Response format:** JSON with keys such as `state_all`, `message`, `detiles`, `comments`, `casts`, `collection`, `download_link`, `related_movie`, and the home-row keys recorded in `analysis/APK_ANALYSIS.md`.
- **Payment:** `accountprice` returns a `url` field that becomes `pay_url`. The app then opens `pay_url + "request.php?id=" + username + "&post=1..4"` for different plans.

**Not verified:** Whether these routes still exist, whether the expected JSON schema is unchanged, and whether the static app key is accepted.

## 6. Authentication requirements

**User authentication (verified from APK):**

- Login uses `users.php?action=login` with `user_name`, `pass`, `android_id`, `app_verion`, `apname`, and `is_tv`.
- The response can contain `login`, `tosal`, `stete_account`, `name`, `sal`, `token`, `state_user`, `user_name`, and `uptime`.
- A successful user token and username are stored in `MyPrefers`.
- No OAuth, OpenID Connect, or public API-key portal is present. It is a custom form-based API.

**Application-level requirements (verified from APK):**

- The static `key` query parameter is required by every endpoint template.
- Catalogue calls send `body` (the server's `auth` value) and `an` (a computed value). Both come from the startup flow. Empty values on a failed bootstrap are likely to be rejected; this is a hypothesis because no response was observed.
- Catalogue calls can be made with empty `user_name` and `token`, so some browsing may be intended to work for guests after bootstrap. The server's actual policy is unknown.

**Playback and account gating (verified from APK):**

- Detail responses set `StatePlay`, `StateDownload`, `state_user`, and subscription fields.
- The links screen checks login and subscription flags before play or download actions.
- Play and download actions pass through an advertising step controlled by server flags.
- The remote link is transformed by an in-APK helper before it is sent to the player. This report does not reproduce that transformation.

## 7. What is known about content endpoints

| Area | Endpoint/action | Fields seen in code | Feasibility |
|---|---|---|---|
| Home catalogue | `video.php?action=vitrin` | `state_all`, `country`, `genre`, `ads`, `casts`, `sosial_ids`, `home_msg`, `updated_serie`, `NewMovie`, `NewSerie`, `Nostalgy`, `vige`, `Collection`, `mazamin`, year rows, `VoiteGiry` | Routes and many keys are known. Host and live schema are not verified. |
| Movie/series lists | `video.php?action=movie_list&pageno=N` | Item fields `videos_id`, `title`, `thumbnail_url`, `year`, `imdb` | Same limitation. Filters and parameters exist in code. |
| Details | `video.php?action=detials` with `id=<videos_id>` | `detiles[]`, `comments`, `casts`, `collection`; detail fields `title`, `year`, `description`, `thumbnail_url`, `imdb_rating`, `trailer_url`, `genre`, `country`, `related_movie`, `is_movie`, `IsMultiSession`, `subtitles`, `download_link`, `fav`, `StatePlay`, `StateDownload`, `shareText`, `state_serie`, `video_sizer` | Partial response contract is known. Not live-tested. |
| Seasons/episodes/links | Returned inside the detail response as `download_link`; parsed by `activity_show_links` | Movie link items: `name`, `link`, `subtitle`, `video_size`, `id`, `end`, button flags. Series: `session_title`, `links[]` with the same link fields. | The list structure is known. Actual link values require a live authorized response. |
| Search | `video.php` search/filter actions, live search in `fr_vitrin` etc. | Query and pagination parameters; response lists | Exact request maps were not fully enumerated in this pass. Server-side search is not required for sample mode. |
| Genres/collections/cast/news | `video.php` actions such as `list_genre_country`, `collection_list`, `collection_show`, cast and `mazamin` actions | Returned as JSON arrays/objects | Route families are known; host/schema not verified. |
| Favorites/tickets/account | `favs.php`, `tiket.php`, `msgs.php`, `users.php` | Standard JSON responses with `state_all` and `message` | Require working auth for user-specific data. |
| Artwork | URL fields in catalogue and detail JSON: `thumbnail_url`, `poster`, `pic_url` | Absolute URLs supplied by server | No artwork host or asset list is embedded in the APK. Hotlink rules and access control are unknown. |
| Payment | `msgs.php?action=accountprice` returns `url`; app opens `request.php?id=...&post=1..4` | `price1`, `price3`, `price6`, `price12`, `des`, `url`, `help` | Server and payment gateway are external. No credentials or payment integration should be assumed. |

## 8. Endpoint classification

### Class A — publicly identifiable endpoints usable legitimately

**None confirmed.**

- The Google Play and Telegram links are public, but they are not API or configuration endpoints.
- `https://raw.githubusercontent.com/fj2016/delfa/main/list` has no credentials and uses a public raw-content host, but its owner, liveness, and terms are unknown. It is not publicly documented and no permission to use it has been established. It is therefore placed in Class B.

### Class B — endpoints identified from the APK that require authorization or credentials

| Hostname | Purpose | How discovered | Publicly documented | Authentication required | Authorized and feasible |
|---|---|---|---|---|---|
| `googfilmazappfordownfilmmedis.xyz` | Primary bootstrap host; `/app-plus/users.php?...&action=login` returns config JSON and handles login | Split string fields and resource `Txt804` in `activity_splash` | No official documentation found | No user credentials on fresh install; static app key in query; device/app fields in form | Not authorized, not live-tested. HTTPS is absent. |
| `raw.githubusercontent.com` (path `/fj2016/delfa/main/list`) | Fallback config source returning a base URL | Split string fields in `activity_splash.GtCheckAcc` | No relevant documentation found | None in request | Ownership and permission unknown; not live-tested. |

### Class C — endpoints and functionality that cannot be determined without service access

- The **final API base URL** assembled from `protocol + dtile + sim + chart`.
- The current **app key validity**, **server `auth` value**, and **computed `an` value**.
- Live catalogue, detail, search, genre, collection, cast, and news responses.
- Actual artwork URLs and their hosting/access rules.
- Playback links (`download_link`, `links[].link`), subtitle URLs, and the result of the in-app link transformation.
- Subscription prices and `pay_url`.
- Working user accounts, tokens, entitlements, and purchased-subscription state.
- Any server-issued advertising placement keys and entitlement rules.
- The third-party API at `majidapi.ir`: not identified as the original backend, unverified, and not authorized for this project.

## 9. Feasibility by capability

| Capability | Feasible from APK alone? | What is missing |
|---|---|---|
| Home catalogue | No | Working bootstrap response, final base URL, valid app-level auth/config values |
| Movie and series lists | No | Same as above; live response schema |
| Genres, collections, cast, news | No | Same as above |
| Movie/series details | No | Live `detials` response |
| Seasons and episodes | No | Live `download_link` structure for series |
| Search | No for real content | Authorized API access |
| Artwork/images | No | Server-supplied image URLs and permission to load them |
| Playback | No | Authorized link values, account/subscription entitlement, permitted transformation/headers, content rights |
| Login/account | No | Working auth endpoint and authorized test account; never show fake success |
| Subscription/payment | No | Server-side `pay_url` and payment gateway; do not simulate |
| Favorites/tickets/comments | No | Authorized user session and backend |

## 10. Final verdict

**Can the existing Delfan Android TV application retrieve the real movies and series from the original Delfan service using only the original APK, without source code, API documentation, credentials, or server access?**

**No.**

The APK gives three useful facts:

1. A candidate primary bootstrap host and login/config endpoint.
2. A candidate public fallback configuration URL.
3. The route names and partial JSON field contract.

Those facts are not enough to retrieve content. The final API host is built from server-supplied fragments, the server supplies the app-level `auth` and computed request values, user accounts and entitlements are server-side, and every poster, episode, and stream link is delivered by the server. The hosts may be dead, changed, or restricted. No endpoint was contacted, so none of this is live-verified. Use of the API and content has not been authorized.

### Additional information or authorization needed

1. **Written authorization from the Delfan rights holder or service operator** to access the API and use the catalogue, artwork, and streams.
2. **The current official API base URL**, or permission to perform one authorized startup request to read the current configuration.
3. **API documentation or an owner-approved response sample** covering:
   - bootstrap/config response and `infos` fields;
   - request fields `body`, `an`, `key`, and their meaning;
   - catalogue/detail/episode/search schemas;
   - error and version-handling rules.
4. **Authorized app/client credentials** if the old embedded app key is no longer accepted, or a documented replacement mechanism.
5. **A test account and test entitlement** if catalogue or playback requires login or a subscription.
6. **Permission and CDN/header requirements for artwork and streaming URLs**, including subtitle files.
7. **Confirmation of HTTPS and current security requirements.** The default bootstrap URL in the old APK is plain HTTP and should not be trusted for credentials or production use.

Until these are supplied, the TV app should keep the sample data and demo playback unchanged. It must not silently present sample items as real content.

## 11. Review of the reconstructed project and required changes

This section answers the project review task. **No application code was changed in this phase.**

### 11.1 Current components

| File | Current behavior | Consequence for a real backend |
|---|---|---|
| `app/src/main/java/com/delfan/tv/AppContainer.kt` | Creates `SampleDelfanRepository`, `LocalSettingsRepository`, `UnavailableAuthRepository`, `DemoStreamResolver` | Needs a remote/sample mode switch and shared API client/session store. |
| `domain/repository/Repositories.kt` — `DelfanRepository` | Synchronous methods returning `HomeContent`, lists, items, genres, collections, cast, news, search results | Real network calls cannot block the UI. Methods must become suspend/Flow, or a cache must load before UI reads. |
| `data/SampleDelfanRepository.kt` | Offline repository backed by `SampleData` | Keep as explicit sample mode; add a separate `RemoteDelfanRepository` and mapper. |
| `data/SampleData.kt` | 12 movies, 6 series, genres, collections, cast, news | Keep as offline fallback only. Do not mix it into remote results. |
| `domain/model/Models.kt` — `MediaItem` | No artwork URL fields; episodes have no stream/subtitle URLs; `isSample` defaults to `true` | Add URL/remote-ID fields and per-episode link data. Remote items must set `isSample = false`. |
| `Repositories.kt` — `AuthRepository` | `AuthState` only has `Guest` and `Unavailable`; `AuthResult` only has `Unavailable`; login/register are synchronous | Add authenticated/loading/error states and suspend login/register/refresh/logout. Persist token securely. |
| `data/UnavailableAuthRepository.kt` | Always returns "server unavailable" | Keep for sample mode; replace with `RemoteAuthRepository` only when authorized. |
| `Repositories.kt` — `StreamResolver` | Synchronous `resolve(mediaId, episodeId): StreamSource?` | Real link resolution needs a suspend call, error states, and possibly request headers. |
| `player/DemoStreamResolver.kt` | Always returns the bundled `demo/sample.mp4` | Keep as demo mode. Add `RemoteStreamResolver` returning only server-supplied, authorized links. |
| `ui/screens/HomeScreen.kt`, `DetailsScreen.kt`, `PlayerScreen.kt`, `DelfanApp.kt` | Call catalogue/stream methods synchronously inside `remember` or route builders | Must load asynchronously with loading, empty, and error states. |

### 11.2 Exact changes required when an authorized API is available

1. **Add networking dependencies.**
   - Retrofit + OkHttp + a JSON converter (kotlinx.serialization or Gson).
   - Media3 already supports remote playback; add header support to the data source if the authorized CDN requires headers.

2. **Add API layer under `data/remote/`.**
   - `DelfanApi` interface using form-encoded POST calls for the five PHP endpoint families.
   - `BootstrapClient` for the startup flow: load config, obtain `protocol/dtile/sim/chart`, base URL, `auth`, and session state.
   - DTOs for the JSON contracts and mappers to domain models. Unknown fields must be optional so server additions do not crash the app.
   - Proper timeouts, retry limits, and error mapping. Do not copy the old APK's obfuscated signing/transformation helpers without owner authorization.

3. **Make catalogue access asynchronous.**
   - Change `DelfanRepository` methods to `suspend` functions returning domain results or `Result`.
   - Add loading/error UI states in `HomeScreen`, `CatalogScreen`, `GenresScreen`, `CollectionsScreen`, `DetailsScreen`, `SearchScreen`, and the navigation route builder in `DelfanApp.kt`.
   - Keep `SampleDelfanRepository` and implement the same interface for offline use.

4. **Extend domain models.**
   - `MediaItem`: artwork URL/poster URL, trailer URL, server content flags, state, share text, remote IDs.
   - `Episode`/`Season`: remote link list, subtitle URLs, quality/size labels, server IDs.
   - `MediaItem.isSample`: default to `false` in remote mapping; keep `true` only in `SampleData`.

5. **Implement authentication only if authorized.**
   - Extend `AuthState` and `AuthResult`, make functions suspend, and store tokens in encrypted local storage.
   - Add UI states for invalid credentials, network failure, and server unavailability.
   - Never report success until the server confirms it.

6. **Implement stream resolution.**
   - Add `RemoteStreamResolver` that resolves an item/episode only after authorized API checks.
   - Return `StreamSource.Remote(url, label)` with a clear real-content label, or an explicit error. It must never fall back to the demo asset unless the user chose sample mode.
   - Keep `DemoStreamResolver` for sample mode with its existing "demo playback" label.

7. **Update `AppContainer` with an explicit mode.**
   - Modes: `SAMPLE`, `REMOTE`, and optionally `REMOTE_WITH_SAMPLE_FALLBACK` chosen by the user, not silent.
   - In remote mode, a network failure shows an error and an option to switch to sample mode. It must not replace real items with sample items.

8. **Preserve offline behavior.**
   - Local settings, favorites, watch progress, and search history stay in `LocalSettingsRepository`.
   - Sample mode must continue to work without a network.

## 12. Limitations of this investigation

- Static analysis cannot prove a server is running, reachable, or unchanged.
- The primary bootstrap host uses HTTP; no TLS certificate or service authenticity was checked.
- The fallback GitHub repository may be private, deleted, stale, or unrelated to the current service.
- API actions and response keys were taken from decompiled code; some branches are obfuscated or not fully recoverable.
- No user account, subscription, or playback test was performed.
- No credentials, tokens, private keys, or request-signing secrets are reproduced in this report.
