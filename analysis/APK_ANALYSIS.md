# تحلیل بسته اصلی دلفان (APK Analysis)

این سند نتیجه بررسی بسته اصلی `original-apk/Delfan.apk` است. همه یافته‌ها از خود فایل APK به دست آمده‌اند. هیچ کد منبع اصلی، مستندات API یا دسترسی سرور در دسترس نبود. بسته اصلی تغییر داده نشده است.

ابزارهای استفاده‌شده: `aapt2` (build-tools 35.0.0)، `jadx` 1.5.1 (برای decompile به‌صورت مرجع)، `unzip`.

## 1. اطلاعات پایه بسته

| مورد | مقدار |
|---|---|
| مسیر فایل | `original-apk/Delfan.apk` |
| حجم | ۹٫۲۵۵٫۰۶۶ بایت (حدود ۸٫۸ مگابایت) |
| نام بسته | `com.delfan.madp` |
| نسخه | `versionName="1"`، `versionCode=1` |
| SDK | `minSdkVersion=21`، `targetSdkVersion=34`، `compileSdkVersion=32` |
| نام نمایشی | «دلفان» (`application-label`) |
| آیکون | `res/mipmap-*/ic_launcher.png` (آیکون تطبیقی نیز دارد) |
| بنر | همان آیکون برنامه (`android:banner`) |
| امضا | دارای `META-INF/CERT.RSA` (امضای نسخه ۱/jar)؛ کلید امضا در دسترس نیست |
| `supportsRtl` | `false` در Manifest (راست‌به‌چپ به‌صورت دستی در Layoutها پیاده شده) |
| `usesCleartextTraffic` | `true` (با `networkSecurityConfig`) |
| تعداد فایل‌های بسته | ۱۳۸۸ |

فایل‌های DEX: `classes.dex` (۸٫۷۹ مگابایت)، `classes2.dex` (۳٫۳۴ مگابایت)، `classes3.dex` و `classes4.dex` (هرکدام ۶٫۷ کیلوبایت). `resources.arsc` حدود ۲٫۱۷ مگابایت.

## 2. Manifest

### مجوزها
- `android.permission.INTERNET`
- `android.permission.ACCESS_NETWORK_STATE`
- `android.permission.READ_EXTERNAL_STORAGE` و `WRITE_EXTERNAL_STORAGE`
- `android.permission.WAKE_LOCK`
- `android.permission.ACCESS_WIFI_STATE` و `CHANGE_WIFI_STATE`
- `com.google.android.gms.permission.AD_ID`
- مجوز داخلی `DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION` (ساخته AndroidX)

### قابلیت‌های سخت‌افزاری
- `android.software.leanback` با `required=false`
- `android.hardware.touchscreen` با `required=false`

پس برنامه برای نصب روی تلویزیون محدودیتی ایجاد نمی‌کند، اما هیچ‌کدام از قابلیت‌های TV را «الزامی» اعلام نمی‌کند.

### Activityها (همه در `com.delfan.madp.Acts` به جز SelectedActivity)
- `activity_splash` — **exported=true**، راه‌انداز اصلی:
  - intent-filter با `MAIN` + `LAUNCHER` + `LEANBACK_LAUNCHER`
  - intent-filter عمیق‌لینک با scheme `delfan`
- `activity_video_player` — **exported=true**، تم اختصاصی `@0x7f130243`
- `SelectedActivity` (`com.delfan.madp.SelectedActivity`) — **exported=true**
- ۲۵ Activity دیگر با `exported=false`: `activity_main`، `activity_detials_video`، `activity_show_links`، `activity_login`، `activity_signup`، `activity_forgetpass`، `activity_get_free_acc`، `activity_account_list`، `activity_tikets`، `activity_send_tiket`، `activity_show_tiket`، `activity_my_comments`، `activity_filters`، `activity_settings_genre_country`، `activity_collection_list`، `activity_show_collection_movies`، `activity_casts`، `activity_casts_list`، `activity_search_cast`، `activity_show_news`، `activity_last_movie_view`، `activity_show_img`، `activity_encode`، `activity_off_filtershekan`

