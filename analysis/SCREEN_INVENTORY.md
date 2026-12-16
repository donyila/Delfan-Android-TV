# فهرست صفحه‌ها (Screen Inventory)

ستون «وضعیت در بازسازی TV» مشخص می‌کند هر صفحه در برنامه جدید `com.delfan.tv` چگونه پیاده شده است.

## صفحه‌های کشف‌شده در بسته اصلی

| # | صفحه (Activity / Layout) | هدف | منابع بصری موجود | طراحی پیشنهادی و وضعیت در TV |
|---|---|---|---|---|
| 1 | `activity_splash` | راه‌اندازی، دریافت پیکربندی از سرور، بررسی نسخه و اتصال | `logo_sp.png`، پس‌زمینه آبی، فونت‌ها | صفحه شروع کوتاه و ورود مستقیم به خانه؛ **پیاده‌شده** به‌صورت راه‌اندازی مستقیم Compose بدون انتظار سرور |
| 2 | `activity_main` + `dr_menu` | صفحه اصلی با Drawer، تب‌های پایین و منوی کناری | `bg_dr_menu.jpg`، `logo_sp.png`، رنگ‌های آبی | **پیاده‌شده**: منوی کناری TV با ۹ گزینه، فوکوس واضح، بدون Drawer لمسی |
| 3 | `fr_vitrin` | ویترین: بنر، سریال‌های بروز شده، فیلم‌های جدید، نوستالژی، ویژه‌ها، کالکشن‌ها، مضامین | Layout `fr_vitrin`, `item_film_home`, `item_seryal_home`, `item_collection_home` | **پیاده‌شده** در `HomeScreen`: بنر ویژه بزرگ، ردیف «ادامه تماشا»، ردیف‌های افقی بزرگ |
| 4 | `fr_cinema` | فهرست فیلم‌های سینمایی با صفحه‌بندی، فیلتر ژانر/دوبله/زیرنویس | `layout-land/fr_cinema`، `item_film_home` | **پیاده‌شده** در `CatalogScreen` (فیلم‌ها) با تراشه‌های ژانر |
| 5 | `fr_serie` | فهرست سریال‌ها | `fr_serie` | **پیاده‌شده** در `CatalogScreen` (سریال‌ها) |
| 6 | `fr_sekans` | پخش سکانس‌های منتخب | `fr_sekans`, `item_secons` | با ردیف «ویژه‌های دلفان» و کالکشن‌ها پوشش داده شد؛ صفحه جداگانه ساخته نشد (داده سکانس واقعی موجود نیست) |
| 7 | `fr_favs` | فهرست علاقه‌مندی‌ها | `item_film_home` | **پیاده‌شده** در حساب کاربری و صفحه تنظیمات (ذخیره محلی روی دستگاه) |
| 8 | `activity_last_movie_view` | آخرین بازدیدها / ادامه تماشا | `activity_last_movie_view` | **پیاده‌شده** به‌صورت ردیف «ادامه تماشا» در خانه و بخش «آخرین بازدیدها» در حساب کاربری |
| 9 | `activity_detials_video` | جزئیات فیلم/سریال: عنوان، سال، ژانر، کشور، IMDb، زمان، وضعیت، داستان، اسپویل، بازیگران، نظرات، مرتبط، علاقه‌مندی، پخش، تیزر، دانلود | `activity_detials_video`، `ic_imdb.png`، آیکون‌های پخش/علاقه‌مندی | **پیاده‌شده** در `DetailsScreen` با چیدمان TV، دکمه‌های پخش/علاقه‌مندی/تیزر (تیزر با حالت در دسترس نبودن) |
| 10 | `activity_show_links` | انتخاب فصل/قسمت/سکانس و نمایش لینک‌های پخش و دانلود | `popup_show_playlist`, `item_video_playlist`, `item_player` | **پیاده‌شده** به‌صورت انتخاب فصل و لیست قسمت‌ها داخل `DetailsScreen`؛ دانلود واقعی و لینک‌های سرور وجود ندارد |
| 11 | `activity_video_player` | پخش ویدیو با ExoPlayer، صدا/زیرنویس، سرعت، نور/صدا، تمام‌صفحه | `custom_exo_controller_view`, `layout_audio`, `layout_subtitles` | **پیاده‌شده** در `PlayerScreen` با Media3، کنترل‌های TV، ±۱۰ ثانیه، انتخاب صدا/زیرنویس، کلیدهای Play/Pause؛ پخش فقط با ویدیوی نمونه آزمایشی |
| 12 | `activity_login` | ورود با شماره موبایل و رمز | `activity_login` | **پیاده‌شده** در `LoginScreen` با صفحه‌کلید روی‌صفحه و پیام صریح «سرور در دسترس نیست» |
| 13 | `activity_signup` | ثبت‌نام | `activity_signup` | دکمه ثبت‌نام در `LoginScreen` و `AccountScreen`؛ ارسال واقعی ممکن نیست و صریح اعلام می‌شود |
| 14 | `activity_forgetpass` | بازیابی رمز | `activity_forgetpass` | در `LoginScreen` فقط متن راهنما؛ نیازمند سرور |
| 15 | `activity_get_free_acc` | دریافت حساب/اشتراک رایگان یا آزمایشی | `activity_get_free_acc` | پیاده نشد (کاملاً وابسته به سرور و سیاست اشتراک) |
| 16 | `activity_account_list` | حساب کاربری، وضعیت اشتراک، خرید/تمدید، خروج | `activity_account_list`, `popup_buy_account` | **پیاده‌شده** در `AccountScreen` با وضعیت مهمان، علاقه‌مندی‌ها و تاریخچه محلی؛ خرید اشتراک و ورود واقعی غیرفعال و شفاف اعلام شده |
| 17 | `activity_tikets` | فهرست تیکت‌های پشتیبانی | `activity_tikets`, `item_tiket` | **جایگزین‌شده** با `SupportScreen` (اطلاعات پشتیبانی و اطلاعیه‌ها)؛ تیکت واقعی نیازمند سرور |
| 18 | `activity_send_tiket` | ارسال تیکت / درخواست فیلم | `activity_send_tiket`, `item_list_tikets` | در `SupportScreen` توضیح داده شد که فرم فعال نیست؛ برای جلوگیری از «موفقیت جعلی» فرم ساخته نشد |
| 19 | `activity_show_tiket` | مشاهده گفتگوی تیکت | `activity_show_tiket`, `item_list_tikets` | پیاده نشد (وابسته به سرور) |
| 20 | `activity_my_comments` | نظرات من | `activity_my_comments`, `item_comment` | پیاده نشد (نیازمند حساب و سرور) |
| 21 | `activity_filters` | جستجوی پیشرفته: نام، دسته، ژانر، کشور، IMDb، محتوا، ترتیب، سال، وضعیت | `activity_filters` | **جایگزین‌شده** با ژانرها + فیلتر ژانر در فهرست‌ها + جستجوی زنده؛ فیلتر پیشرفته کامل ساخته نشد |
| 22 | `activity_settings_genre_country` | فعال/غیرفعال کردن ژانر و کشور در صفحه اصلی | `activity_settings_genre_country`, `item_genre`, `item_country` | پیاده نشد؛ نسخه TV فقط ژانرهای موجود را فیلتر می‌کند |
| 23 | `activity_casts` | صفحه بازیگر (بیوگرافی و آثار) | `activity_casts` | فقط کارت‌های بازیگر در `DetailsScreen` (نمایشی) |
| 24 | `activity_casts_list` | فهرست بازیگران | `activity_casts_list`, `item_casts` | پیاده نشد؛ کارت‌های بازیگر در جزئیات موجود است |
| 25 | `activity_search_cast` | جستجوی بازیگر | `activity_search_cast` | **پوشش داده شد** با جستجوی زنده که نام بازیگر را نیز جستجو می‌کند |
| 26 | `activity_collection_list` | فهرست کالکشن‌ها | `activity_collection_list`, `item_collection_list` | **پیاده‌شده** در `CollectionsScreen` |
| 27 | `activity_show_collection_movies` | فیلم‌های یک کالکشن | `activity_show_collection_movies` | **پیاده‌شده** در `CollectionDetailScreen` |
| 28 | `activity_show_news` | اخبار و اطلاعیه‌ها | `activity_show_news`, `news_loading` | **پیاده‌شده** در بخش «اطلاعیه‌ها» در `SupportScreen` (دو اطلاعیه نمونه) |
| 29 | `activity_show_img` | نمایش تصویر تمام‌صفحه | `activity_show_img` | پیاده نشد (کاربردی در نسخه TV ندارد) |
| 30 | `activity_encode` | ورود کد/فعال‌سازی | `activity_encode` | پیاده نشد (وابسته به سرور) |
| 31 | `activity_off_filtershekan` | صفحه هشدار/راهنمای اتصال | `activity_off_filtershekan` | پیاده نشد؛ در نسخه TV اتصال به سرور وجود ندارد |
| 32 | `SelectedActivity` | Activity کمکی انتخاب/اشتراک‌گذاری | `activity_selected` | پیاده نشد |
| 33 | دیالوگ‌ها (`popup_show_msg`, `popup_yes_no`, `popup_buy_account`, `popup_show_genrelist`, `popup_show_filter_year`, `popup_show_listview`, `popup_show_msgweb`, `popup_show_msg_acc`, `popup_show_disconnect`) | پیام، تأیید، خرید، انتخاب ژانر/سال، لیست | Layoutهای `popup_*` | با پیام‌های درون‌صفحه‌ای Compose و پنل‌های انتخاب جایگزین شدند |

