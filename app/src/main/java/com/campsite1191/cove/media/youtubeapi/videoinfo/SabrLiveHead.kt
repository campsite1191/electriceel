package com.campsite1191.cove.media.youtubeapi.videoinfo

import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaItemFormatInfo
import java.io.IOException

/**
 * A live stream's head, as its SABR stream tells it (LiveMetadata): what the headers of a format URL tell (X-Head-Seqnum,
 * X-Head-Time-Millis, X-Walltime-Ms) for a live stream whose formats have none, only the SABR URL (see
 * VideoInfoServiceBase#getDashInfo). The SABR protocol is the player's: it registers the [Source].
 */
class SabrLiveHead(@JvmField val headSequenceNumber: Int, @JvmField val headTimeMs: Long, @JvmField val wallTimeMs: Long) {
    interface Source {
        /**
         * On a background thread
         *
         * @param audio the format asked for, as the player's first request asks for its audio track's
         * @param video named too, as the player's request does: without, the server answered with a reload of the player response
         * @param timeoutMs the most the fetch takes, its redirects included: past it, an InterruptedIOException
         * @return null when the server's answer doesn't say (no live metadata)
         * @throws IOException saying what failed, e.g. "HTTP 403", for the fetch's stages (see VideoInfoServiceBase#getDashInfoSabr)
         */
        @Throws(IOException::class)
        fun fetch(serverAbrStreamingUrl: String?, videoPlaybackUstreamerConfig: String?, poToken: String?,
                  clientInfo: MediaItemFormatInfo.ClientInfo, audio: Format, video: Format?, timeoutMs: Long): SabrLiveHead?
    }

    /**
     * Of a request (see FormatId)
     */
    class Format(@JvmField val itag: Int, @JvmField val lastModified: Long, @JvmField val xtags: String?, @JvmField val bitrate: Int)

    companion object {
        @Volatile
        private var sSource: Source? = null

        @JvmStatic
        fun setSource(source: Source?) {
            sSource = source
        }

        @JvmStatic
        fun getSource(): Source? {
            return sSource
        }
    }

    override fun toString(): String {
        return "head $headSequenceNumber at $headTimeMs ms"
    }
}