### سرویس‌ها، Providerها و کتابخانه‌های اعلام‌شده در Manifest
- `com.google.android.gms.auth.api.signin.RevocationBoundService` و `SignInHubActivity` (Google Sign-In)
- `ir.tapsell.sdk.advertiser.TapsellAdActivity` (SDK تبلیغات تپسل)
- `mete-data` با کلید `applovin.sdk.key` (SDK تبلیغات AppLovin)
- `com.facebook.sdk.AutoLogAppEventsEnabled=false`
- `com.squareup.picasso.PicassoProvider`
- `com.bumptech.glide.integration.okhttp3.OkHttpGlideModule`
- `androidx.startup.InitializationProvider` (Emoji2، Lifecycle)
- `queries`: intent VIEW با scheme `https` و بسته `com.farsitel.bazaar` (کافه‌بازار)

> نکته امنیتی: مقادیر کلیدهای SDK تبلیغاتی و رشته‌های امضای درخواست در کد وجود دارند. در این سند و در پروژه بازسازی، هیچ‌کدام بازتولید یا استفاده نشده‌اند.

## 3. معماری برنامه اصلی

برنامه یک اپلیکیشن موبایل فارسی (RTL) با ساختار کلاسیک Android Views است:

- **الگو**: Activity + Fragment + RecyclerView + DataBinding/ViewBinding. Bookmark/نماها از `com.delfan.madp.databinding.*` و `fragments/` قابل تشخیص است.
- **صفحه اصلی** (`activity_main`): `DrawerLayout` + `BottomNavigationView` با ۵ تب:
  - ویترین (`fr_vitrin`) — خانه
  - سینمایی (`fr_cinema`)
  - سریال (`fr_serie`)
  - سکانس (`fr_sekans`)
  - علاقه‌مندی (`fr_favs`)
  - منوی کشویی (`dr_menu`): ویترین، سینمایی، سریال، سکانس، علاقه‌مندی‌ها، آخرین بازدیدها، جستجوی فیلم و سریال، جستجوی پیشرفته، جستجوی بازیگران، حساب کاربری/ورود/ثبت‌نام، خرید/بروزرسانی اشتراک، نظرات من، پشتیبانی، شبکه‌های اجتماعی، حالت شب، تغییر زبان عناوین، دانلود/آپدیت.
