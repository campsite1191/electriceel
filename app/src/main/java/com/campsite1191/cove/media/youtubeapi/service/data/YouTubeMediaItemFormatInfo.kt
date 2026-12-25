package com.campsite1191.cove.media.youtubeapi.service.data

import android.util.Log
import com.campsite1191.cove.media.mediaserviceinterfaces.data.EndScreenItem
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaFormat
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaItemFormatInfo
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaItemStoryboard
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaSubtitle
import com.campsite1191.cove.media.youtubeapi.app.AppService
import com.campsite1191.cove.media.youtubeapi.app.PoTokenGate
import com.campsite1191.cove.media.youtubeapi.common.helpers.AppClient
import com.campsite1191.cove.media.youtubeapi.formatbuilders.hlsbuilder.YouTubeUrlListBuilder
import com.campsite1191.cove.media.youtubeapi.formatbuilders.mpdbuilder.YouTubeMPDBuilder
import com.campsite1191.cove.media.youtubeapi.formatbuilders.storyboard.YouTubeStoryParser
import com.campsite1191.cove.media.youtubeapi.videoinfo.models.VideoInfo
import com.campsite1191.cove.util.coroutines.Coroutines
import com.campsite1191.cove.util.helpers.Helpers
import java.io.InputStream
import kotlinx.coroutines.flow.Flow

