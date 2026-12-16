package com.delfan.tv.data.remote

import com.delfan.tv.data.remote.DtoParser.DetailResult
import com.delfan.tv.domain.repository.StreamResolver
import com.delfan.tv.domain.repository.StreamSource

/**
 * Resolves the intermediate play-link returned by `detials` and lets Media3
 * follow the server's redirect chain to the actual media file. No stream URL is
 * invented and server button-mode restrictions are enforced before playback.
 *
 * Button modes (BtnPlayOnline):
 *  - first character T enables the online play button.
 *  - "TFT"/"TTT" require the original APK transform: link + end + "&s=mpp".
 *  - "TFF"/other T modes play the link directly.
 */
class DelfanRemoteStreamResolver(
    private val playbackDetail: suspend (String) -> DetailResult?,
) : StreamResolver {

    override suspend fun resolve(
        mediaId: String,
        episodeId: String?,
        preferredStreamId: String?,
    ): Result<StreamSource?> {
        return try {
            val detail = playbackDetail(mediaId)
                ?: return Result.failure(DelfanApiException.Parse())
            val item = detail.item
            val options = if (episodeId != null) {
                item.seasons.flatMap { season -> season.episodes }
                    .firstOrNull { it.id == episodeId }?.streams.orEmpty()
            } else {
                item.streams
            }
            if (options.isEmpty()) {
                return Result.failure(
                    DelfanApiException.PlaybackRestricted("برای این عنوان هیچ لینک پخشی از سرور دریافت نشد.")
                )
            }
            val option = if (preferredStreamId != null) {
                options.firstOrNull { it.id == preferredStreamId && it.playAllowed }
                    ?: return Result.failure(
                        DelfanApiException.PlaybackRestricted("کیفیت انتخاب شده دیگر در دسترس نیست.")
                    )
            } else {
                options.firstOrNull { it.playAllowed }
                    ?: return Result.failure(
                        DelfanApiException.PlaybackRestricted("هیچ لینک پخش آنلاین مجاز برای این عنوان وجود ندارد.")
                    )
            }
            val mode = option.playMode.orEmpty()
            val resolvedUrl = if (mode == "TFT" || mode == "TTT") {
                option.url + option.end + "&s=mpp"
            } else {
                option.url
            }
            Result.success(
                StreamSource.Remote(
                    url = resolvedUrl,
                    label = option.name,
                    subtitleUrl = option.subtitleUrl,
                )
            )
        } catch (e: DelfanApiException) {
            Result.failure(e)
        } catch (e: Exception) {
            Result.failure(DelfanApiException.Parse())
        }
    }
}