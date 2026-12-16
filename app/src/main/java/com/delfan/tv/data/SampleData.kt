package com.delfan.tv.data

import com.delfan.tv.domain.model.CastMember
import com.delfan.tv.domain.model.Collection
import com.delfan.tv.domain.model.ContentRow
import com.delfan.tv.domain.model.Episode
import com.delfan.tv.domain.model.Genre
import com.delfan.tv.domain.model.HomeContent
import com.delfan.tv.domain.model.MediaItem
import com.delfan.tv.domain.model.MediaType
import com.delfan.tv.domain.model.NewsItem
import com.delfan.tv.domain.model.Season

/**
 * DEMONSTRATION DATA ONLY.
 *
 * None of these titles, people or descriptions come from the Delfan server.
 * They exist so every screen looks complete offline. The structure follows the
 * JSON keys discovered in the original APK so a real API can replace this file.
 */
object SampleData {

    val genres: List<Genre> = listOf(
        Genre("action", "اکشن"),
        Genre("drama", "درام"),
        Genre("comedy", "کمدی"),
        Genre("scifi", "علمی-تخیلی"),
        Genre("thriller", "جنایی"),
        Genre("family", "خانوادگی"),
        Genre("animation", "انیمیشن"),
        Genre("romance", "عاشقانه"),
        Genre("horror", "ترسناک"),
        Genre("documentary", "مستند"),
    )

    val cast: List<CastMember> = listOf(
        CastMember("c1", "آرش نیک‌نام", "بازیگر"),
        CastMember("c2", "مهسا رهنما", "بازیگر"),
        CastMember("c3", "کاوه امیری", "بازیگر"),
        CastMember("c4", "نگار سرمدی", "بازیگر"),
        CastMember("c5", "بهرام کیانی", "بازیگر"),
        CastMember("c6", "رویا فرهمند", "بازیگر"),
        CastMember("c7", "سینا آذری", "کارگردان"),
        CastMember("c8", "لیلا مقدم", "نویسنده"),
        CastMember("c9", "پویا رستگار", "بازیگر"),
        CastMember("c10", "شیرین امانی", "بازیگر"),
    )

    private fun movie(
        id: String,
        title: String,
        original: String,
        year: Int,
        imdb: Double,
        duration: Int,
        genreIds: List<String>,
        countries: List<String>,
        description: String,
        cast: List<String>,
        accent: Int,
        featured: Boolean = false,
        collectionIds: List<String> = emptyList(),
        status: String? = "منتشر شده",
    ) = MediaItem(
        id = id,
        title = title,
        originalTitle = original,
        type = MediaType.MOVIE,
        year = year,
        imdb = imdb,
        genres = genreIds,
        countries = countries,
        durationMinutes = duration,
        description = description,
        cast = cast,
        status = status,
        featured = featured,
        accentIndex = accent,
        collectionIds = collectionIds,
    )

    private fun episodes(prefix: String, count: Int, season: Int, start: Int = 1): List<Episode> =
        (start until start + count).map { n ->
            Episode(
                id = "$prefix-s$season-e$n",
                number = n,
                title = "قسمت $n",
                description = "توضیح نمونه برای قسمت $n از فصل $season. این متن برای نمایش چیدمان صفحه جزئیات سریال است.",
                durationMinutes = 38 + (n % 4) * 4,
            )
        }

    private fun series(
        id: String,
        title: String,
        original: String,
        year: Int,
        imdb: Double,
        genreIds: List<String>,
        countries: List<String>,
        description: String,
        cast: List<String>,
        accent: Int,
        seasons: Int,
        featured: Boolean = false,
        collectionIds: List<String> = emptyList(),
    ) = MediaItem(
        id = id,
        title = title,
        originalTitle = original,
        type = MediaType.SERIES,
        year = year,
        imdb = imdb,
        genres = genreIds,
        countries = countries,
        description = description,
        cast = cast,
        seasons = (1..seasons).map { s ->
            Season(
                number = s,
                title = "فصل $s",
                episodes = episodes(id, count = if (s == 1) 6 else 4, season = s),
            )
        },
        status = if (seasons > 1) "در حال پخش" else "پایان یافته",
        featured = featured,
        accentIndex = accent,
        collectionIds = collectionIds,
    )

