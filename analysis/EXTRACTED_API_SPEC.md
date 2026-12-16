# Delfan Android TV — Extracted API Specification

Source of truth: static decompilation of `original-apk/Delfan.apk` (JADX output), plus non-destructive guest requests against the live bootstrap and catalogue endpoints. The APK was never modified.

> Application key: redacted. It is embedded in `DelfanProtocol.kt` in fragments (same values as the original APK) and is never written to logs or reports. Account credentials, tokens, and signatures must never be logged.

## 1. Transport Overview

- All discovered endpoints use **plain HTTP**. No HTTPS endpoint was found in the APK. The original manifest permits cleartext traffic (`usesCleartextTraffic=true`, network security config allows cleartext, system trust anchors only).
- Request format: `POST` with `application/x-www-form-urlencoded`.
- Response format: JSON, usually UTF-8 (some original code re-decoded ISO-8859-1 bytes as UTF-8). Persian text is common.
- API base URL: derived from the bootstrap response (section 2).
- Path layout: `<base>/app-plus/<file>?key=<app-key>&action=<action>[&pageno=N]`.

### Endpoint files

| File | Purpose |
|---|---|
| `users.php` | Bootstrap configuration, login, registration, session refresh, account/subscription |
| `vp1.php` | Catalogue, detail, streams, search/filter, casts, comments, collections, news, favorites-like votes |
| `favs.php` | Favorites list/add/delete |
| `tiket.php` | Support tickets |
| `msgs.php` | App update and subscription price info |
| `noconnection.php` | No-connection / fallback page (not fully extracted) |

## 2. Bootstrap and Fallback Configuration

### Primary bootstrap

`POST http://googfilmazappfordownfilmmedis.xyz/app-plus/users.php?key=<redacted>&action=login`

Headers: form-urlencoded body; original app sends no special auth header. Suggested `Accept: application/json`, `Accept-Language: fa`.

Form fields:

| Field | Value |
|---|---|
| `user_name` | empty for guest; saved username when restoring a session |
| `token` | empty for guest; saved token when restoring a session |
| `android_id` | Android `Settings.Secure.ANDROID_ID` |
| `app_verion` | `1` (spelling matches the APK) |
| `version_sp` | `ورژن 1 مود توسط unknown اپکلاب` |
| `is_tv` | `Yes` on TV builds (`Yes`/`No` in the original) |
| `apname` | `Delfan` |

Successful response fields used by the app:

- Top level: `allow` (`T`/`F`), `protocol`, `dtile`, `sim`, `chart`, `forse`, `q1`, `q2`, `tx_size`, `night_mode`, `ch_vp`, `iirn`, `msg`, `login`.
- `infos`: either a JSON array or a JSON string containing an array. First element:
  `login` (`T`/`F`/`E`), `auth`, `tosal`, `stete_account`, `name`, `sal`, `token`, `state_user`, `user_name`, `uptime`, `langueg_title_movies`, `unselected_genres`, `unselected_countryes`, `MsgHome`, `MsgHomeId`, `MsgFirstIn`, `TitleTdst`, `tdst`, `MsgStateble`, `StateDownload`, `StatePlay`.
- `msg` may contain a Persian status/error message (e.g. `نام کاربری یا رمز ورود اشتباه می باشد!`).

### Base URL derivation

- Original splash: if `forse` is `TT` or `TF`, base = `protocol + dtile + sim + chart` (live values produced `http://tahlilgaraan.ir`). If `forse` is `TT`, the base is also cached in preferences (`TextSize`) as a fallback. Otherwise the bootstrap host is used.
- Request signing uses `auth` from `infos[0].auth`. If `allow != T` or `auth` is missing, the response is not usable.

### Fallback configuration

`GET https://raw.githubusercontent.com/fj2016/delfa/main/list`

- Response is plain text containing a base URL (trimmed; validated to start with `http://` or `https://`).
- Live check: body was empty (newline only), so the fallback currently yields no usable URL.
- If fallback returns a valid URL, the app retries the bootstrap request against that base.

## 3. Request Signing and Challenge

### `body` field

The original app computes `body` once from `auth` and the app version and reuses it. Extracted formula (Java `Date.toString()` format, e.g. `Wed Dec 16 04:49:22 UTC 2026`):

