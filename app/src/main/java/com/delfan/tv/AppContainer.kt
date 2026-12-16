package com.delfan.tv

import android.app.Application
import android.content.Context
import com.delfan.tv.data.LocalSettingsRepository
import com.delfan.tv.data.SampleDelfanRepository
import com.delfan.tv.data.UnavailableAuthRepository
import com.delfan.tv.domain.repository.AuthRepository
import com.delfan.tv.domain.repository.DelfanRepository
import com.delfan.tv.domain.repository.SettingsRepository
import com.delfan.tv.domain.repository.StreamResolver
import com.delfan.tv.player.DemoStreamResolver

/** Manual dependency container. Keeps UI independent from concrete data sources. */
class AppContainer(context: Context) {
    val catalog: DelfanRepository = SampleDelfanRepository()
    val settings: SettingsRepository = LocalSettingsRepository(context)
    val auth: AuthRepository = UnavailableAuthRepository()
    val streams: StreamResolver = DemoStreamResolver(context)
}

class DelfanTvApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