    val movies: List<MediaItem> = listOf(
        movie(
            "m1", "شب‌های تهران", "Tehran Nights", 2024, 8.4, 118,
            listOf("drama", "thriller"), listOf("ایران"),
            "یک راننده شب‌کار در تهران با یک مسافر مرموز روبه‌رو می‌شود و در طول یک شب، رازهای پنهان شهر برایش آشکار می‌شود. این خلاصه نمونه است.",
            listOf("c1", "c2", "c3"), 0, featured = true,
            collectionIds = listOf("col-featured", "col-night"),
        ),
        movie(
            "m2", "در جستجوی نور", "Chasing Light", 2023, 7.9, 104,
            listOf("drama", "family"), listOf("ایران", "ترکیه"),
            "دختری نوجوان برای نجات روستای خود در برابر خشکسالی دست به کاری بزرگ می‌زند. این خلاصه نمونه است.",
            listOf("c4", "c5", "c6"), 1, featured = true,
            collectionIds = listOf("col-featured"),
        ),
        movie(
            "m3", "کوچه‌های باران", "Rainy Alleys", 2022, 8.1, 110,
            listOf("romance", "drama"), listOf("ایران"),
            "دو همسایه قدیمی پس از سال‌ها در یک شب بارانی دوباره همدیگر را پیدا می‌کنند. این خلاصه نمونه است.",
            listOf("c2", "c3"), 2,
            collectionIds = listOf("col-night"),
        ),
        movie(
            "m4", "سفر ستاره‌ای", "Stellar Journey", 2024, 7.6, 132,
            listOf("scifi", "action"), listOf("آمریکا"),
            "خدمه یک ایستگاه تحقیقاتی در لبه منظومه با سیگنالی ناشناخته روبه‌رو می‌شوند. این خلاصه نمونه است.",
            listOf("c1", "c9", "c10"), 3, featured = true,
            collectionIds = listOf("col-featured"),
        ),
        movie(
            "m5", "خنده‌های ناگهانی", "Sudden Laughs", 2023, 7.2, 96,
            listOf("comedy", "family"), listOf("ایران"),
            "یک خانواده پرجمعیت برای یک جشن ساده دچار ماجراهای خنده‌دار می‌شود. این خلاصه نمونه است.",
            listOf("c5", "c6"), 4,
        ),
        movie(
            "m6", "سایه‌های مه", "Shadows in the Fog", 2021, 7.8, 107,
            listOf("horror", "thriller"), listOf("انگلیس"),
            "گروهی پژوهشگر در عمارتی دورافتاده گرفتار مه غلیظ و رازهای آن می‌شوند. این خلاصه نمونه است.",
            listOf("c3", "c10"), 5,
            collectionIds = listOf("col-night"),
        ),
        movie(
            "m7", "آخرین قطار پاییز", "Last Autumn Train", 2020, 8.0, 115,
            listOf("drama", "romance"), listOf("ایران"),
            "معلم بازنشسته‌ای در آخرین سفر خود با هم‌سفر تازه‌ای آشنا می‌شود. این خلاصه نمونه است.",
            listOf("c1", "c4"), 6,
        ),
        movie(
            "m8", "مأموریت کوهستان", "Mountain Mission", 2024, 7.4, 121,
            listOf("action", "thriller"), listOf("ایران"),
            "تیم امداد کوهستان برای نجات کوهنوردان گرفتار در بهمن وارد عمل می‌شود. این خلاصه نمونه است.",
            listOf("c9", "c5"), 7,
        ),
        movie(
            "m9", "راز باغ ایرانی", "Secret of the Persian Garden", 2019, 7.7, 100,
            listOf("family", "animation"), listOf("ایران"),
            "سه کودک در باغ پدربزرگ به درختی سخنگو برمی‌خورند. این خلاصه نمونه است.",
            listOf("c6", "c9"), 8,
            collectionIds = listOf("col-family"),
        ),
        movie(
            "m10", "پرواز عقاب‌ها", "Flight of Eagles", 2022, 7.5, 126,
            listOf("action", "drama"), listOf("ایران", "آمریکا"),
            "خلبانی بازنشسته برای یک مأموریت نجات دوباره به آسمان بازمی‌گردد. این خلاصه نمونه است.",
            listOf("c1", "c9"), 9,
        ),
        movie(
            "m11", "زندگی در قاب", "Life in Frame", 2023, 7.3, 92,
            listOf("documentary"), listOf("ایران"),
            "مستندی نمونه درباره عکاسان خیابانی و نگاه آن‌ها به شهر. این خلاصه نمونه است.",
            listOf("c8"), 10,
        ),
        movie(
            "m12", "ستاره دنباله‌دار", "Comet Girl", 2024, 7.1, 99,
            listOf("animation", "family", "scifi"), listOf("ژاپن"),
            "دختری با یک ستاره کوچک دوست می‌شود و به سفری خیالی می‌رود. این خلاصه نمونه است.",
            listOf("c4", "c6"), 11,
            collectionIds = listOf("col-family"),
        ),
    )