- **شبکه (Networking)**: لایه Volleyمانند در پکیج‌های obfuscate شده `c.*` و `d.*` (کلاس `d.l` نمونه RequestQueue می‌سازد و `c.n` اجرای درخواست‌ها را انجام می‌دهد). درخواست‌ها از نوع فرم/JSON هستند و پاسخ با کدگذاری ISO-8859-1 به UTF-8 تبدیل می‌شود (`new String(str.getBytes("ISO-8859-1"), "UTF-8")`) که نشانه پاسخ‌های فارسی از سرور است.
- **پیکربندی پویا**: آدرس پایه سرور در خود APK ثابت نیست. در `activity_splash` پس از دریافت پاسخ اولیه (JSON)، فیلدهای `forse`، `protocol`، `dtile`، `sim`، `chart`، `allow` خوانده می‌شوند و آدرس پایه از `protocol + dtile + sim + chart` ساخته و در `Other.b.f2894u` ذخیره می‌شود. بخش‌هایی از مسیرها نیز از رشته‌های تکه‌تکه در `Other.g`، `Other.d`، `Other.e` و `TouchImageView` سرهم می‌شوند (مثلاً `f2901f="m/fj201"`، `f2916c="ain/list"`، `f2922i="thubuserconte"`، `f2918e="nt.co"`، `f2926m=".ph"`).
- **کلیدهای پاسخ پیکربندی اولیه**: `infos`، `ch_vp`، `q1`، `q2`، `tx_size`، `iirn`، `forse`، `protocol`، `dtile`، `sim`، `chart`، `allow`، `tapcell_enable_video`، `tapcell_main_key`، `tapcell_video_key`، `tapcell_any_banner_key`، `tapcell_count_show_video`، `tapcell_enable_any_banner`.
- **کلیدهای پاسخ صفحه اصلی** (از `fr_vitrin`): `state_all`، `message`، `country`، `genre`، `ads`، `casts`، `sosial_ids`، `home_msg`، `updated_serie`، `NewMovie`، `NewSerie`، `Nostalgy`، `vige`، `Collection`، `mazamin`، `NewMovieAndSerieYear`، `NewMovieAndSerieYearFrom`، `telegram_channel`، `VoiteGiry`. آیتم‌های فیلم/سریال شامل `videos_id`، `title`، `thumbnail_url`، `year`، `imdb` هستند.
- **احراز هویت**: ورود با «شماره موبایل» و «رمز ورود» (`activity_login`). توکن و نام کاربری در `SharedPreferences` با نام `MyPrefers` ذخیره می‌شوند. درخواست‌ها فیلدهای `user_name`، `token`، `android_id`، `app_verion`، `version_sp`، `is_tv`، `apname` را می‌فرستند. امضای درخواست با MD5 و رشته‌های ثابت موجود در کد (`Other.i`/`Other.g`/`Other.a`) ساخته می‌شود.
- **پرداخت/اشتراک**: صفحه `activity_account_list` آدرس `pay_url + "request.php?id=" + user + "&post=1..4"` را می‌سازد (تعیین نوع اشتراک). درگاه پرداخت و منطق کامل در سرور است.
- **پخش ویدیو**: `activity_video_player` از **AndroidX Media3 ExoPlayer** با `PlayerView`، `DefaultTrackSelector`، `MediaItem` و `SubtitleConfiguration` (زیرنویس SubRip فارسی) استفاده می‌کند. کنترلر سفارشی (`custom_exo_controller_view`) با انتخاب صدا (`AudioAdapter`) و زیرنویس (`SubtitleAdapter`)، سرعت پخش، تمام‌صفحه و حرکات لمسی برای نور/صدا دارد. صفحه‌های `activity_show_links` فصل‌ها، قسمت‌ها و لینک‌های پخش/دانلود را نشان می‌دهند (کلیدهای `links`، `link`، `session_title`، `subtitle`، `video_size`، `videoid`، `IsMultiSession`).
- **نظرات**: در صفحه جزئیات (`activity_detials_video`) با کلیدهای `comments`، `commentText`، `name_user`، `fav`، `spoyl` و `activity_my_comments`.
- **فیلتر پیشرفته**: `activity_filters` با فیلدهای `TxtFilter1` تا `TxtFilter12` (دسته، ژانرها، کشورها، امتیاز IMDb، محتوا، ترتیب، سال انتشار، وضعیت پخش، نام).
- **تیکت/پشتیبانی**: `activity_tikets`، `activity_send_tiket`، `activity_show_tiket` با عنوان‌های «اشتراک»، «مشکلات فنی»، «درخواست فیلم»، «سایر» و «اطلاعیه‌ها».
- **سایر امکانات**: آخرین بازدیدها (`activity_last_movie_view`)، اخبار (`activity_show_news`)، مجموعه‌ها/کالکشن‌ها (`activity_collection_list`، `activity_show_collection_movies`)، بازیگران (`activity_casts`، `activity_casts_list`، `activity_search_cast`)، مضامین (`mazamin`)، حالت شب، تغییر زبان عناوین (فارسی/انگلیسی)، لغو تحریم/فیلترشکن (`activity_off_filtershekan`)، نمایش تصویر (`activity_show_img`)، رمزگذاری/ورود کد (`activity_encode`)، دعوت به دوستان و امتیازگیری، خرید/تمدید اشتراک.

### کلیدهای صفحه جزئیات (`activity_detials_video`)
`videoid`، `videos_id`، `title`، `des`، `description`، `des_admin`، `genre`، `country`، `imdb_rating`، `year`، `casts`، `comments`، `related_movie`، `poster`، `thumbnail_url`، `trailer_url`، `subtitles`، `download_link`، `state_serie`، `state`، `state_all`، `IsMultiSession`، `have_hd`، `is_duble`، `is_movie`، `sal`، `fav`، `spoyl`، `collection`، `action_user`، `search_play`، `htt`، `ply`، `link`، `what`، `video_sizer`.

