package com.campsite1191.cove.media.youtubeapi.service.data

import android.util.Log
import com.campsite1191.cove.media.mediaserviceinterfaces.data.EndScreenItem
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaFormat
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaItemFormatInfo
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaItemStoryboard
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaSubtitle
import com.campsite1191.cove.sharedutils.helpers.Helpers
import com.campsite1191.cove.sharedutils.rx.RxHelper
import com.campsite1191.cove.media.youtubeapi.app.AppService
import com.campsite1191.cove.media.youtubeapi.app.PoTokenGate
import com.campsite1191.cove.media.youtubeapi.common.helpers.AppClient
import com.campsite1191.cove.media.youtubeapi.formatbuilders.hlsbuilder.YouTubeUrlListBuilder
import com.campsite1191.cove.media.youtubeapi.formatbuilders.mpdbuilder.YouTubeMPDBuilder
import com.campsite1191.cove.media.youtubeapi.formatbuilders.storyboard.YouTubeStoryParser
import com.campsite1191.cove.media.youtubeapi.videoinfo.models.CaptionTrack
import com.campsite1191.cove.media.youtubeapi.videoinfo.models.VideoDetails
import com.campsite1191.cove.media.youtubeapi.videoinfo.models.VideoInfo
import java.io.InputStream
import java.util.regex.Pattern