class YouTubeMediaItemFormatInfo private constructor() : MediaItemFormatInfo {
    companion object {
        private val TAG = YouTubeMediaItemFormatInfo::class.java.simpleName
        private val durationPattern1 = Regex("dur=([^&]*)")
        private val durationPattern2 = Regex("/dur/([^/]*)")

        /**
         * Of a stream URL, as a parameter (a format's, SABR's) or in its path (a manifest's): when it stops working, and when it was made
         */
        private val EXPIRE_PATTERN = Regex("[?&/]expire[=/](\\d+)")
        private val MADE_PATTERN = Regex("[?&/]met[=/](\\d+)")

        /**
         * See [isLiveCacheStale]
         */
        const val LIVE_CACHE_MS = 3 * 60_000L

        fun from(videoInfo: VideoInfo?): YouTubeMediaItemFormatInfo? {
            if (videoInfo == null) {
                return null
            }

            val formatInfo = YouTubeMediaItemFormatInfo()

            if (videoInfo.adaptiveFormatsProp != null) {
                formatInfo.containsAdaptiveVideoFormatsValue = videoInfo.containsAdaptiveVideoInfo()

                formatInfo.adaptiveFormatsValue = ArrayList()

                for (format in requireNotNull(videoInfo.adaptiveFormatsProp)) {
                    requireNotNull(formatInfo.adaptiveFormatsValue).add(YouTubeMediaFormat.from(format))
                }
            }

            if (videoInfo.regularFormats != null) {
                formatInfo.urlFormatsValue = ArrayList()

                for (format in requireNotNull(videoInfo.regularFormats)) {
                    requireNotNull(formatInfo.urlFormatsValue).add(YouTubeMediaFormat.from(format))
                }
            }

            val videoDetails = videoInfo.videoDetailsProp

            if (videoDetails != null) {
                formatInfo.lengthSecondsValue = videoDetails.lengthSecondsProp
                formatInfo.videoIdValue = videoDetails.videoIdProp
                formatInfo.viewCountValue = videoDetails.viewCountProp
                formatInfo.titleValue = videoDetails.titleProp
                formatInfo.descriptionValue = videoDetails.shortDescriptionProp
                formatInfo.channelIdValue = videoDetails.channelIdProp
                formatInfo.authorValue = videoDetails.authorProp
                formatInfo.isLiveValue = videoDetails.isLive()
                formatInfo.isLiveContentValue = videoDetails.isLiveContent()
                formatInfo.isLiveDvrDisabledValue = videoDetails.isLiveDvrDisabled()
                formatInfo.isLowLatencyLiveStreamValue = videoDetails.isLowLatencyLiveStream()
            }

            formatInfo.dashManifestUrlValue = videoInfo.dashManifestUrlProp
            formatInfo.hlsManifestUrlValue = videoInfo.hlsManifestUrlProp
            // BEGIN Tracking params
            formatInfo.eventIdValue = videoInfo.eventId
            formatInfo.visitorMonitoringDataValue = videoInfo.visitorMonitoringData
            formatInfo.ofParamValue = videoInfo.ofParam
            // END Tracking params
            formatInfo.storyboardSpecValue = videoInfo.storyboardSpec
            formatInfo.isUnplayableValue = videoInfo.isUnplayable() && !formatInfo.containsUrlFormats()
            formatInfo.isAuthValue = videoInfo.isAuth()
            formatInfo.isUnknownErrorValue = videoInfo.isUnknownRestricted()
            formatInfo.playabilityReasonValue = videoInfo.playabilityStatusProp
            formatInfo.playabilityStatusValue = videoInfo.playabilityStatusName
            formatInfo.isStreamSeekableValue = videoInfo.isHfr() || videoInfo.isStreamSeekable()
            formatInfo.startTimestampValue = videoInfo.startTimestampProp
            formatInfo.uploadDateValue = videoInfo.uploadDateProp
            formatInfo.startTimeMsValue = videoInfo.startTimeMsValue
            formatInfo.startSegmentNumValue = videoInfo.startSegmentNumProp
            formatInfo.startSegmentTimeUsValue = videoInfo.startSegmentTimeUs
            formatInfo.segmentDurationUsValue = videoInfo.segmentDurationUsProp
            formatInfo.hasExtendedHlsFormatsValue = videoInfo.hasExtendedHlsFormats()
            formatInfo.loudnessDb = videoInfo.loudnessDbProp
            formatInfo.paidContentTextValue = videoInfo.paidContentText
            val endScreen = videoInfo.endScreen
            formatInfo.endScreenValue = endScreen?.let { ArrayList<EndScreenItem>(it) }
            formatInfo.videoPlaybackUstreamerConfigValue = videoInfo.videoPlaybackUstreamerConfigProp
            formatInfo.serverAbrStreamingUrlValue = videoInfo.serverAbrStreamingUrlProp
            formatInfo.poTokenValue = videoInfo.poToken
            formatInfo.visitorCookieValue = videoInfo.visitorCookie
            formatInfo.client = videoInfo.client

            val captionTracks = videoInfo.captionTracksProp

            if (captionTracks != null) {
                formatInfo.subtitlesValue = ArrayList()

                for (track in captionTracks) {
                    requireNotNull(formatInfo.subtitlesValue).add(YouTubeMediaSubtitle.from(track))
                }
            }

            return formatInfo
        }

        /**
         * How long the server gave a stream URL: its expire time less the time it was made (met), both the server's. -1 when it doesn't
         * say.
         */
        fun getStreamsLifetimeMs(url: String?): Long {
            if (url == null) {
                return -1
            }

            val expire = EXPIRE_PATTERN.find(url)
            val made = MADE_PATTERN.find(url)

            if (expire == null || made == null) {
                return -1
            }

            return try {
                val lifetimeS = requireNotNull(expire.groups[1]).value.toLong() - requireNotNull(made.groups[1]).value.toLong()

                if (lifetimeS > 0) lifetimeS * 1_000 else -1
            } catch (e: NumberFormatException) {
                -1
            }
        }

        /**
         * Of a live stream, formats fetched LIVE_CACHE_MS ago or more aren't reused: its window has moved on since. DPR56WAW #2: a stream
         * opened again had its formats of 19m48s before reused, 12 of its requests got an empty "live head" answer over 17.5 s, and it took
         * 26.8 s to start (its first open, 3.7 s).
         */
        fun isLiveCacheStale(isLive: Boolean, createdTimeMs: Long): Boolean = isLive && System.currentTimeMillis() - createdTimeMs >= LIVE_CACHE_MS

        /**
         * Played from now, streams that expire at this time (see #getStreamsExpireTimeMs) would expire before long (e.g. they were
         * fetched hours ago): the server would refuse them
         */
        fun isStreamsExpiring(expireTimeMs: Long): Boolean = expireTimeMs > 0 && System.currentTimeMillis() >= expireTimeMs - MediaItemFormatInfo.STREAMS_EXPIRE_MARGIN_MS
    }