## 4. صفحه‌ها و Layoutها

۱۰۱ Layout اختصاصی برنامه (بدون احتساب Layoutهای کتابخانه‌ها) شناسایی شد؛ از جمله:
`activity_main`، `fr_vitrin`، `fr_cinema`، `fr_serie`، `fr_sekans`، `fr_favs`، `dr_menu`، `activity_detials_video`، `activity_show_links`، `activity_video_player`، `custom_exo_controller_view`، `item_player`، `item_film_home`، `item_seryal_home`، `item_secons`، `item_cast_home`، `item_collection_home`، `item_comment`، `item_genre`، `item_country`، `item_tiket`، `item_list_tikets`، `activity_login`، `activity_signup`، `activity_forgetpass`، `activity_get_free_acc`، `activity_account_list`، `activity_tikets`، `activity_send_tiket`، `activity_show_tiket`، `activity_filters`، `activity_settings_genre_country`، `activity_collection_list`، `activity_show_collection_movies`، `activity_casts`، `activity_casts_list`، `activity_search_cast`، `activity_show_news`، `activity_last_movie_view`، `activity_splash`، `activity_off_filtershekan`، `activity_encode`، `activity_show_img`، و دیالوگ‌های `popup_*` (خرید اشتراک، قطع اتصال، فیلتر سال/ژانر، لیست، پیام، پلی‌لیست و ...).

فهرست کامل صفحه‌ها با طراحی پیشنهادی TV در `analysis/SCREEN_INVENTORY.md` آمده است.

## 5. دارایی‌های بصری استخراج‌شده

- **لوگو**: `res/drawable/logo_sp.png` (نشان آبی دلفان، ۲۰۰×۱۹۶) — در پروژه جدید به‌عنوان `ic_delfan_logo.png` استفاده شد.
- **آیکون برنامه**: `res/mipmap-*/ic_launcher.png`، `ic_launcher_round.png`، `ic_launcher_foreground.png` — در پروژه جدید بازاستفاده شدند.
- **زمینه منوی کشویی**: `res/drawable/bg_dr_menu.jpg` و `bg_dr_menu_dark.jpg` — در ساخت بنر تلویزیون و پس‌زمینه استفاده شد.
- **فونت‌های فارسی**: `assets/fonts/Vazir-Regular.ttf` (۱۲۶ کیلوبایت)، `assets/vazir.ttf`، `assets/yekan.ttf`، `assets/sans.ttf`، `res/font/bustan.ttf`، `res/font/algrean.ttf`، `res/font/vazir.ttf`، `res/font/yekan.ttf`، `res/font/sans.ttf`، `res/font/roboto_medium_numbers.ttf`. فونت **وزیر** (Vazir-Regular) در پروژه جدید استفاده شد.
- **رنگ‌های اصلی** (استخراج از `resources.arsc`):
  - آبی اصلی دلفان: `#01579B` (`colorPrimary`، `purple_500`، `teal_200`)
  - آبی روشن/فوکوس: `#29B6F6`، `#2196F3`، `#4BC6FD` (`BgBtnFiltersActSeleted`)، `#0277BD`
  - پس‌زمینه شب: `#3C3C3C`، `#242424`، `#1E1E1E`، `#181818`، `#000000`
  - متن: سفید `#FFFFFF`، خاکستری `#A3A3A3`، `#686767`؛ زرد `#FFEB3B`، نارنجی IMDb `#FF9800`، قرمز `#FF3026`
