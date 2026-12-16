package com.delfan.tv.player

import android.content.Context
import com.delfan.tv.domain.repository.StreamResolver
import com.delfan.tv.domain.repository.StreamSource

/**
 * No legitimate Delfan stream URLs are known without the server.
 * Instead every item resolves to a clearly labelled demo clip bundled in the APK.
 * Swap this class for an API-backed resolver later; the player does not change.
 */
class DemoStreamResolver(context: Context) : StreamResolver {

    private val hasDemoAsset: Boolean =
        runCatching { context.assets.open(DEMO_ASSET).close() }.isSuccess

    override fun resolve(mediaId: String, episodeId: String?): StreamSource? =
        if (hasDemoAsset) {
            StreamSource.DemoAsset(DEMO_ASSET, "پخش آزمایشی (ویدیوی نمونه)")
        } else {
            null
        }

    companion object {
        const val DEMO_ASSET = "demo/sample.mp4"
    }
}