    private var lengthSecondsValue: String? = null
    private var titleValue: String? = null
    private var authorValue: String? = null
    private var viewCountValue: String? = null
    private var descriptionValue: String? = null
    private var videoIdValue: String? = null
    private var channelIdValue: String? = null
    private var isLiveValue: Boolean = false
    private var isLiveContentValue: Boolean = false
    private var isLiveDvrDisabledValue: Boolean = false
    private var isLowLatencyLiveStreamValue: Boolean = false
    private var isStreamSeekableValue: Boolean = false
    private var adaptiveFormatsValue: MutableList<MediaFormat>? = null
    private var urlFormatsValue: MutableList<MediaFormat>? = null
    private var subtitlesValue: MutableList<MediaSubtitle>? = null

    /**
     * Asked of another client (see #setSubtitles), set on the main thread while the player's fetch may read it: null for none
     */
    @Volatile
    private var setSubtitlesValue: List<MediaSubtitle>? = null
    private var dashManifestUrlValue: String? = null
    private var hlsManifestUrlValue: String? = null
    private var eventIdValue: String? = null // used in tracking
    private var visitorMonitoringDataValue: String? = null // used in tracking
    private var ofParamValue: String? = null // used in tracking
    private var storyboardSpecValue: String? = null
    private var isUnplayableValue: Boolean = false
    private var playabilityReasonValue: String? = null
    private var playabilityStatusValue: String? = null
    private var startTimestampValue: String? = null
    private var uploadDateValue: String? = null
    private var startTimeMsValue: Long = 0
    private var startSegmentNumValue: Int = 0
    private var startSegmentTimeUsValue: Long = -1
    private var segmentDurationUsValue: Int = 0
    private var hasExtendedHlsFormatsValue: Boolean = false
    private var loudnessDb: Float = 0f
    private var containsAdaptiveVideoFormatsValue: Boolean = false
    private var isAuthValue: Boolean = false
    private var isSyncedValue: Boolean = false
    private var isUnknownErrorValue: Boolean = false
    private var paidContentTextValue: String? = null
    private var endScreenValue: List<EndScreenItem>? = null
    private var clickTrackingParamsValue: String? = null
    private var videoPlaybackUstreamerConfigValue: String? = null
    private var serverAbrStreamingUrlValue: String? = null
    private var poTokenValue: String? = null
    private var visitorCookieValue: String? = null
    private var client: AppClient? = null

    /**
     * On this device's clock: its streams' lifetime counts from here (see #getStreamsExpireTimeMs)
     */
    private val createdTimeMsValue: Long = System.currentTimeMillis()

    override val adaptiveFormats: List<MediaFormat>? get() = adaptiveFormatsValue

    override val urlFormats: List<MediaFormat>? get() = urlFormatsValue

    override val subtitles: List<MediaSubtitle>? get() = setSubtitlesValue ?: subtitlesValue

    override fun updateSubtitles(subtitles: List<MediaSubtitle>?) {
        setSubtitlesValue = subtitles
    }

    override val lengthSeconds: String? get() {
        ensureLengthIsSet()

        return lengthSecondsValue
    }

    override val title: String? get() = titleValue

    override val author: String? get() = authorValue

    override val viewCount: String? get() = viewCountValue

    override val description: String? get() = descriptionValue

    override val videoId: String? get() = videoIdValue

    override val channelId: String? get() = channelIdValue

    override val isLive: Boolean get() = isLiveValue

    override val isLiveContent: Boolean get() = isLiveContentValue

    override val isLiveDvrDisabled: Boolean get() = isLiveDvrDisabledValue

    fun isLowLatencyStream(): Boolean = isLowLatencyLiveStreamValue

    override fun containsMedia(): Boolean = containsDashUrl() || containsHlsUrl() || containsAdaptiveVideoFormats() || containsUrlFormats()

    override fun containsSabrFormats(): Boolean = containsAdaptiveVideoFormatsValue &&
        (
            requireNotNull(adaptiveFormatsValue)[0].formatType == MediaFormat.FORMAT_TYPE_SABR ||
                (serverAbrStreamingUrlValue != null && videoPlaybackUstreamerConfigValue != null)
            )

