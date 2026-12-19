package com.delfan.tv

import android.app.Application
import android.content.Context
import com.delfan.tv.data.LocalSettingsRepository
import com.delfan.tv.data.SampleDelfanRepository
import com.delfan.tv.data.remote.BootstrapConfigProvider
import com.delfan.tv.data.remote.DelfanApiClient
import com.delfan.tv.data.remote.DelfanRemoteRepository
import com.delfan.tv.data.remote.DelfanRemoteStreamResolver
import com.delfan.tv.data.remote.RemoteAuthRepository
import com.delfan.tv.data.remote.SecureSessionStore
import com.delfan.tv.data.tvdb.TvdbRepository
import com.delfan.tv.domain.repository.AuthRepository
import com.delfan.tv.domain.repository.DataMode
import com.delfan.tv.domain.repository.DelfanRepository
import com.delfan.tv.domain.repository.SettingsRepository
import com.delfan.tv.domain.repository.StreamResolver
import com.delfan.tv.player.DemoStreamResolver
import coil.Coil
import coil.ImageLoader
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/** Manual dependency container. Keeps UI independent from concrete data sources. */
class AppContainer(context: Context) {
    private val appContext = context.applicationContext
    val settings: SettingsRepository = LocalSettingsRepository(appContext)
    private val http = BootstrapConfigProvider.defaultHttpClient()
    private val prefs = appContext.getSharedPreferences("delfan_tv_prefs", Context.MODE_PRIVATE)
    private val sessions = SecureSessionStore(appContext)
    private val provider = BootstrapConfigProvider(
        http = http,
        bootstrapEndpointOverride = prefs.getString(KEY_BOOTSTRAP_OVERRIDE, null)
            ?: BuildConfig.DELFAN_BOOTSTRAP_URL,
    )
    private val client = DelfanApiClient(appContext, http, provider, sessions, settings)
    private val remoteAuth = RemoteAuthRepository(client, sessions, settings)
    val auth: AuthRepository = remoteAuth
    private val remoteCatalog = DelfanRemoteRepository(appContext, client, sessions, settings) { remoteAuth.state.value }
    private val sampleCatalog = SampleDelfanRepository()
    val tvdb = TvdbRepository(
        context = appContext,
        http = http,
        detailProvider = { id ->
            runCatching { remoteCatalog.metadataDetail(id) }.getOrNull()
        },
    )
    /** Last focused Home element, restored after returning from details. */
    var homeFocusKey: String? = null
    private val remoteStreams = DelfanRemoteStreamResolver { remoteCatalog.playbackDetail(it) }
    private val demoStreams = DemoStreamResolver(appContext)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    init {
        scope.launch { remoteAuth.restore() }
    }

    fun catalogFor(mode: DataMode): DelfanRepository =
        if (mode == DataMode.SAMPLE) sampleCatalog else remoteCatalog

    fun streamsFor(mode: DataMode): StreamResolver =
        if (mode == DataMode.SAMPLE) demoStreams else remoteStreams

    fun isTvdbEnabled(): Boolean = tvdb.enabled

    fun endpointSummary(): String = provider.primaryEndpointBase()

    fun setBootstrapOverride(url: String?) {
        prefs.edit().apply {
            if (url.isNullOrBlank()) remove(KEY_BOOTSTRAP_OVERRIDE) else putString(KEY_BOOTSTRAP_OVERRIDE, url.trim())
        }.apply()
    }

    private companion object {
        const val KEY_BOOTSTRAP_OVERRIDE = "bootstrap_url_override"
    }
}

class DelfanTvApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        // Dedicated image HTTP client: follows redirects, uses system TLS trust,
        // and keeps connect/read timeouts short so a dead image host fails over
        // to the next Delfan/TVDB candidate quickly.
        val imageHttp = OkHttpClient.Builder()
            .connectTimeout(6, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .retryOnConnectionFailure(true)
            .build()
        // Persistent disk cache for all images (poster/backdrop/logo/cast).
        val imageCacheDir = cacheDir.resolve("image_cache")
        imageCacheDir.mkdirs()
        val diskCache = coil.disk.DiskCache.Builder()
            .directory(imageCacheDir)
            .maxSizeBytes(300L * 1024 * 1024)
            .build()
        // Count image fetch/decode outcomes for TVDB diagnostics without logging URLs.
        Coil.setImageLoader(
            ImageLoader.Builder(this)
                .okHttpClient(imageHttp)
                .diskCache(diskCache)
                .memoryCache {
                    coil.memory.MemoryCache.Builder(this)
                        .maxSizePercent(0.25)
                        .build()
                }
                .eventListener(container.tvdb.coilEventListener)
                .build()
        )
    }
}
