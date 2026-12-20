package com.liskovsoft.mediaserviceinterfaces.data

import io.reactivex.Observable
import java.io.InputStream
import kotlin.math.abs

interface MediaItemFormatInfo : FormatInfoProvision {
    fun getAdaptiveFormats(): List<MediaFormat>?
    fun getUrlFormats(): List<MediaFormat>?

    /**
     * Null when the client's answer had no captions at all (e.g. TV's for a video with styled captions, see
     * MediaItemService#getSubtitlesObserve)
     */
    fun getSubtitles(): List<MediaSubtitle>?

    /**
     * Ones asked of another client (see MediaItemService#getSubtitlesObserve) in place of the client's, which had none: the player
     * opens them as it does the client's own. Null for the client's again.
     */
    fun setSubtitles(subtitles: List<@JvmSuppressWildcards MediaSubtitle>?)

    fun getHlsManifestUrl(): String?
    fun getDashManifestUrl(): String?

    // video metadata
    fun getLengthSeconds(): String?

    /**
     * How long the media is: the longest of the adaptive formats (approxDurationMs, e.g. 1971792), so none of them is cut short.
     * The whole seconds of [getLengthSeconds] are rounded: past the media's end (1972), or short of it. A format more
     * than a second off them is bogus, left out. Without the formats' lengths, the whole seconds. -1 when neither is known
     */
    fun getMediaDurationMs(): Long = getMediaDurationMs(getAdaptiveFormats(), getLengthSeconds())

    fun getTitle(): String?
    fun getAuthor(): String?
    fun getViewCount(): String?
    fun getDescription(): String?
    fun getVideoId(): String?
    fun getChannelId(): String?
    fun isLive(): Boolean
    fun isLiveContent(): Boolean

    /**
     * A live stream with its DVR turned off (YouTube's "Station" is one). Over SABR, YouTube plays it at one position only, 10 s
     * behind its head, and answers a request for any other time with that one: eight rewinds of 10 s held the picture for 3.8 s and
     * played on from the live edge (upstream SmartTube #6597, 2026-12-09). Its format URLs gave every segment asked for, back to 24 h.
     * False when the answer doesn't say.
     */
    fun isLiveDvrDisabled(): Boolean = false

    fun containsMedia(): Boolean
    fun containsSabrFormats(): Boolean
    fun containsDashFormats(): Boolean
    fun containsHlsUrl(): Boolean
    fun containsDashUrl(): Boolean
    fun containsUrlFormats(): Boolean
    fun hasExtendedHlsFormats(): Boolean
    fun getVolumeLevel(): Float
    fun createMpdStream(): InputStream?
    fun createMpdStreamObservable(): Observable<InputStream?>
    fun createUrlList(): List<String>?
    fun createStoryboard(): MediaItemStoryboard?
    fun isUnplayable(): Boolean
    fun isUnknownError(): Boolean
    fun getPlayabilityReason(): String?

    /**
     * E.g. OK, LOGIN_REQUIRED or UNPLAYABLE. Why, as the user is shown it, is [getPlayabilityReason].
     */
    fun getPlayabilityStatus(): String?

    fun isStreamSeekable(): Boolean

    /**
     * Stream start time in UTC (!!!).<br/>
     * E.g.: <b>2021-10-06T13:36:25+00:00</b>
     */
    fun getStartTimestamp(): String?

    fun getUploadDate(): String?

    /**
     * Stream start time in UNIX format.<br/>
     */
    fun getStartTimeMs(): Long

    /**
     * Number of the stream first segment
     */
    fun getStartSegmentNum(): Int

    /**
     * Media time of the stream first segment (see getStartSegmentNum), -1 when unknown.<br/>
     * Used inside live streams
     */
    fun getStartSegmentTimeUs(): Long

    /**
     * Precise segment duration.<br/>
     * Used inside live streams
     */
    fun getSegmentDurationUs(): Int

    fun getPaidContentText(): String?

    /**
     * The cards the creator put over the end of the video (see EndScreenItem). Empty when it has none.<br/>
     * Null when the response doesn't tell: the client it came from may not send them (see MediaItemService#getEndScreenObserve).
     */
    fun getEndScreen(): List<EndScreenItem>? = null

    fun getVideoPlaybackUstreamerConfig(): String?
    fun getServerAbrStreamingUrl(): String?

    /**
     * When its streams' URLs stop working (YouTube gives them about 6 h), on this device's clock (see System#currentTimeMillis): when
     * it was made plus how long the server gave them, not the server's time, which the device's clock may be off from. 0 when
     * unknown.
     */
    fun getStreamsExpireTimeMs(): Long

    /**
     * When it was made, on this device's clock (see System#currentTimeMillis): e.g. how old the formats a reload took are
     */
    fun getCreatedTimeMs(): Long

    fun getPoToken(): String?
    fun getVisitorCookie(): String?
    fun getClientInfo(): ClientInfo

    interface ClientInfo {
        fun getClientName(): String
        fun getClientVersion(): String
        fun getOsName(): String
        fun getOsVersion(): String
        fun getUserAgent(): String
    }

    companion object {
        /**
         * Its streams expire in less than this: it isn't reused, and a video played again after a long pause is fetched again first
         */
        const val STREAMS_EXPIRE_MARGIN_MS = 5 * 60_000L

        /**
         * See [getMediaDurationMs]
         */
        @JvmStatic
        fun getMediaDurationMs(formats: List<MediaFormat?>?, lengthSeconds: String?): Long {
            val lengthMs: Long = lengthSeconds?.toLongOrNull()?.let { if (it > 0) it * 1_000 else -1 } ?: -1
            var durationMs = -1L

            formats?.forEach { format ->
                val approxMs = format?.getApproxDurationMs() ?: return@forEach

                if (lengthMs > 0 && abs(approxMs - lengthMs) > 1_000) {
                    return@forEach
                }

                durationMs = maxOf(durationMs, approxMs.toLong())
            }

            return if (durationMs > 0) durationMs else lengthMs
        }
    }
}
