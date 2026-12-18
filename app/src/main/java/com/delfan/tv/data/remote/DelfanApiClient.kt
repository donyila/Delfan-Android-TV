package com.delfan.tv.data.remote

import android.content.Context
import android.provider.Settings
import com.delfan.tv.domain.repository.SettingsRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.FormBody
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException

/**
 * HTTP client for the original Delfan endpoints.
 * All API calls are serialized because every response rotates q1/q2 and the
 * next `an` value depends on the previous response.
 */
class DelfanApiClient(
    context: Context,
    private val http: OkHttpClient,
    private val provider: BootstrapConfigProvider,
    private val sessionStore: SecureSessionStore,
    private val settings: SettingsRepository,
) {
    private val deviceId: String =
        runCatching { Settings.Secure.getString(context.contentResolver, Settings.Secure.ANDROID_ID) }
            .getOrNull().orEmpty().ifBlank { "android-tv" }

    private val mutex = Mutex()

    private data class Session(
        val baseUrl: String,
        val auth: String,
        val body: String,
        val q1: Int,
        val q2: Int,
        val txSize: Int,
        val nightMode: String,
    )

    private var session: Session? = null

    private fun credentialsAllowed(baseUrl: String): Boolean =
        baseUrl.startsWith("https://", ignoreCase = true) || settings.insecureLoginAllowed.value

    private suspend fun bootstrapLocked(): Session {
        val stored = sessionStore.load()
        val allow = settings.insecureLoginAllowed.value || provider.primaryEndpointIsHttps()
        val userName = if (stored != null && allow) stored.userName else ""
        val token = if (stored != null && allow) stored.token else ""
        val config = provider.fetch(deviceId, userName, token)
        val dto = config.dto
        val body = DelfanProtocol.signBody(dto.auth)
        val fresh = Session(
            baseUrl = config.baseUrl,
            auth = dto.auth,
            body = body,
            q1 = dto.q1,
            q2 = dto.q2,
            txSize = dto.txSize,
            nightMode = dto.nightMode,
        ).also { session = it }
        // The original app enters through fr_vitrin. The live server rejects
        // other actions with "2 - خطا در شناسایی ارتباط" until vitrin returns
        // the first API challenge pair, so prime it here for every entry point.
        val primingUrl = DelfanProtocol.apiUrl(fresh.baseUrl, DelfanProtocol.FILE_VIDEOS, "vitrin")
        val primingRaw = postForm(primingUrl, commonFields(fresh))
        val primingObj = parseObjectOrThrow(primingRaw)
        updateChallengeLocked(primingObj)
        if (primingObj.optString("state_all") == "F") {
            val msg = primingObj.optString("msg").ifBlank { primingObj.optString("message") }
            throw DelfanApiException.Server(msg)
        }
        return session ?: fresh
    }

    private suspend fun ensureSessionLocked(): Session = session ?: bootstrapLocked()

    private fun commonFields(s: Session): MutableList<Pair<String, String>> {
        val attach = credentialsAllowed(s.baseUrl)
        val stored = sessionStore.load()
        return mutableListOf(
            "user_name" to if (attach) stored?.userName.orEmpty() else "",
            "token" to if (attach) stored?.token.orEmpty() else "",
            "body" to s.body,
            "an" to DelfanProtocol.computeAn(s.q1, s.q2),
            "langueg" to if (settings.showEnglishTitles.value) "EN" else DelfanProtocol.PERSIAN_LANGUAGE,
            "u_s" to s.nightMode,
            "s_n" to s.txSize.toString(),
            "apname" to DelfanProtocol.APP_NAME,
        )
    }

    private fun postForm(url: String, fields: List<Pair<String, String>>): String {
        val body = FormBody.Builder().apply {
            fields.forEach { (k, v) -> add(k, v) }
        }.build()
        val request = Request.Builder()
            .url(url)
            .header("Accept", "application/json")
            .header("Accept-Language", "fa")
            .post(body)
            .build()
        val response = try {
            http.newCall(request).execute()
        } catch (e: IOException) {
            throw DelfanApiException.Network(cause = e)
        }
        response.use {
            val raw = it.body?.bytes()?.toString(Charsets.UTF_8).orEmpty()
            if (!it.isSuccessful) throw DelfanApiException.Http(it.code)
            return raw
        }
    }

    private fun isCommunicationError(obj: JSONObject): Boolean {
        if (obj.optString("state_all") != "F") return false
        val msg = obj.optString("msg").ifBlank { obj.optString("message") }
        return msg.contains("شناسایی ارتباط") || msg.startsWith("1 -")
    }

    private fun updateChallengeLocked(obj: JSONObject) {
        val current = session ?: return
        val q1 = obj.optString("q1").toIntOrNull() ?: current.q1
        val q2 = obj.optString("q2").toIntOrNull() ?: current.q2
        val tx = obj.optString("tx_size").toIntOrNull()
        session = current.copy(q1 = q1, q2 = q2, txSize = tx ?: current.txSize)
    }

    private fun runApiLocked(
        file: String,
        action: String,
        params: List<Pair<String, String>>,
        page: Int?,
    ): String {
        val s = session ?: throw DelfanApiException.Parse()
        val url = DelfanProtocol.apiUrl(s.baseUrl, file, action, page)
        return postForm(url, commonFields(s) + params)
    }

    /** Executes a signed API request and returns a JSON object, retrying once on challenge rotation failure. */
    suspend fun postApi(
        file: String,
        action: String,
        params: List<Pair<String, String>> = emptyList(),
        page: Int? = null,
    ): JSONObject = mutex.withLock {
        ensureSessionLocked()
        var raw = runApiLocked(file, action, params, page)
        var obj = parseObjectOrThrow(raw)
        if (isCommunicationError(obj)) {
            // q1/q2 or the signed body became stale: re-run only the documented bootstrap flow.
            bootstrapLocked()
            raw = runApiLocked(file, action, params, page)
            obj = parseObjectOrThrow(raw)
        }
        updateChallengeLocked(obj)
        if (obj.optString("state_all") == "F") {
            val msg = obj.optString("msg").ifBlank { obj.optString("message") }
            throw DelfanApiException.Server(msg)
        }
        obj
    }

    /** For endpoints that return a top-level JSON array (for example favorites list). */
    suspend fun postApiRaw(
        file: String,
        action: String,
        params: List<Pair<String, String>> = emptyList(),
        page: Int? = null,
    ): String = mutex.withLock {
        ensureSessionLocked()
        var raw = runApiLocked(file, action, params, page)
        val obj = runCatching { JSONObject(raw) }.getOrNull()
        if (obj != null && isCommunicationError(obj)) {
            bootstrapLocked()
            raw = runApiLocked(file, action, params, page)
        }
        val root = runCatching { JSONObject(raw) }.getOrNull()
        if (root != null) {
            updateChallengeLocked(root)
            if (root.optString("state_all") == "F") {
                throw DelfanApiException.Server(root.optString("msg").ifBlank { root.optString("message") })
            }
        }
        raw
    }

    private fun parseObjectOrThrow(raw: String): JSONObject {
        if (raw.isBlank()) throw DelfanApiException.Parse()
        return try {
            JSONObject(raw)
        } catch (e: Exception) {
            throw DelfanApiException.Parse()
        }
    }

    fun parseArray(raw: String): JSONArray = try {
        JSONArray(raw)
    } catch (e: Exception) {
        throw DelfanApiException.Parse()
    }

    // ---- Unauthenticated users.php flows (login/register do not use an/body) ----

    private suspend fun usersPostLocked(action: String, fields: List<Pair<String, String>>): String {
        val s = ensureSessionLocked()
        val url = DelfanProtocol.apiUrl(s.baseUrl, DelfanProtocol.FILE_USERS, action)
        return postForm(url, fields)
    }

    suspend fun login(userName: String, password: String): String = mutex.withLock {
        withContext(Dispatchers.IO) {
            usersPostLocked(
                "login",
                listOf(
                    "user_name" to userName,
                    "pass" to password,
                    "android_id" to deviceId,
                    "app_verion" to DelfanProtocol.APP_VERSION,
                    "apname" to DelfanProtocol.APP_NAME,
                    "is_tv" to DelfanProtocol.TV_YES,
                )
            )
        }
    }

    suspend fun register(userName: String, password: String): String = mutex.withLock {
        withContext(Dispatchers.IO) {
            usersPostLocked(
                "new",
                listOf(
                    "name" to userName,
                    "user_name" to userName,
                    "pass" to password,
                    "apname" to DelfanProtocol.APP_NAME,
                    "is_tv" to DelfanProtocol.TV_YES,
                )
            )
        }
    }

    suspend fun refreshAccount(userName: String, token: String): String = mutex.withLock {
        withContext(Dispatchers.IO) {
            usersPostLocked(
                "refresh_acc",
                listOf("user_name" to userName, "token" to token)
            )
        }
    }

    suspend fun reGetUserInfo(userName: String, token: String): String = mutex.withLock {
        withContext(Dispatchers.IO) {
            usersPostLocked(
                "ReGetUserInfo",
                listOf("user_name" to userName, "token" to token, "apname" to DelfanProtocol.APP_NAME)
            )
        }
    }

    suspend fun accountPrice(userId: String, userName: String, token: String): String = mutex.withLock {
        withContext(Dispatchers.IO) {
            val s = ensureSessionLocked()
            val url = DelfanProtocol.apiUrl(s.baseUrl, DelfanProtocol.FILE_MESSAGES, "accountprice")
            postForm(
                url,
                listOf(
                    "user_id" to userId,
                    "user_name" to userName,
                    "token" to token,
                    "apname" to DelfanProtocol.APP_NAME,
                )
            )
        }
    }

    /** Call after logout so the next request re-bootstraps without the removed token. */
    suspend fun resetSession() { mutex.withLock { session = null } }

    fun apiUrlFor(baseUrl: String, file: String, action: String, page: Int? = null): String =
        DelfanProtocol.apiUrl(baseUrl, file, action, page)

    fun baseHttpClient(): OkHttpClient = http
}
