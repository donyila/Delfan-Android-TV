package com.delfan.tv.common

import com.delfan.tv.domain.repository.UiLanguage

enum class MediaAvailabilityFeature { DUBBED, SUBTITLED }

/** Exact indicator labels for the Details header in both interface languages. */
fun mediaAvailabilityLabel(
    feature: MediaAvailabilityFeature,
    language: UiLanguage = AppLocale.current,
): String = when (feature) {
    MediaAvailabilityFeature.DUBBED ->
        if (language == UiLanguage.ENGLISH) "Dubbed" else "دوبله"
    MediaAvailabilityFeature.SUBTITLED ->
        if (language == UiLanguage.ENGLISH) "Subtitled" else "زیرنویس"
}
