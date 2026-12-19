package com.delfan.tv.common

import com.delfan.tv.domain.model.MediaItem
import com.delfan.tv.domain.repository.UiLanguage

/**
 * Selects the plot/overview text for the active interface language.
 *
 * English UI never shows Persian text from the Delfan API. It uses the TVDB
 * English overview first, then a non-Persian fallback, then an empty string so
 * the screen shows its own English empty-state message.
 * Persian UI keeps the existing Delfan description behavior.
 */
object OverviewSelection {

    private val persianScript = Regex("[\\u0600-\\u06FF]")

    fun containsPersian(text: String?): Boolean =
        !text.isNullOrBlank() && persianScript.containsMatchIn(text)

    /** First non-blank candidate that is not Persian text. */
    fun englishOrBlank(vararg candidates: String?): String =
        candidates.asSequence()
            .mapNotNull { it?.trim() }
            .firstOrNull { it.isNotEmpty() && !containsPersian(it) }
            .orEmpty()

    fun forLanguage(item: MediaItem, language: UiLanguage): String =
        forLanguage(item.description, item.tvdbOverview, language)

    fun forLanguage(description: String, tvdbOverview: String?, language: UiLanguage): String =
        when (language) {
            UiLanguage.ENGLISH -> englishOrBlank(tvdbOverview, description)
            UiLanguage.PERSIAN -> description.ifBlank { tvdbOverview.orEmpty() }
        }

    fun episodeDescription(
        delfanDescription: String,
        tvdbOverview: String?,
        language: UiLanguage,
    ): String = when (language) {
        UiLanguage.ENGLISH -> englishOrBlank(tvdbOverview, delfanDescription)
        UiLanguage.PERSIAN -> delfanDescription.ifBlank { tvdbOverview.orEmpty() }
    }
}