- **آیکون‌های اختصاصی**: `ic_imdb.png`، `ic_play_day/night.png`، `ic_sekons.png`، `ic_genre.png`، `ic_country.png`، `ic_mazamin_day/night.xml`، `ic_basket_day.png`، `ic_support.png`، `ic_telegram.png`، `ic_insta.png`، `avatar_user.png`، `avatar_support.png`، `placeholder.png`، `disconnect2.png`، `ic_vlc.png`، `ic_mx.png`، `ic_adm.png` و آیکون‌های کنترل پخش (`ic_forward_10`، `ic_replay`، `ic_sound_on/off`، `full_screen`).
- **انیمیشن‌ها**: مجموعه‌های استاندارد AndroidX/Material و انیمیشن‌های کوچک برنامه (`fade_in` و ...).
- **تصاویر فیلم/سریال**: در APK وجود ندارد؛ همه تصاویر محتوا از سرور بارگیری می‌شوند (`thumbnail_url`، `poster`، `pic_url`).

## 6. کتابخانه‌ها و وابستگی‌های قابل تشخیص

از روی Manifest و کد decompile‌شده:
- AndroidX: AppCompat، Material Components، ConstraintLayout، CardView، RecyclerView، ViewPager2، SwipeRefreshLayout، DrawerLayout، BottomNavigationView، Fragment، Lifecycle، Startup، ExifInterface، Core
- DataBinding و ViewBinding
- **Media3 ExoPlayer + Media3 UI** (پخش ویدیو)
- **Glide** (+ OkHttp integration) و **Picasso** (بارگذاری تصویر)
- **OkHttp**، **Gson/JSON org.json**، **Guava** (کلاس‌های `com.google.common.*` در کد دیده می‌شوند)
- **Google Play Services Auth** (ورود با گوگل)
- **Tapsell Ads SDK** و **AppLovin SDK** (تبلیغات)
- لایه شبکه Volleyمانند در کلاس‌های obfuscate شده `c.*` / `d.*`
- Kotlin runtime در کد وجود دارد اما بخش اصلی برنامه به جاوا decompile شده است

## 7. پشتیبانی تلویزیون در بسته اصلی

- `LEANBACK_LAUNCHER` در Intent-filter صفحه Splash وجود دارد و `leanback required=false` است.
- برنامه تشخیص تلویزیون دارد: `(uiMode & 15) == Configuration.UI_MODE_TYPE_TELEVISION` و مقدار `is_tv` را به سرور می‌فرستد؛ در `Other.g` مقداری برای چیدمان TV/موبایل (`is_mobile`) وجود دارد و در چند Activity رفتاری متفاوت دارد.
- با این حال رابط کاربری برای موبایل طراحی شده است: نوار پایین، منوی کشویی لمسی، ژست‌های لمسی نور/صدا، تراکم بالای اطلاعات، اندازه‌های کوچک متن، آیکون‌های ۴۸dp و بدون حالت فوکوس مشخص برای کنترل از راه دور. `supportsRtl=false` است و RTL با جابه‌جایی دستی Viewها انجام شده است.
- نتیجه: بسته اصلی فقط «روی تلویزیون اجرا می‌شود»، اما تجربه‌ای طراحی‌شده برای تلویزیون و کنترل از راه دور ندارد. بنابراین بازسازی کامل UI برای TV ضروری بود.

## 8. محدودیت‌های فنی شناخته‌شده

- کد decompile‌شده کامل و قابل کامپایل نیست (obfuscation، rename شدن فیلدها، کدهای حذف‌شده با R8، متدهای `/* bridge */`).
- آدرس پایه API و بخشی از مسیرها در APK ثابت نیستند و از پاسخ سرور ساخته می‌شوند؛ بدون سرور، دسترسی به API واقعی ممکن نیست.
- محتوای واقعی (فیلم، سریال، پوستر، لینک پخش، نظرات، تیکت‌ها) همه سمت سرور هستند.
- امضای اصلی در دسترس نیست؛ نسخه جدید هویت امضای متفاوتی دارد و نمی‌تواند نسخه اصلی را به‌روزرسانی کند.
- SDKهای تبلیغاتی و کلیدهای آن‌ها در بازسازی استفاده نشده‌اند.

جزئیات بیشتر در `analysis/TECHNICAL_LIMITATIONS.md`.