## صفحه‌های اضافه‌شده در بازسازی TV (بر پایه ساختار اصلی)

| صفحه | مسیر | هدف |
|---|---|---|
| خانه | `home` | بنر ویژه، ادامه تماشا، ردیف‌های محتوایی |
| فیلم‌ها | `movies` | شبکه پوستر با فیلتر ژانر |
| سریال‌ها | `series` | شبکه پوستر با فیلتر ژانر |
| ژانرها | `genres` | شبکه ژانرها → فهرست فیلترشده |
| مجموعه‌ها | `collections` | کارت‌های کالکشن → فهرست عنوان‌ها |
| جستجو | `search` | صفحه‌کلید فارسی روی‌صفحه + نتایج زنده + تاریخچه جستجو |
| جزئیات | `details/{id}` | فیلم یا سریال، فصل/قسمت، بازیگران، مرتبط |
| پخش‌کننده | `player/{id}?episodeId=` | Media3، کنترل‌های TV، صدا/زیرنویس |
| حساب کاربری | `account` | وضعیت مهمان، علاقه‌مندی‌ها، تاریخچه تماشا |
| ورود | `login` | فرم ورود/ثبت‌نام + پیام عدم دسترسی سرور |
| تنظیمات | `settings` | اندازه زیرنویس، پخش خودکار، پاک‌سازی داده محلی، زبان، درباره دلفان |
| پشتیبانی | `support` | راه‌های ارتباطی، اطلاعیه‌ها، راهنمای کنترل از راه دور |