```
md5(randomInt0..499 + "cotation")
+ auth
+ "fdaa94a151e2c5d4"
+ "74a290e8"
+ auth
+ "y87mdjsodon"
+ "c215sfxd545fgs"
+ md5(dateString + "cotation")
```

`randomInt` is `0..499`. The body is sent in the `body` form field. Raw `auth` instead of the signed body returned an empty HTTP 200 response in testing.

### `an` field

`an = md5((q1 + q2 + 101).toString())`

`101` comes from three obfuscated helpers: `UI` helper returning `84`, `9`, and `8` (`84 + 9 + 8 = 101`).

### Critical challenge rotation

Every successful signed API response returns new `q1` and `q2`. The next request MUST update both and recompute `an`, otherwise the server returns:

`{"state_all":"F","msg":"1 - خطا در شناسایی ارتباط! ..."}`

Live verification also showed a second rule: after a fresh bootstrap, non-`vitrin` actions (`movie_list`, `filter_search`, `cast_list`) fail with `2 - خطا در شناسایی ارتباط!` until `vitrin` succeeds once and returns the first API challenge pair. The original app naturally enters through `fr_vitrin`. The new client therefore performs one priming `vitrin` call right after bootstrap before any other action.

### Common signed form fields

| Field | Value |
|---|---|
| `user_name` | account username or empty for guest |
| `token` | account token or empty for guest |
| `body` | signed body above |
| `an` | challenge hash above |
| `langueg` | original value comes from `langueg_title_movies` after login; empty for guest in decompiled default. Implementation sends `fa`. |
| `u_s` | `night_mode` from bootstrap |
| `s_n` | `tx_size` from bootstrap |
| `apname` | `Delfan` |

Plus endpoint-specific fields below.

## 4. Authentication and Account Flows (`users.php`)

### Login

`POST users.php?key=...&action=login`

Fields: `user_name`, `pass`, `android_id`, `app_verion=1`, `apname=Delfan`, `is_tv=Yes|No` (no `an`/`body` in this call).

Response: `infos` (array or JSON string array), first object:
`login` (`T` success, `F` failure, `E` other state), `msg`, `tosal`, `stete_account`, `name`, `sal`, `token`, `state_user`, `user_name`, `uptime`.

Success stores `user_name` and `token`; password is never stored. Session restore can pass saved `user_name`/`token` into the bootstrap request.

### Registration

`POST users.php?key=...&action=new`

Fields: `name`, `user_name` (original validates 11-digit mobile), `pass`, `apname=Delfan`, `is_tv=Yes|No`.

Response parsing in `activity_signup`: `login`, `user_name`, `token`; success when `login=T` and returned `user_name` matches. SMS/activation behavior is implied by the original flow but the exact follow-up screen is not fully extracted.

### Refresh / account status

- `POST users.php?action=refresh_acc` — fields: `user_name`, `token`; returns `infos[]` account fields (`login`, `tosal`, `stete_account`, `name`, `sal`, `token`, `state_user`, `uptime`).
- `POST users.php?action=ReGetUserInfo` — fields: `user_name`, `token`, `apname`; returns array entries with `check`, `tosal`, `stete_account`.
- `POST msgs.php?action=accountprice` — fields: `user_id`, `user_name`, `token`, `apname`; returns `price1`, `price3`, `price6`, `price12`, `des`, `url`, `help`, `en_help`, `date_tosal`, `stete_account`. Exact meaning of `user_id` is not established (mark unknown).
- `POST msgs.php?action=appupdate` — fields: `user_name`, `token`; returns array with `version`, `message`.
- `POST users.php?action=change_pass` — fields observed: `user_name`, `step` (`1..3`), `code_forget`, `new_pass`. Exact step-by-step response fields were not fully extracted (mark unknown).

## 5. Catalogue Endpoints (`vp1.php`)

All calls include common signed fields unless noted.

### `vitrin` (home)

No extra fields. Live response top-level keys:
`all`, `nasnal`, `iran`, `genre`, `mazamin`, `country`, `telegram_channel`, `ads`, `casts`, `sosial_ids`, `updated_serie`, `NewMovie`, `NewSerie`, `NewMovieAndSerieYear`, `NewMovieAndSerieYearFrom`, `Nostalgy`, `banner_cnt`, `Collection`, `VoiteGiry`, `home_msg`, `vige`, `state_all`, `q1`, `q2`, `tx_size`, `noskheha`, `tlg_ch_url`.