    override fun containsDashFormats(): Boolean = containsAdaptiveVideoFormatsValue && requireNotNull(adaptiveFormatsValue)[0].formatType == MediaFormat.FORMAT_TYPE_DASH

    private fun containsAdaptiveVideoFormats(): Boolean = containsAdaptiveVideoFormatsValue

    override fun containsHlsUrl(): Boolean = hlsManifestUrlValue != null

    override fun containsDashUrl(): Boolean = dashManifestUrlValue != null

    override fun containsUrlFormats(): Boolean = urlFormatsValue != null

    override fun hasExtendedHlsFormats(): Boolean = hasExtendedHlsFormatsValue

    override val volumeLevel: Float get() {
        var result = 1.0f // the live loudness

        if (loudnessDb != 0f) {
            // Original tv web: Math.min(1, 10 ** (-loudnessDb / 20))
            // -5db...5db (0.7...1.4) Base formula: normalLevel*10^(-db/20)
            // Low test - R.E.M. and high test - Lindemann
            var normalLevel = Math.pow(10.0, (loudnessDb / 20.0f).toDouble()).toFloat()
            if (normalLevel > 1.95) { // don't normalize?
                // System of a Down - Lonely Day
                // normalLevel = 1.0f;
                normalLevel = 1.5f
            }
            // Calculate the result as subtract of the video volume and the max volume
            result = 2.0f - normalLevel
        }

        return result / 2
    }

    override val hlsManifestUrl: String? get() = hlsManifestUrlValue

    override val dashManifestUrl: String? get() = dashManifestUrlValue

    override fun createMpdStream(): InputStream? = YouTubeMPDBuilder.from(this).build()

    override fun createMpdStreamObservable(): Flow<InputStream?> = Coroutines.fromCallable { createMpdStream() }

    override fun createUrlList(): List<String>? = YouTubeUrlListBuilder.from(this).buildUriList()

    override fun createStoryboard(): MediaItemStoryboard? {
        val storyboardSpec = storyboardSpecValue ?: return null

        val storyParser = YouTubeStoryParser.from(storyboardSpec)
        storyParser.updateSegmentDurationUs(segmentDurationUs)
        // TODO: need to calculate real segment shift for 60 hrs streams (e.g. euronews live)
        storyParser.updateStartSegmentNum(startSegmentNum)
        val storyboard = storyParser.extractStory()

        return YouTubeMediaItemStoryboard.from(storyboard)
    }

    override val isUnplayable: Boolean get() = isUnplayableValue

    override val isAuth: Boolean get() = isAuthValue

    override val isSynced: Boolean get() = isSyncedValue

    override val isUnknownError: Boolean get() = isUnknownErrorValue

    override val playabilityReason: String? get() = playabilityReasonValue

    override val playabilityStatus: String? get() = playabilityStatusValue

    override val isStreamSeekable: Boolean get() = isStreamSeekableValue

    override val startTimestamp: String? get() = startTimestampValue

    override val uploadDate: String? get() = uploadDateValue

    override val startTimeMs: Long get() = startTimeMsValue

    override val startSegmentNum: Int get() = startSegmentNumValue

    override val startSegmentTimeUs: Long get() = startSegmentTimeUsValue

    override val segmentDurationUs: Int get() = segmentDurationUsValue

    override val paidContentText: String? get() = paidContentTextValue

    override val endScreen: List<EndScreenItem>? get() = endScreenValue

    override val videoPlaybackUstreamerConfig: String? get() = videoPlaybackUstreamerConfigValue

    override val serverAbrStreamingUrl: String? get() = serverAbrStreamingUrlValue

    override val createdTimeMs: Long get() = createdTimeMsValue

    override val streamsExpireTimeMs: Long get() {
        val lifetimeMs = getStreamsLifetimeMs(streamsUrl)

        return if (lifetimeMs > 0) createdTimeMsValue + lifetimeMs else 0
    }

