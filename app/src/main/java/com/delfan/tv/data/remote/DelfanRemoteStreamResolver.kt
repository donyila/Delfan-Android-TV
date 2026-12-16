package com.delfan.tv.data.remote

import com.delfan.tv.domain.repository.StreamResolver
import com.delfan.tv.domain.repository.StreamSource

/**
 * Resolves the intermediate play-link returned by `detials` and lets Media3
 * follow the server's redirect chain to the actual media file. No stream URL is
 * invented and server StatePlay restrictions are enforced before playback.
 */
class DelfanRemoteStreamResolver(
    private val repository: DelfanRemoteRepository,
) : StreamResolver {

    override suspend fun resolve(mediaId: String, episodeId: String?): Result<StreamSource?> {
        return try {
            val detail = repository.playbackDetail(mediaId)
                ?: return Result.failure(DelfanApiException.Parse())
            val item = detail.item
            if (!item.statePlay) {
                return Result.failure(
                    DelfanApiException.PlaybackRestricted(
                        "طبق پاسخ سرور، پخش آنلاین این عنوان برای وضعیت حساب فعلی فعال نیست " +
                            "(StatePlay=F). پخش دانلود یا اشتراک نیاز به حساب مجاز دارد."
                    )
                )
            }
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
            val option = options.firstOrNull { it.playAllowed }
                ?: return Result.failure(
                    DelfanApiException.PlaybackRestricted("هیچ لینک پخش آنلاین مجاز برای این عنوان وجود ندارد.")
                )
            // The original app transforms only these button modes through an
            // un-decompiled helper; the live server uses TFF. Refuse instead of guessing.
            if (option.playMode == "TFT" || option.playMode == "TTT") {
                return Result.failure(
                    DelfanApiException.PlaybackRestricted(
                        "حالت پخش این لینک در APK اصلی تابع تبدیل ناشناخته است و به‌صورت حدسی اجرا نمی‌شود."
                    )
                )
            }
            Result.success(
                StreamSource.Remote(
                    url = option.url,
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
