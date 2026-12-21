package com.campsite1191.cove.media.mediaserviceinterfaces.data


import io.reactivex.Observable
import java.io.InputStream
import kotlin.math.abs

interface MediaItemFormatInfo : FormatInfoProvision {
    val adaptiveFormats: List<MediaFormat>?
    val urlFormats: List<MediaFormat>?

    /**
     * Null when the client's answer had no captions at all (e.g. TV's for a video with styled captions, see
     * MediaItemService#getSubtitlesObserve)
     */
    val subtitles: List<MediaSubtitle>?

    /**
     * Ones asked of another client (see MediaItemService#getSubtitlesObserve) in place of the client's, which had none: the player
     * opens them as it does the client's own. Null for the client's again.
     */
    fun setSubtitles(subtitles: List<@JvmSuppressWildcards MediaSubtitle>?)

    val hlsManifestUrl: String?
    val dashManifestUrl: String?

    // video metadata
    val lengthSeconds: String?

    /**
     * How long the media is: the longest of the adaptive formats (approxDurationMs, e.g. 1971792), so none of them is cut short.
     * The whole seconds of [getLengthSeconds] are rounded: past the media's end (1972), or short of it. A format more
     * than a second off them is bogus, left out. Without the formats' lengths, the whole seconds. -1 when neither is known
     */
    val mediaDurationMs: Long get() = getMediaDurationMs(adaptiveFormats, lengthSeconds)

    val title: String?
    val author: String?
    val viewCount: String?
    val description: String?
    val videoId: String?
    val channelId: String?
    val isLive: Boolean
    val isLiveContent: Boolean

    /**
     * A live stream with its DVR turned off (YouTube's "Station" is one). Over SABR, YouTube plays it at one position only, 10 s
     * behind its head, and answers a request for any other time with that one: eight rewinds of 10 s held the picture for 3.8 s and
     * played on from the live edge (upstream SmartTube #6597, 2026-12-09). Its format URLs gave every segment asked for, back to 24 h.
     * False when the answer doesn't say.
     */
    val isLiveDvrDisabled: Boolean get() = false

    fun containsMedia(): Boolean
    fun containsSabrFormats(): Boolean
    fun containsDashFormats(): Boolean
    fun containsHlsUrl(): Boolean
    fun containsDashUrl(): Boolean
    fun containsUrlFormats(): Boolean
    fun hasExtendedHlsFormats(): Boolean
    val volumeLevel: Float
    fun createMpdStream(): InputStream?
    fun createMpdStreamObservable(): Observable<InputStream?>
    fun createUrlList(): List<String>?
    fun createStoryboard(): MediaItemStoryboard?
    val isUnplayable: Boolean
    val isUnknownError: Boolean
    val playabilityReason: String?

    /**
     * E.g. OK, LOGIN_REQUIRED or UNPLAYABLE. Why, as the user is shown it, is [getPlayabilityReason].
     */
    val playabilityStatus: String?

    val isStreamSeekable: Boolean

    /**
     * Stream start time in UTC (!!!).<br/>
     * E.g.: <b>2021-10-06T13:36:25+00:00</b>
     */
    val startTimestamp: String?

    val uploadDate: String?

    /**
     * Stream start time in UNIX format.<br/>
     */
    val startTimeMs: Long

    /**
     * Number of the stream first segment
     */
    val startSegmentNum: Int

    /**
     * Media time of the stream first segment (see getStartSegmentNum), -1 when unknown.<br/>
     * Used inside live streams
     */
    val startSegmentTimeUs: Long

    /**
     * Precise segment duration.<br/>
     * Used inside live streams
     */
    val segmentDurationUs: Int

    val paidContentText: String?

    /**
     * The cards the creator put over the end of the video (see EndScreenItem). Empty when it has none.<br/>
     * Null when the response doesn't tell: the client it came from may not send them (see MediaItemService#getEndScreenObserve).
     */
    val endScreen: List<EndScreenItem>? get() = null

    val videoPlaybackUstreamerConfig: String?
    val serverAbrStreamingUrl: String?

    /**
     * When its streams' URLs stop working (YouTube gives them about 6 h), on this device's clock (see System#currentTimeMillis): when
     * it was made plus how long the server gave them, not the server's time, which the device's clock may be off from. 0 when
     * unknown.
     */
    val streamsExpireTimeMs: Long

    /**
     * When it was made, on this device's clock (see System#currentTimeMillis): e.g. how old the formats a reload took are
     */
    val createdTimeMs: Long

    val poToken: String?
    val visitorCookie: String?
    val clientInfo: ClientInfo

    interface ClientInfo {
        val clientName: String
        val clientVersion: String
        val osName: String
        val osVersion: String
        val userAgent: String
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
                val approxMs = format?.approxDurationMs ?: return@forEach

                if (lengthMs > 0 && abs(approxMs - lengthMs) > 1_000) {
                    return@forEach
                }

                durationMs = maxOf(durationMs, approxMs.toLong())
            }

            return if (durationMs > 0) durationMs else lengthMs
        }
    }
}
