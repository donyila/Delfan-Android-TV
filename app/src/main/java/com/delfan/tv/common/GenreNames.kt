package com.delfan.tv.common

import com.delfan.tv.domain.model.Genre
import com.delfan.tv.domain.repository.UiLanguage

/**
 * Central Persian <-> English genre translations used by the catalog UI.
 *
 * Genre ids never change: filtering and catalogue logic keep using the original
 * genre id while only the displayed name follows the interface language.
 */
object GenreNames {
    val persianToEnglish: Map<String, String> = mapOf(
        "اکشن" to "Action",
        "ماجراجویی" to "Adventure",
        "ماجرا" to "Adventure",
        "اکشن و ماجراجویی" to "Action & Adventure",
        "انیمیشن" to "Animation",
        "پویانمایی" to "Animation",
        "انیمه" to "Anime",
        "بیوگرافی" to "Biography",
        "زندگی نامه" to "Biography",
        "زندگی‌نامه" to "Biography",
        "کودک" to "Kids",
        "کودکان" to "Kids",
        "کودک و نوجوان" to "Kids",
        "خانوادگی" to "Family",
        "خانواده" to "Family",
        "کمدی" to "Comedy",
        "جنایی" to "Crime",
        "جرم و جنایت" to "Crime",
        "مستند" to "Documentary",
        "درام" to "Drama",
        "فانتزی" to "Fantasy",
        "خیال پردازی" to "Fantasy",
        "تاریخی" to "History",
        "تاریخ" to "History",
        "ترسناک" to "Horror",
        "وحشت" to "Horror",
        "موزیکال" to "Music",
        "موزیک" to "Music",
        "معمایی" to "Mystery",
        "رازآلود" to "Mystery",
        "عاشقانه" to "Romance",
        "علمی تخیلی" to "Science Fiction",
        "علمی-تخیلی" to "Science Fiction",
        "علمی‌تخیلی" to "Science Fiction",
        "هیجان‌انگیز" to "Thriller",
        "هیجان انگیز" to "Thriller",
        "جنگی" to "War",
        "وسترن" to "Western",
        "ورزشی" to "Sport",
        "ورزش" to "Sport",
        "کوتاه" to "Short",
        "واقع‌نما" to "Reality",
        "واقع نما" to "Reality",
        "تلویزیونی" to "TV Movie",
        "خبری" to "News",
        "گفتگو" to "Talk Show",
        "گفتگو محور" to "Talk Show",
        "تاک شو" to "Talk Show",
        "مسابقه" to "Game Show",
        "مسابقه‌ای" to "Game Show",
        "آشپزی" to "Food",
        "غذا" to "Food",
        "سفر" to "Travel",
        "گردشگری" to "Travel",
        "سبک زندگی" to "Lifestyle",
        "ماورایی" to "Supernatural",
        "برنامه متنوع" to "Variety",
        "ورایتی" to "Variety",
        "سوپ اپرا" to "Soap",
        "مخصوص تعطیلات" to "Holiday",
        "علاقه خاص" to "Special Interest",
        "درام تاریخی" to "History",
    )

    private val englishToPersian: Map<String, String> = buildMap {
        persianToEnglish.forEach { (persian, english) ->
            putIfAbsent(normalizeKey(english).lowercase(), persian)
        }
    }

    private fun normalizeKey(value: String): String =
        value.trim()
            .replace('ي', 'ی')
            .replace('ك', 'ک')
            .replace('\u200c', ' ')
            .replace(Regex("\\s+"), " ")

    /**
     * Returns the display name for a genre in [language]. Unknown Persian text
     * in English UI becomes a safe generic label instead of leaking Persian;
     * unknown non-Persian text is kept as-is.
     */
    fun localize(raw: String, language: UiLanguage): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return ""
        val key = normalizeKey(trimmed)
        return when (language) {
            UiLanguage.ENGLISH -> {
                persianToEnglish[key]
                    ?: persianToEnglish[trimmed]
                    ?: if (OverviewSelection.containsPersian(trimmed)) "Other" else trimmed
            }
            UiLanguage.PERSIAN -> {
                // Keep Persian Delfan names as-is; translate English TVDB names.
                englishToPersian[key.lowercase()] ?: trimmed
            }
        }
    }
}

fun localizeGenreName(name: String, language: UiLanguage): String =
    GenreNames.localize(name, language)

fun displayGenreName(genre: Genre, appLocale: UiLanguage): String {
    // Only the displayed title changes. The genre id and filtering logic stay untouched.
    return GenreNames.localize(genre.title, appLocale)
}

fun displayGenreName(genre: Genre, appLocale: AppLocale): String =
    displayGenreName(genre, appLocale.current)

fun displayGenreName(genre: Genre): String =
    displayGenreName(genre, AppLocale.current)

fun Genre.displayName(appLocale: UiLanguage = AppLocale.current): String =
    displayGenreName(this, appLocale)