    val series: List<MediaItem> = listOf(
        series(
            "s1", "سایه‌های شهر", "City Shadows", 2024, 8.6,
            listOf("thriller", "drama"), listOf("ایران"),
            "کارآگاهی جوان پرونده‌های حل‌نشده پایتخت را با روش‌های تازه بررسی می‌کند. این خلاصه نمونه است.",
            listOf("c1", "c2", "c3"), 2, seasons = 2, featured = true,
            collectionIds = listOf("col-series", "col-night"),
        ),
        series(
            "s2", "خانواده آذری", "Azari Family", 2023, 8.0,
            listOf("comedy", "family"), listOf("ایران"),
            "ماجراهای روزمره یک خانواده بزرگ و پرانرژی در شمال شهر. این خلاصه نمونه است.",
            listOf("c5", "c6", "c9"), 4, seasons = 2,
            collectionIds = listOf("col-series"),
        ),
        series(
            "s3", "مرز ناشناخته", "Unknown Frontier", 2024, 8.3,
            listOf("scifi", "thriller"), listOf("آمریکا"),
            "نخستین گروه کاوشگران به سیاره‌ای تازه می‌رسند و با معمای آن روبه‌رو می‌شوند. این خلاصه نمونه است.",
            listOf("c9", "c10"), 3, seasons = 1, featured = true,
            collectionIds = listOf("col-series"),
        ),
        series(
            "s4", "مدرسه کوچک ما", "Our Little School", 2022, 7.8,
            listOf("family", "drama"), listOf("ایران"),
            "دانش‌آموزان و معلمان یک مدرسه روستایی برای برگزاری جشن سالانه تلاش می‌کنند. این خلاصه نمونه است.",
            listOf("c4", "c5"), 6, seasons = 1,
            collectionIds = listOf("col-series", "col-family"),
        ),
        series(
            "s5", "سفر در زمان", "Wander Through Time", 2023, 7.9,
            listOf("scifi", "action"), listOf("انگلیس"),
            "سه دوست با دستگاهی عجیب در دوران‌های مختلف تاریخی گم می‌شوند. این خلاصه نمونه است.",
            listOf("c1", "c10"), 1, seasons = 2,
            collectionIds = listOf("col-series"),
        ),
        series(
            "s6", "آشپزخانه شب", "Night Kitchen", 2024, 7.6,
            listOf("comedy", "romance"), listOf("ترکیه"),
            "سرآشپزی جوان رستوران کوچک خود را در برابر رقیبی بزرگ حفظ می‌کند. این خلاصه نمونه است.",
            listOf("c2", "c3", "c6"), 7, seasons = 1,
        ),
    )

    val collections: List<Collection> = listOf(
        Collection("col-featured", "ویژه‌های دلفان", "منتخب سردبیر از فیلم‌های برتر نمونه.", listOf("m1", "m2", "m4")),
        Collection("col-night", "شب‌های سینمایی", "فیلم‌های معمایی و پرکشش برای شب‌های طولانی.", listOf("m1", "m3", "m6", "s1")),
        Collection("col-series", "سریال‌های محبوب", "سریال‌های نمونه با بیشترین بازدید.", listOf("s1", "s2", "s3", "s4", "s5")),
        Collection("col-family", "انیمیشن‌های خانوادگی", "محتوای نمونه مناسب تماشای خانوادگی.", listOf("m9", "m12", "s4")),
    )

    val news: List<NewsItem> = listOf(
        NewsItem("n1", "نسخه آزمایشی دلفان برای تلویزیون", "این نسخه یک بازسازی مستقل است و با داده‌های نمونه کار می‌کند. اتصال به سرور دلفان در این نسخه فعال نیست.", "امروز"),
        NewsItem("n2", "راهنمای کنترل از راه دور", "با کلیدهای جهت‌دار حرکت کنید، با OK انتخاب کنید و با Back به صفحه قبل برگردید.", "دیروز"),
    )

    private fun byId(id: String): MediaItem? = (movies + series).firstOrNull { it.id == id }

    private fun items(ids: List<String>): List<MediaItem> = ids.mapNotNull(::byId)

    val home: HomeContent = HomeContent(
        hero = movies.filter { it.featured } + series.filter { it.featured },
        rows = listOf(
            ContentRow("new-movies", "فیلم‌های سینمایی تازه", movies.sortedByDescending { it.year }.take(8)),
            ContentRow("popular-movies", "فیلم‌های محبوب", movies.sortedByDescending { it.imdb ?: 0.0 }.take(8)),
            ContentRow("updated-series", "سریال‌های بروز شده", series.take(6)),
            ContentRow("popular-series", "سریال‌های محبوب", series.sortedByDescending { it.imdb ?: 0.0 }.take(6)),
            ContentRow(
                "nostalgia",
                "فیلم و سریال نوستالژی",
                (movies + series).sortedBy { it.year }.take(8),
            ),
            ContentRow("collections-row", "کالکشن‌ها", items(collections.flatMap { it.itemIds }).distinct().take(8)),
        ),
    )
}
