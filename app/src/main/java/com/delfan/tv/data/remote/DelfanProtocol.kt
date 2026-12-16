package com.delfan.tv.data.remote

import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.Random
import java.util.TimeZone

/**
 * Protocol constants and pure helpers extracted from the original APK.
 * The application key is stored in fragments like the original binary and is
 * never written to logs or included in reports.
 */
object DelfanProtocol {
    // Decompiled fragments: "pwep5d4s" + "doe0ews" + "osa7d563d"
    private val appKey: String = "pwep5d4s" + "doe0ews" + "osa7d563d"

    const val BOOTSTRAP_PATH = "/app-plus/users.php"
    const val FALLBACK_CONFIG_URL = "https://raw.githubusercontent.com/fj2016/delfa/main/list"

    const val FILE_USERS = "users.php"
    const val FILE_VIDEOS = "vp1.php"
    const val FILE_FAVS = "favs.php"
    const val FILE_TICKETS = "tiket.php"
    const val FILE_MESSAGES = "msgs.php"
    const val FILE_NO_CONNECTION = "noconnection.php"

    const val APP_NAME = "Delfan"
    const val APP_VERSION = "1"
    const val VERSION_SP = "ورژن 1 مود توسط unknown اپکلاب"
    const val TV_YES = "Yes"
    const val CHALLENGE_CONSTANT = 101
    const val PERSIAN_LANGUAGE = "fa"

    private const val BODY_SALT_1 = "fdaa94a151e2c5d4"
    private const val BODY_SALT_2 = "74a290e8"
    private const val BODY_SALT_3 = "y87mdjsodon"
    private const val BODY_SALT_4 = "c215sfxd545fgs"
    private const val BODY_TAIL = "cotation"

    fun bootstrapUrl(bootstrapBaseUrl: String): String {
        val base = bootstrapBaseUrl.trim().trimEnd('/')
        return "$base$BOOTSTRAP_PATH?key=$appKey&action=login"
    }

    fun defaultBootstrapUrl(override: String?): String =
        override?.trim()?.takeIf { it.startsWith("http://") || it.startsWith("https://") }
            ?: "http://googfilmazappfordownfilmmedis.xyz$BOOTSTRAP_PATH"

    /**
     * protocol + dtile + sim + chart is used only when forse is "TT" or "TF".
     * Otherwise the bootstrap host itself is the API base.
     */
    fun buildBaseUrl(
        protocol: String,
        dtile: String,
        sim: String,
        chart: String,
        forse: String,
        bootstrapBaseUrl: String,
    ): String {
        val combined = (protocol + dtile + sim + chart).trim()
        return if ((forse == "TT" || forse == "TF") && combined.isNotEmpty()) {
            combined.trimEnd('/')
        } else {
            bootstrapBaseUrl.trim().trimEnd('/')
        }
    }

    fun apiUrl(baseUrl: String, file: String, action: String, page: Int? = null): String {
        val base = baseUrl.trim().trimEnd('/')
        val paging = if (page != null) "&pageno=$page" else ""
        return "$base/app-plus/$file?key=$appKey&action=$action$paging"
    }

    fun md5(value: String): String {
        val digest = MessageDigest.getInstance("MD5").digest(value.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    fun computeAn(q1: Int, q2: Int): String = md5((q1 + q2 + CHALLENGE_CONSTANT).toString())

    fun formatDate(date: Date): String {
        val format = SimpleDateFormat("EEE MMM dd HH:mm:ss zzz yyyy", Locale.US)
        format.timeZone = TimeZone.getDefault()
        return format.format(date)
    }

    fun signBody(
        auth: String,
        random: Int = Random().nextInt(500),
        date: Date = Date(),
    ): String = signBody(auth, random, formatDate(date))

    fun signBody(auth: String, random: Int, dateString: String): String {
        return md5(random.toString() + BODY_TAIL) +
            auth +
            BODY_SALT_1 +
            BODY_SALT_2 +
            auth +
            BODY_SALT_3 +
            BODY_SALT_4 +
            md5(dateString + BODY_TAIL)
    }

    /** Fallback list is plain text containing one base URL. */
    fun parseFallbackBase(body: String): String? {
        val candidate = body.trim().lineSequence().firstOrNull()?.trim().orEmpty()
        if (candidate.isEmpty()) return null
        if (!candidate.startsWith("http://") && !candidate.startsWith("https://")) return null
        if (candidate.length > 300) return null
        return candidate.trimEnd('/')
    }
}
