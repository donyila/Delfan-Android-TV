package com.delfan.tv.player

import android.content.Context
import com.delfan.tv.domain.repository.StreamResolver
import com.delfan.tv.domain.repository.StreamSource

/**
 * Sample mode playback. Every item resolves to a clearly labelled bundled demo
 * clip. The real API stream resolver is used in remote mode.
 */
class DemoStreamResolver(context: Context) : StreamResolver {

    private val hasDemoAsset: Boolean =
        runCatching { context.assets.open(DEMO_ASSET).close() }.isSuccess

    override suspend fun resolve(mediaId: String, episodeId: String?, preferredStreamId: String?): Result<StreamSource?> =
        Result.success(
            if (hasDemoAsset) {
                StreamSource.DemoAsset(DEMO_ASSET, "پخش آزمایشی (ویدیوی نمونه)")
            } else {
                null
            }
        )

    companion object {
        const val DEMO_ASSET = "demo/sample.mp4"
    }
}
