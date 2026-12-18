package com.delfan.tv.common

import com.delfan.tv.domain.model.Genre
import com.delfan.tv.domain.repository.UiLanguage

/** Central Persian-to-English genre translations used by the catalog UI. */
object GenreNames {
    val persianToEnglish: Map<String, String> = mapOf(
        "اکشن" to "Action",
        "ماجراجویی" to "Adventure",
        "انیمیشن" to "Animation",
        "کمدی" to "Comedy",
        "جنایی" to "Crime",
        "مستند" to "Documentary",
        "درام" to "Drama",
        "خانوادگی" to "Family",
        "فانتزی" to "Fantasy",
        "تاریخی" to "History",
        "ترسناک" to "Horror",
        "موزیکال" to "Music",
        "معمایی" to "Mystery",
        "عاشقانه" to "Romance",
        "علمی تخیلی" to "Science Fiction",
        "علمی-تخیلی" to "Science Fiction",
        "هیجان‌انگیز" to "Thriller",
        "هیجان انگیز" to "Thriller",
        "جنگی" to "War",
        "وسترن" to "Western",
        "ورزشی" to "Sport",
        "بیوگرافی" to "Biography",
        "زندگی نامه" to "Biography",
        "کوتاه" to "Short",
        "واقع‌نما" to "Reality",
        "تلویزیونی" to "TV Movie",
        "کودک و نوجوان" to "Kids",
        "کودک" to "Kids",
        "موزیک" to "Music",
        "ماجرا" to "Adventure",
        "تاریخ" to "History",
    )
}

fun displayGenreName(genre: Genre, appLocale: UiLanguage): String {
    return if (appLocale == UiLanguage.ENGLISH) {
        GenreNames.persianToEnglish[genre.title.trim()] ?: genre.title
    } else {
        genre.title
    }
}

fun displayGenreName(genre: Genre, appLocale: AppLocale): String =
    displayGenreName(genre, appLocale.current)

fun displayGenreName(genre: Genre): String =
    displayGenreName(genre, AppLocale.current)

fun Genre.displayName(appLocale: UiLanguage = AppLocale.current): String =
    displayGenreName(this, appLocale)
