package com.campsite1191.cove.smartyoutubetv2.common.exoplayer.other

import android.util.Log
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaItemFormatInfo
import com.campsite1191.cove.sharedutils.rx.RxHelper
import com.campsite1191.cove.smartyoutubetv2.common.misc.MediaServiceManager
import com.campsite1191.cove.smartyoutubetv2.common.utils.Utils
import com.campsite1191.cove.smartyoutubetv2.sabr.manifest.SabrManifest
import com.campsite1191.cove.smartyoutubetv2.sabr.manifest.SabrManifestBuilder
import com.campsite1191.cove.smartyoutubetv2.sabr.manifest.SabrSession
import com.campsite1191.cove.media.youtubeapi.service.YouTubeServiceManager

/**
 * Fetches the formats of a SABR stream's video again when its server asks for the player response again (see
 * SabrManifest#requestSessionRefresh), e.g. as its session expires about 6 h into a video. Their session is swapped in while the
 * player plays what it buffered. Before, the app reloaded the video: the playback stopped for about 3 s, and the audio output was
 * closed and opened again (SmartTube #6478).
 */
class SabrSessionRefresher(
    private val videoId: String,
    private val listener: Listener?
) : SabrManifest.SessionRefresher {
    /**
     * Told the formats a new session came with, once it's swapped in: on the main thread
     */
    fun interface Listener {
        fun onStreamsRefreshed(formatInfo: MediaItemFormatInfo)
    }

    /**
     * On the playback thread: the fetch starts on the main one, as the app's other fetches of the formats do
     */
    override fun refresh(reloadPlaybackToken: String?, callback: SabrManifest.SessionCallback) {
        Utils.post { fetchFormatInfo(reloadPlaybackToken, callback) }
    }

    private fun fetchFormatInfo(reloadPlaybackToken: String?, callback: SabrManifest.SessionCallback) {
        Log.d(TAG, String.format("Fetching the formats of %s again for a new SABR session", videoId))
        // The cached formats are dropped, and the next player request of the video has the server's token (see ReloadPlaybackGate):
        // without it, the server keeps asking for it
        YouTubeServiceManager.instance().reloadPlayerResponse(videoId, reloadPlaybackToken)
        RxHelper.execute(
            MediaServiceManager.getFormatInfoObserve(videoId),
            { formatInfo -> onFormatInfo(checkNotNull(formatInfo), callback) },
            { error ->
                Log.e(TAG, String.format("The formats of %s failed: %s", videoId, error?.message))
                callback.onSession(null)
            }
        )
    }

    private fun onFormatInfo(formatInfo: MediaItemFormatInfo, callback: SabrManifest.SessionCallback) {
        val session: SabrSession? =
            if (!formatInfo.isUnplayable && formatInfo.containsSabrFormats()) {
                SabrManifestBuilder.parseSession(formatInfo)
            } else {
                null
            }

        if (callback.onSession(session)) {
            listener?.onStreamsRefreshed(formatInfo)
        }
    }

    private companion object {
        const val TAG = "SabrSessionRefresher"
    }
}