    /**
     * Of a URL its streams are got by: SABR's, a format's or a manifest's
     */
    private val streamsUrl: String? get() {
        val serverAbrStreamingUrl = serverAbrStreamingUrlValue

        if (serverAbrStreamingUrl != null) {
            return serverAbrStreamingUrl
        }

        for (formats in listOf(adaptiveFormatsValue, urlFormatsValue)) {
            if (formats == null) {
                continue
            }

            for (format in formats) {
                val url = format.url

                if (url != null) {
                    return url
                }
            }
        }

        return dashManifestUrlValue ?: hlsManifestUrlValue
    }

    override val poToken: String? get() = poTokenValue

    override val visitorCookie: String? get() = visitorCookieValue

    override val clientInfo: MediaItemFormatInfo.ClientInfo get() = requireNotNull(client)

    override val eventId: String? get() = eventIdValue

    override val visitorMonitoringData: String? get() = visitorMonitoringDataValue

    override val ofParam: String? get() = ofParamValue

    override val clickTrackingParams: String? get() = clickTrackingParamsValue

    override fun updateClickTrackingParams(clickTrackingParams: String?) {
        clickTrackingParamsValue = clickTrackingParams
    }

    /**
     * Format is used between multiple functions. Do a little cache.
     */
    override val isCacheActual: Boolean get() {
        // NOTE: Musical live streams are ciphered too!

        // Check app cipher first. It's not robust check (cipher may be updated not by us).
        // So, also check internal cache state.
        // Future translations (no media) should be polled constantly.
        return containsMedia() && AppService.instance.isPlayerCacheActual() && !PoTokenGate.isPotExpired(requireNotNull(client)) &&
            !isStreamsExpiring() && !isLiveCacheStale(isLiveValue, createdTimeMsValue)
    }

    private fun isStreamsExpiring(): Boolean = isStreamsExpiring(streamsExpireTimeMs)

    /**
     * Sync history data<br/>
     * Intended to merge signed and unsigned infos (no-playback fix)
     */
    override fun sync(formatInfo: MediaItemFormatInfo?) {
        isSyncedValue = true

        if (formatInfo == null ||
            listOf(formatInfo.eventId, formatInfo.visitorMonitoringData, formatInfo.ofParam).any { it == null }
        ) {
            return
        }

        // Intended to merge signed and unsigned infos (no-playback fix)
        eventIdValue = formatInfo.eventId
        visitorMonitoringDataValue = formatInfo.visitorMonitoringData
        ofParamValue = formatInfo.ofParam
        isAuthValue = formatInfo.isAuth
    }

    /**
     * MPD file is not valid without duration
     */
    private fun ensureLengthIsSet() {
        if (lengthSecondsValue != null) {
            return
        }

        // try to get duration from video url
        lengthSecondsValue = extractDurationFromTrack()
    }

    /**
     * Extracts time from video url (if present).
     * Url examples:
     *
     * "http://example.com?dur=544.99&key=val&key2=val2"
     *
     * "http://example.com/dur/544.99/key/val/key2/val2"
     *
     * @return duration as string
     */
    private fun extractDurationFromTrack(): String? {
        if (adaptiveFormatsValue == null && urlFormatsValue == null) {
            return null
        }

        var url: String? = null
        // mMP4Videos
        val videos: List<MediaFormat> = adaptiveFormatsValue ?: requireNotNull(urlFormatsValue)
        for (item in videos) {
            url = item.url
            break // get first item
        }
        val result = Helpers.runMultiMatcher(url, durationPattern1, durationPattern2)

        if (result == null) {
            // throw new IllegalStateException("Videos in the list doesn't have a duration. Content: " + mMP4Videos);
            Log.e(TAG, "Videos in the list doesn't have a duration. Content: $videos")
        }

        return result
    }

    /**
     * Apply the fix right after creation of a MediaFormat
     */
    private fun fixOTF(mediaItem: YouTubeMediaFormat) {
        if (mediaItem.isOtf) {
            if (mediaItem.url != null) {
                // exo: fix 404 code
                mediaItem.updateUrl(mediaItem.url + "&sq=7")
                // mediaItem.setInit("0-740");
                // mediaItem.setIndex("741-2296");
                // mediaItem.setClen("105557711");
            }
        }
    }
}