List item fields: `id`, `videos_id`, `title`, `thumbnail_url`, `year`, `imdb`. Genre: `genre_id`, `name`. Country: `country_id`, `name`. Collection: `id`, `title`, `thumbnail_url`. Cast: `id`, `name`, `action_user`, `pic_url`. Ads: `state`, `pic_url`, `link_url`, `text`.

### `movie_list`

Query: `&pageno=N`. Fields:
`c` (`2` = all; `0`/`1` are other tabs, exact meaning not fully established), `select_dub`, `unselected_genres`, `unselected_countryes`, `is_movie` = `movie` or `serie`.

Response: `all` (list, 18 items per live page), `genre`, `country`, `total_page`, `test`, `state_all`, `q1`, `q2`, `tx_size`.

### `detials` (spelling matches server)

Fields: `id` (videos id), `is_mobile` (`0` for TV, `1` mobile).

Response: `detiles[]`, `comments`, `casts`, `new_part`, `collection`, `related_movie`, `state_all`, `q1`, `q2`, `tx_size`.

`detiles[0]` keys: `StateDownload`, `StatePlay`, `StateExDownloader`, `id`, `title`, `description` (HTML with `<br>`), `have_hd`, `year`, `imdb_rating`, `ply`, `poster_url`, `thumbnail_url`, `trailer_url`, `is_duble`, `video_sizer`, `state_serie`, `genre`, `country`, `fav`, `is_movie` (`1` movie / `0` series), `download_link`, `related_movie`, `subtitles`, `shareText`, `IsMultiSession`.

`comments[]`: `id`, `name`, `des`, `des_admin`, `sal`, `spoyl`, and for `my-comments` also `video_title`.

`casts[]`: cast objects as in `cast_list`.

### `download_link` and playback resolution

Movie: array of link objects.
Series: array of session objects `{session_title, links:[link objects]}` (multi-session supported by structure; `IsMultiSession` flag exists).

Link object fields:
`link`, `name`, `id`, `end`, `subtitle`, `video_size`, `BtnPlayOnline`, `BtnPlayVlc`, `BtnPlayMx`, `BtnDownloaderInner`, `BtnDownloaderADM`, `BtnDownloaderOther`.

Live example:
`link = http://googfilmazappfordownfilmmedis.xyz/play-link/play.php?&t=movie&i=73368&m=&ap=Delfan`
followed by a 302 redirect chain to an MKV file on a CDN with `Accept-Ranges: bytes`.

- `subtitle`: SubRip URL when non-empty; empty in the live movie sample.
- `StatePlay` / `StateDownload`: server authorization flags for the current account state. Guest sample: `StatePlay=F`, `StateDownload=T`, even though link objects are present.
- Button flags such as `BtnPlayOnline=TFF` / `BtnPlayVlc=TFT`. Only the first character is used for visibility in the original UI.
- `UseTrmPlay` path: when the button mode is `TFT` or `TTT`, the original calls `g.u(url + end + "&s=mpp")`. The internals/constants of `g.u` were never assigned in normal flow and are **unknown**; this project refuses to guess that transform. Live `BtnPlayOnline` was `TFF`.

### `last_sekons`

Query: `&pageno=1`. Field: `q` = `Sekans` or `Trailer`. Response keys seen: `sekons_list`, `movie_list`, `detiles`; first-page arrays were empty in live checks. Exact season/episode grouping beyond `download_link` sessions is not established.

### `collection_list`

Query: `&pageno=N`. Response: `list[]` with `id`, `title`, `thumbnail_url`.

### `collection_show`

Query: `&pageno=N`. Field: `video_id` = collection id. Response: `list[]` of movie list items. **Static only** (not live-verified in this phase).

### `list_genre_country`

No extra fields. Response: `genre[]` (`genre_id`, `name`, `checked`), `country[]` (`country_id`, `name`, `checked`).

### `Filter_Option`

No extra fields. Response: `genre[]` (`id`, `genre_id`, `name`), `country[]` (`country_id`, `name`).

### `filter_search` (search and advanced filters)

Query: `&pageno=N`. Fields:
`type`, `dub`, `genre`, `country`, `imdb`, `sort_by`, `year_from`, `year_to`, `StateSerie`, `search_text`.

