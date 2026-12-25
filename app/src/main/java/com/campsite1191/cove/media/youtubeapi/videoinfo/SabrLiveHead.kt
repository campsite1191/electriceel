package com.campsite1191.cove.media.youtubeapi.videoinfo

import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaItemFormatInfo
import java.io.IOException

/**
 * A live stream's head, as its SABR stream tells it (LiveMetadata): what the headers of a format URL tell (X-Head-Seqnum,
 * X-Head-Time-Millis, X-Walltime-Ms) for a live stream whose formats have none, only the SABR URL (see
 * VideoInfoServiceBase#getDashInfo). The SABR protocol is the player's: it registers the [Source].
 */
class SabrLiveHead(val headSequenceNumber: Int, val headTimeMs: Long, val wallTimeMs: Long) {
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
        fun fetch(
            serverAbrStreamingUrl: String?,
            videoPlaybackUstreamerConfig: String?,
            poToken: String?,
            clientInfo: MediaItemFormatInfo.ClientInfo,
            audio: Format,
            video: Format?,
            timeoutMs: Long
        ): SabrLiveHead?
    }

    /**
     * Of a request (see FormatId)
     */
    class Format(val itag: Int, val lastModified: Long, val xtags: String?, val bitrate: Int)

    companion object {
        @Volatile
        private var sourceValue: Source? = null

        fun updateSource(source: Source?) {
            sourceValue = source
        }

        val source: Source? get() = sourceValue
    }

    override fun toString(): String = "head $headSequenceNumber at $headTimeMs ms"
}