class YouTubeMediaItemFormatInfo private constructor() : MediaItemFormatInfo {
    companion object {
        private val TAG = YouTubeMediaItemFormatInfo::class.java.simpleName
        private val durationPattern1 = Pattern.compile("dur=([^&]*)")
        private val durationPattern2 = Pattern.compile("/dur/([^/]*)")

        /**
         * Of a stream URL, as a parameter (a format's, SABR's) or in its path (a manifest's): when it stops working, and when it was made
         */
        private val EXPIRE_PATTERN = Pattern.compile("[?&/]expire[=/](\\d+)")
        private val MADE_PATTERN = Pattern.compile("[?&/]met[=/](\\d+)")

        /**
         * See [isLiveCacheStale]
         */
        const val LIVE_CACHE_MS = 3 * 60_000L

        @JvmStatic
        fun from(videoInfo: VideoInfo?): YouTubeMediaItemFormatInfo? {
            if (videoInfo == null) {
                return null
            }

            val formatInfo = YouTubeMediaItemFormatInfo()

            if (videoInfo.getAdaptiveFormats() != null) {
                formatInfo.mContainsAdaptiveVideoFormats = videoInfo.containsAdaptiveVideoInfo()

                formatInfo.mAdaptiveFormats = ArrayList()

                for (format in videoInfo.getAdaptiveFormats()!!) {
                    formatInfo.mAdaptiveFormats!!.add(YouTubeMediaFormat.from(format))
                }
            }

            if (videoInfo.getRegularFormats() != null) {
                formatInfo.mUrlFormats = ArrayList()

                for (format in videoInfo.getRegularFormats()!!) {
                    formatInfo.mUrlFormats!!.add(YouTubeMediaFormat.from(format))
                }
            }

            val videoDetails = videoInfo.getVideoDetails()

            if (videoDetails != null) {
                formatInfo.mLengthSeconds = videoDetails.getLengthSeconds()
                formatInfo.mVideoId = videoDetails.getVideoId()
                formatInfo.mViewCount = videoDetails.getViewCount()
                formatInfo.mTitle = videoDetails.getTitle()
                formatInfo.mDescription = videoDetails.getShortDescription()
                formatInfo.mChannelId = videoDetails.getChannelId()
                formatInfo.mAuthor = videoDetails.getAuthor()
                formatInfo.mIsLive = videoDetails.isLive()
                formatInfo.mIsLiveContent = videoDetails.isLiveContent()
                formatInfo.mIsLiveDvrDisabled = videoDetails.isLiveDvrDisabled()
                formatInfo.mIsLowLatencyLiveStream = videoDetails.isLowLatencyLiveStream()
            }

            formatInfo.mDashManifestUrl = videoInfo.getDashManifestUrl()
            formatInfo.mHlsManifestUrl = videoInfo.getHlsManifestUrl()
            // BEGIN Tracking params
            formatInfo.mEventId = videoInfo.getEventId()
            formatInfo.mVisitorMonitoringData = videoInfo.getVisitorMonitoringData()
            formatInfo.mOfParam = videoInfo.getOfParam()
            // END Tracking params
            formatInfo.mStoryboardSpec = videoInfo.getStoryboardSpec()
            formatInfo.mIsUnplayable = videoInfo.isUnplayable() && !formatInfo.containsUrlFormats()
            formatInfo.mIsAuth = videoInfo.isAuth()
            formatInfo.mIsUnknownError = videoInfo.isUnknownRestricted()
            formatInfo.mPlayabilityReason = videoInfo.getPlayabilityStatus()
            formatInfo.mPlayabilityStatus = videoInfo.getPlayabilityStatusName()
            formatInfo.mIsStreamSeekable = videoInfo.isHfr() || videoInfo.isStreamSeekable()
            formatInfo.mStartTimestamp = videoInfo.getStartTimestamp()
            formatInfo.mUploadDate = videoInfo.getUploadDate()
            formatInfo.mStartTimeMs = videoInfo.getStartTimeMs()
            formatInfo.mStartSegmentNum = videoInfo.getStartSegmentNum()
            formatInfo.mStartSegmentTimeUs = videoInfo.getStartSegmentTimeUs()
            formatInfo.mSegmentDurationUs = videoInfo.getSegmentDurationUs()
            formatInfo.mHasExtendedHlsFormats = videoInfo.hasExtendedHlsFormats()
            formatInfo.mLoudnessDb = videoInfo.getLoudnessDb()
            formatInfo.mPaidContentText = videoInfo.getPaidContentText()
            val endScreen = videoInfo.getEndScreen()
            formatInfo.mEndScreen = endScreen?.let { ArrayList<EndScreenItem>(it) }
            formatInfo.mVideoPlaybackUstreamerConfig = videoInfo.getVideoPlaybackUstreamerConfig()
            formatInfo.mServerAbrStreamingUrl = videoInfo.getServerAbrStreamingUrl()
            formatInfo.mPoToken = videoInfo.getPoToken()
            formatInfo.mVisitorCookie = videoInfo.getVisitorCookie()
            formatInfo.mClient = videoInfo.getClient()

            val captionTracks = videoInfo.getCaptionTracks()

            if (captionTracks != null) {
                formatInfo.mSubtitles = ArrayList()

                for (track in captionTracks) {
                    formatInfo.mSubtitles!!.add(YouTubeMediaSubtitle.from(track))
                }
            }

            return formatInfo
        }

        /**
         * How long the server gave a stream URL: its expire time less the time it was made (met), both the server's. -1 when it doesn't
         * say.
         */
        @JvmStatic
        fun getStreamsLifetimeMs(url: String?): Long {
            if (url == null) {
                return -1
            }

            val expire = EXPIRE_PATTERN.matcher(url)
            val made = MADE_PATTERN.matcher(url)

            if (!expire.find() || !made.find()) {
                return -1
            }

            return try {
                val lifetimeS = expire.group(1)!!.toLong() - made.group(1)!!.toLong()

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
        @JvmStatic
        fun isLiveCacheStale(isLive: Boolean, createdTimeMs: Long): Boolean {
            return isLive && System.currentTimeMillis() - createdTimeMs >= LIVE_CACHE_MS
        }

        /**
         * Played from now, streams that expire at this time (see #getStreamsExpireTimeMs) would expire before long (e.g. they were
         * fetched hours ago): the server would refuse them
         */
        @JvmStatic
        fun isStreamsExpiring(expireTimeMs: Long): Boolean {
            return expireTimeMs > 0 && System.currentTimeMillis() >= expireTimeMs - MediaItemFormatInfo.STREAMS_EXPIRE_MARGIN_MS
        }
    }

    private var mLengthSeconds: String? = null
    private var mTitle: String? = null
    private var mAuthor: String? = null
    private var mViewCount: String? = null
    private var mDescription: String? = null
    private var mVideoId: String? = null
    private var mChannelId: String? = null
    private var mIsLive: Boolean = false
    private var mIsLiveContent: Boolean = false
    private var mIsLiveDvrDisabled: Boolean = false
    private var mIsLowLatencyLiveStream: Boolean = false
    private var mIsStreamSeekable: Boolean = false
    private var mAdaptiveFormats: MutableList<MediaFormat>? = null
    private var mUrlFormats: MutableList<MediaFormat>? = null
    private var mSubtitles: MutableList<MediaSubtitle>? = null

    /**
     * Asked of another client (see #setSubtitles), set on the main thread while the player's fetch may read it: null for none
     */
    @Volatile
    private var mSetSubtitles: List<MediaSubtitle>? = null
    private var mDashManifestUrl: String? = null
    private var mHlsManifestUrl: String? = null
    private var mEventId: String? = null // used in tracking
    private var mVisitorMonitoringData: String? = null // used in tracking
    private var mOfParam: String? = null // used in tracking
    private var mStoryboardSpec: String? = null
    private var mIsUnplayable: Boolean = false
    private var mPlayabilityReason: String? = null
    private var mPlayabilityStatus: String? = null
    private var mStartTimestamp: String? = null
    private var mUploadDate: String? = null
    private var mStartTimeMs: Long = 0
    private var mStartSegmentNum: Int = 0
    private var mStartSegmentTimeUs: Long = -1
    private var mSegmentDurationUs: Int = 0
    private var mHasExtendedHlsFormats: Boolean = false
    private var mLoudnessDb: Float = 0f
    private var mContainsAdaptiveVideoFormats: Boolean = false
    private var mIsAuth: Boolean = false
    private var mIsSynced: Boolean = false
    private var mIsUnknownError: Boolean = false
    private var mPaidContentText: String? = null
    private var mEndScreen: List<EndScreenItem>? = null
    private var mClickTrackingParams: String? = null
    private var mVideoPlaybackUstreamerConfig: String? = null
    private var mServerAbrStreamingUrl: String? = null
    private var mPoToken: String? = null
    private var mVisitorCookie: String? = null
    private var mClient: AppClient? = null

    /**
     * On this device's clock: its streams' lifetime counts from here (see #getStreamsExpireTimeMs)
     */
    private val mCreatedTimeMs: Long = System.currentTimeMillis()

    override val adaptiveFormats: List<MediaFormat>? get() = mAdaptiveFormats

    override val urlFormats: List<MediaFormat>? get() = mUrlFormats

    override val subtitles: List<MediaSubtitle>? get() = mSetSubtitles ?: mSubtitles

    override fun setSubtitles(subtitles: List<MediaSubtitle>?) {
        mSetSubtitles = subtitles
    }

    override val lengthSeconds: String? get() {
        ensureLengthIsSet()

        return mLengthSeconds
    }

    override val title: String? get() = mTitle

    override val author: String? get() = mAuthor

    override val viewCount: String? get() = mViewCount

    override val description: String? get() = mDescription

    override val videoId: String? get() = mVideoId

    override val channelId: String? get() = mChannelId

    override val isLive: Boolean get() = mIsLive

    override val isLiveContent: Boolean get() = mIsLiveContent

    override val isLiveDvrDisabled: Boolean get() = mIsLiveDvrDisabled

    fun isLowLatencyStream(): Boolean = mIsLowLatencyLiveStream

    override fun containsMedia(): Boolean {
        return containsDashUrl() || containsHlsUrl() || containsAdaptiveVideoFormats() || containsUrlFormats()
    }

    override fun containsSabrFormats(): Boolean {
        return mContainsAdaptiveVideoFormats &&
                (mAdaptiveFormats!![0].formatType == MediaFormat.FORMAT_TYPE_SABR ||
                        (mServerAbrStreamingUrl != null && mVideoPlaybackUstreamerConfig != null))
    }

    override fun containsDashFormats(): Boolean {
        return mContainsAdaptiveVideoFormats && mAdaptiveFormats!![0].formatType == MediaFormat.FORMAT_TYPE_DASH
    }

    private fun containsAdaptiveVideoFormats(): Boolean {
        return mContainsAdaptiveVideoFormats
    }

    override fun containsHlsUrl(): Boolean = mHlsManifestUrl != null

    override fun containsDashUrl(): Boolean = mDashManifestUrl != null

    override fun containsUrlFormats(): Boolean = mUrlFormats != null

    override fun hasExtendedHlsFormats(): Boolean = mHasExtendedHlsFormats

    override val volumeLevel: Float get() {
        var result = 1.0f // the live loudness

        if (mLoudnessDb != 0f) {
            // Original tv web: Math.min(1, 10 ** (-loudnessDb / 20))
            // -5db...5db (0.7...1.4) Base formula: normalLevel*10^(-db/20)
            // Low test - R.E.M. and high test - Lindemann
            var normalLevel = Math.pow(10.0, (mLoudnessDb / 20.0f).toDouble()).toFloat()
            if (normalLevel > 1.95) { // don't normalize?
                // System of a Down - Lonely Day
                //normalLevel = 1.0f;
                normalLevel = 1.5f
            }
            // Calculate the result as subtract of the video volume and the max volume
            result = 2.0f - normalLevel
        }

        return result / 2
    }

    override val hlsManifestUrl: String? get() = mHlsManifestUrl

    override val dashManifestUrl: String? get() = mDashManifestUrl

    override fun createMpdStream(): InputStream? {
        return YouTubeMPDBuilder.from(this).build()
    }

    override fun createMpdStreamObservable(): io.reactivex.Observable<InputStream?> {
        return RxHelper.fromCallable(this::createMpdStream)
    }

    override fun createUrlList(): List<String>? {
        return YouTubeUrlListBuilder.from(this).buildUriList()
    }

    override fun createStoryboard(): MediaItemStoryboard? {
        val storyboardSpec = mStoryboardSpec ?: return null

        val storyParser = YouTubeStoryParser.from(storyboardSpec)
        storyParser.setSegmentDurationUs(segmentDurationUs)
        // TODO: need to calculate real segment shift for 60 hrs streams (e.g. euronews live)
        storyParser.setStartSegmentNum(startSegmentNum)
        val storyboard = storyParser.extractStory()

        return YouTubeMediaItemStoryboard.from(storyboard)
    }

    override val isUnplayable: Boolean get() = mIsUnplayable

    override val isAuth: Boolean get() = mIsAuth

    override val isSynced: Boolean get() = mIsSynced

    override val isUnknownError: Boolean get() = mIsUnknownError

    override val playabilityReason: String? get() = mPlayabilityReason

    override val playabilityStatus: String? get() = mPlayabilityStatus

    override val isStreamSeekable: Boolean get() = mIsStreamSeekable

    override val startTimestamp: String? get() = mStartTimestamp

    override val uploadDate: String? get() = mUploadDate

    override val startTimeMs: Long get() = mStartTimeMs

    override val startSegmentNum: Int get() = mStartSegmentNum

    override val startSegmentTimeUs: Long get() = mStartSegmentTimeUs

    override val segmentDurationUs: Int get() = mSegmentDurationUs

    override val paidContentText: String? get() = mPaidContentText

    override val endScreen: List<EndScreenItem>? get() = mEndScreen

    override val videoPlaybackUstreamerConfig: String? get() = mVideoPlaybackUstreamerConfig

    override val serverAbrStreamingUrl: String? get() = mServerAbrStreamingUrl

    override val createdTimeMs: Long get() = mCreatedTimeMs

    override val streamsExpireTimeMs: Long get() {
        val lifetimeMs = getStreamsLifetimeMs(getStreamsUrl())

        return if (lifetimeMs > 0) mCreatedTimeMs + lifetimeMs else 0
    }

    /**
     * Of a URL its streams are got by: SABR's, a format's or a manifest's
     */
    private fun getStreamsUrl(): String? {
        val serverAbrStreamingUrl = mServerAbrStreamingUrl

        if (serverAbrStreamingUrl != null) {
            return serverAbrStreamingUrl
        }

        for (formats in listOf(mAdaptiveFormats, mUrlFormats)) {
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

        return mDashManifestUrl ?: mHlsManifestUrl
    }

    override val poToken: String? get() = mPoToken

    override val visitorCookie: String? get() = mVisitorCookie

    override val clientInfo: MediaItemFormatInfo.ClientInfo get() = mClient!!

    override val eventId: String? get() = mEventId

    override val visitorMonitoringData: String? get() = mVisitorMonitoringData

    override val ofParam: String? get() = mOfParam

    override val clickTrackingParams: String? get() = mClickTrackingParams

    override fun setClickTrackingParams(clickTrackingParams: String?) {
        mClickTrackingParams = clickTrackingParams
    }

    /**
     * Format is used between multiple functions. Do a little cache.
     */
    override val isCacheActual: Boolean get() {
        // NOTE: Musical live streams are ciphered too!

        // Check app cipher first. It's not robust check (cipher may be updated not by us).
        // So, also check internal cache state.
        // Future translations (no media) should be polled constantly.
        return containsMedia() && AppService.instance().isPlayerCacheActual() && !PoTokenGate.isPotExpired(mClient!!) &&
                !isStreamsExpiring() && !isLiveCacheStale(mIsLive, mCreatedTimeMs)
    }

    private fun isStreamsExpiring(): Boolean {
        return isStreamsExpiring(streamsExpireTimeMs)
    }

    /**
     * Sync history data<br/>
     * Intended to merge signed and unsigned infos (no-playback fix)
     */
    override fun sync(formatInfo: MediaItemFormatInfo?) {
        mIsSynced = true

        if (formatInfo == null ||
            Helpers.anyNull(formatInfo.eventId, formatInfo.visitorMonitoringData, formatInfo.ofParam)
        ) {
            return
        }

        // Intended to merge signed and unsigned infos (no-playback fix)
        mEventId = formatInfo.eventId
        mVisitorMonitoringData = formatInfo.visitorMonitoringData
        mOfParam = formatInfo.ofParam
        mIsAuth = formatInfo.isAuth
    }

    /**
     * MPD file is not valid without duration
     */
    private fun ensureLengthIsSet() {
        if (mLengthSeconds != null) {
            return
        }

        // try to get duration from video url
        mLengthSeconds = extractDurationFromTrack()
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
        if (mAdaptiveFormats == null && mUrlFormats == null) {
            return null
        }

        var url: String? = null
        // mMP4Videos
        val videos: List<MediaFormat> = mAdaptiveFormats ?: mUrlFormats!!
        for (item in videos) {
            url = item.url
            break // get first item
        }
        val result = Helpers.runMultiMatcher(url, durationPattern1, durationPattern2)

        if (result == null) {
            //throw new IllegalStateException("Videos in the list doesn't have a duration. Content: " + mMP4Videos);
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
                mediaItem.setUrl(mediaItem.url + "&sq=7")
                //mediaItem.setInit("0-740");
                //mediaItem.setIndex("741-2296");
                //mediaItem.setClen("105557711");
            }
        }
    }
}