Response live keys: `all`, `test`, `is_end`, `country`, `state_all`, `q1`, `q2`, `tx_size`. Live checks succeeded with `search_text=مارسوپیلامی` and with a non-empty `genre` id.

### `mazamin` (news/notices)

No extra fields. Response: `all[]` with `id`, `title` (more fields may exist; live sample only exposed these).

### Cast endpoints

- `cast_list&pageno=N` — field `cast_type` = `cast` (extracted from `fr_vitrin` / `activity_search_cast`). Response: `movie_list[]` where items are cast members: `id`, `name`, `action_user`, `pic_url`.
- `show_movie_cast&pageno=N` — fields `cast_id`, `cast_type`. Response: `movie_list[]` (`videos_id`, `title`, `thumbnail_url`, `year`, `imdb`) and `bio`.
- `search_cast&pageno=N` — fields `q`, `cast_type`. Response: `movie_list[]` with cast-member fields (`id`, `name`, `action_user`, `pic_url`).
- `cast_type` value `actor` caused HTTP 500 in a live check; `cast` worked. Other role values are unknown.

### Comments and votes

- Send comment: `send_comment` (likely `vp1.php?action=send_comment`) — fields `video_id`, `name_user`, `comment_des`; response has `state_all`, `state`, `message`.
- Comment list actions seen in `activity_my_comments`: `my-comments&pageno=N`, `select_comment&pageno=N`; fields `video_id`. `delete-comment` used from comment adapter.
- Vote actions seen in class strings: `ConvertVoiteToAcc`, `show_my_voites`, `set_daily_voite`. Exact fields/responses not fully extracted (mark unknown).
- `last_view_movie&pageno=N` — no extra fields seen.
- `set_filter_show_gc` — used by `activity_settings_genre_country`; exact fields not fully extracted (mark unknown).

## 6. Favorites (`favs.php`)

- `favs.php?action=show&pageno=N` — live response was a top-level JSON array (60 items in a guest check). Item fields follow movie list items (`id`, `videos_id`, `title`, `thumbnail_url`, `year`, `imdb`, `is_movie`).
- `favs.php?action=new` — add favorite. Fields in original: `id` (video id), plus stored `user_name`/`token` (and possibly common signed fields; request class extends the same base client).
- `favs.php?action=del` — remove favorite; same fields.

## 7. Support Tickets (`tiket.php`)

- `tiket.php?action=all&pageno=N` — field `user_name`; response includes `allow_req_film`, `allow_req_film_msg`, `mg_in_send_tiket`, and ticket list items (`id`, `user_name`, `tit`, `des`, `sal`, `state`, `child_id`, `StateOpen`).
- `tiket.php?action=select_tiket&user_name=<u>&pageno=N` — field `id`; response ticket messages.
- Send/answer: POST to `tiket.php` with fields `user_name`, `tit`, `des`, `child_id`; exact action suffix for send was not established (mark unknown; not implemented).

## 8. Device and TV Parameters

- `apname=Delfan` constant.
- `app_verion=1`; `version_sp` as above.
- TV detection in the original: `uiMode` TV or resource flag; sends `is_tv=Yes` and detail `is_mobile=0` for TV.
- `android_id` from Android secure settings; no other device identifiers observed.
- `langueg` (misspelled in protocol) is populated from account `langueg_title_movies` after login; guest default empty.
- UI preferences mapped into requests: `u_s` from `night_mode`, `s_n` from `tx_size`.

## 9. Known Unknowns

- Exact HTTPS support: none observed; all live endpoints are HTTP.
- Internal behavior of `g.u` URL transform (`UseTrmPlay`, modes `TFT`/`TTT`).
- Exact `c`, `type`, `dub`, `sort_by`, `year_from`, `year_to`, `StateSerie` value domains for `movie_list` / `filter_search`.
- Exact `cast_type` values beyond `cast`.
- `set_filter_show_gc`, vote actions, `last_view_movie`, `new_part`, `IsMultiSession`, and `last_sekons` response semantics.
- Ticket send action suffix; password reset step-by-step responses; subscription purchase/payment completion flow (`accountprice` URL handling not fully extracted).
- Whether `favs.php?action=show` rotates `q1`/`q2` (top-level array has no challenge fields in observed response).
- Exact fallback list source format beyond a single URL (live list was empty).
