package com.campsite1191.cove.media.youtubeapi.innertube.impl

import com.campsite1191.cove.media.googlecommon.common.helpers.ServiceHelper
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaFormat
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaItemFormatInfo
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaItemStoryboard
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaSubtitle
import com.campsite1191.cove.util.helpers.Helpers
import android.util.Log
import com.campsite1191.cove.util.querystringparser.UrlQueryString
import com.campsite1191.cove.util.querystringparser.UrlQueryStringFactory
import com.campsite1191.cove.util.coroutines.Coroutines
import com.campsite1191.cove.media.youtubeapi.app.AppService
import com.campsite1191.cove.media.youtubeapi.app.PoTokenGate
import com.campsite1191.cove.media.youtubeapi.common.helpers.AppClient
import com.campsite1191.cove.media.youtubeapi.formatbuilders.hlsbuilder.YouTubeUrlListBuilder
import com.campsite1191.cove.media.youtubeapi.formatbuilders.mpdbuilder.YouTubeMPDBuilder
import com.campsite1191.cove.media.youtubeapi.formatbuilders.storyboard.YouTubeStoryParser
import com.campsite1191.cove.media.youtubeapi.innertube.models.PlayerResult
import com.campsite1191.cove.media.youtubeapi.innertube.utils.getAdaptiveFormats
import com.campsite1191.cove.media.youtubeapi.innertube.utils.getDubTranscripts
import com.campsite1191.cove.media.youtubeapi.innertube.utils.getLegacyFormats
import com.campsite1191.cove.media.youtubeapi.innertube.utils.getLoudnessDb
import com.campsite1191.cove.media.youtubeapi.innertube.utils.getMergeCaptionTracks
import com.campsite1191.cove.media.youtubeapi.innertube.utils.getOriginalCaptionTracks
import com.campsite1191.cove.media.youtubeapi.innertube.utils.getPaidContentText
import com.campsite1191.cove.media.youtubeapi.innertube.utils.getPlayabilityDescription
import com.campsite1191.cove.media.youtubeapi.innertube.utils.getPlayabilityReason
import com.campsite1191.cove.media.youtubeapi.innertube.utils.getPlayabilityStatus
import com.campsite1191.cove.media.youtubeapi.innertube.utils.getServerAbrStreamingUrl
import com.campsite1191.cove.media.youtubeapi.innertube.utils.getStartTimestamp
import com.campsite1191.cove.media.youtubeapi.innertube.utils.getStoryboardSpec
import com.campsite1191.cove.media.youtubeapi.innertube.utils.getTrailerVideoId
import com.campsite1191.cove.media.youtubeapi.innertube.utils.getUploadDate
import com.campsite1191.cove.media.youtubeapi.innertube.utils.getVideoPlaybackUstreamerConfig
import com.campsite1191.cove.media.youtubeapi.innertube.utils.getWatchTimeUrl
import com.campsite1191.cove.media.youtubeapi.innertube.utils.isPlayableInEmbed
import com.campsite1191.cove.media.youtubeapi.service.data.YouTubeMediaItemFormatInfo
import com.campsite1191.cove.media.youtubeapi.service.data.YouTubeMediaItemStoryboard
import com.campsite1191.cove.media.youtubeapi.videoinfo.models.DashInfo
import com.campsite1191.cove.media.youtubeapi.videoinfo.models.VideoInfo
import com.campsite1191.cove.media.youtubeapi.videoinfo.models.VideoUrlHolder
import kotlinx.coroutines.flow.Flow
import java.io.InputStream
import java.util.regex.Pattern
import kotlin.math.pow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.first

private const val PARAM_EVENT_ID = "ei"
private const val PARAM_VM = "vm"
private const val PARAM_OF = "of"

private const val STATUS_OK = "OK"
private const val STATUS_UNPLAYABLE = "UNPLAYABLE"
private const val STATUS_ERROR = "ERROR"
private const val STATUS_OFFLINE = "LIVE_STREAM_OFFLINE"
private const val STATUS_LOGIN_REQUIRED = "LOGIN_REQUIRED"
private const val STATUS_AGE_CHECK_REQUIRED = "AGE_CHECK_REQUIRED"
private const val STATUS_AGE_VERIFICATION_REQUIRED = "AGE_VERIFICATION_REQUIRED"
private const val STATUS_CONTENT_CHECK_REQUIRED = "CONTENT_CHECK_REQUIRED"

internal data class MediaItemFormatInfoImpl(private val playerResult: PlayerResult): MediaItemFormatInfo {
    private val TAG = MediaItemFormatInfoImpl::class.simpleName
    private val durationPattern1 = Pattern.compile("dur=([^&]*)")
    private val durationPattern2 = Pattern.compile("/dur/([^/]*)")
    val sabrUrlHolder by lazy { VideoUrlHolder(playerResult.getServerAbrStreamingUrl()) }
    /**
     * On this device's clock: its streams' lifetime counts from here (see getStreamsExpireTimeMs)
     */
    override val createdTimeMs = System.currentTimeMillis()
    private val videoDetails by lazy { playerResult.videoDetails }
    private val _videoPlaybackUstreamerConfig by lazy { playerResult.getVideoPlaybackUstreamerConfig() }
    private val _clientInfo by lazy { AppClient.WEB } // TODO: replace with real innertube client
    private val _adaptiveFormats by lazy {
        playerResult.getAdaptiveFormats()?.map { MediaFormatImpl(it) }
    }
    private val _legacyFormats by lazy {
        playerResult.getLegacyFormats()?.map { MediaFormatImpl(it) }
    }
    private val _subtitles by lazy {
        val (original, originalAuto) = playerResult.getOriginalCaptionTracks()
        val dubTranscripts = playerResult.getDubTranscripts()
        // The very tracks: the translations are tracks of their own (see getMergeCaptionTracks)
        playerResult.getMergeCaptionTracks()?.map { track ->
            MediaSubtitleImpl(track, poToken, clientInfo, track === original, track === originalAuto,
                dubTranscripts.any { it === track })
        }
    }
    private val _hlsManifestUrl by lazy { playerResult.streamingData?.hlsManifestUrl }
    private val _dashManifestUrl by lazy { playerResult.streamingData?.dashManifestUrl }
    private val _lengthSeconds by lazy {
        videoDetails?.lengthSeconds ?: extractDurationFromTrack() // try to get duration from video url
    }
    private val _title by lazy { videoDetails?.title }
    private val _author by lazy { videoDetails?.author }
    private val _viewCount by lazy { videoDetails?.viewCount }
    private val _description by lazy { videoDetails?.shortDescription }
    private val _videoId by lazy { videoDetails?.videoId }
    private val _channelId by lazy { videoDetails?.channelId }
    private val _isLive by lazy { videoDetails?.isLive ?: false }
    private val _isLiveContent by lazy { videoDetails?.isLiveContent ?: false }
    private val _containsAdaptiveVideoFormats by lazy { containsAdaptiveVideoInfo() }
    private val _containsLegacyVideoFormats by lazy { containsLegacyVideoInfo() }
    private val _isAdaptiveFullHD by lazy { _adaptiveFormats?.let { it.isNotEmpty() && "1080p" == it.first().qualityLabel } ?: false }
    private val _hasExtendedHlsFormats by lazy {
        // Need upload date check?
        // Extended formats may not work up to 3 days after publication.
        !_isLive && _hlsManifestUrl != null && _isAdaptiveFullHD
    }
    private val _isExtendedHlsFormatsBroken by lazy {
        !_isLive && _hlsManifestUrl == null && _isAdaptiveFullHD
    }
    private val _loudnessDb by lazy { playerResult.getLoudnessDb() }
    private val _storyboardSpec by lazy { playerResult.getStoryboardSpec() }
    private val _trailerVideoId by lazy { playerResult.getTrailerVideoId() }
    private val _playabilityStatus by lazy { playerResult.getPlayabilityStatus() }
    private val _playabilityReason by lazy {
        Helpers.toString(ServiceHelper.createInfo(playerResult.getPlayabilityReason(), playerResult.getPlayabilityDescription()))
    }
    private val _isPlayableInEmbed by lazy { playerResult.isPlayableInEmbed() }
    private val _isUnplayable by lazy { isUnknownRestricted() || isVisibilityRestricted() || isAgeRestricted() || isPostLiveSabrOnly() }

    /**
     * Refused for the viewer's age (see VideoInfo#isAgeGated), AGE_VERIFICATION_REQUIRED too
     */
    fun isAgeGated(): Boolean = (playerResult.playabilityStatus?.desktopLegacyAgeGateReason ?: 0) > 0
            || _playabilityStatus == STATUS_AGE_VERIFICATION_REQUIRED

    /**
     * Why it's unplayable when its status doesn't say (see VideoInfo#getUnplayableCause)
     */
    fun getUnplayableCause(): String? = when {
        isUnknownRestricted() || isVisibilityRestricted() || isAgeRestricted() -> null
        isPostLiveSabrOnly() -> VideoInfo.UNPLAYABLE_POST_LIVE_SABR_ONLY
        else -> null
    }

    /**
     * A stream that ended minutes ago and isn't processed yet (see VideoInfo#isPostLiveSabrOnly)
     */
    private fun isPostLiveSabrOnly(): Boolean {
        val format = _adaptiveFormats?.firstOrNull() ?: return false

        return !_isLive && _isLiveContent && format.url == null && format.index == null
    }

    /**
     * Reason of unavailability unknown or we received a temporal ban
     */
    private val _isUnknownError by lazy { ServiceHelper.atLeastOneEquals(_playabilityStatus, STATUS_UNPLAYABLE) }
    private val _isHfr by lazy { _dashManifestUrl?.contains("/hfr/all") ?: false }
    private val _startTimestamp by lazy { playerResult.getStartTimestamp() }
    private val _uploadDate by lazy { playerResult.getUploadDate() }
    private val _paidContentText by lazy { playerResult.getPaidContentText() }
    private val _watchTimeUrl by lazy { playerResult.getWatchTimeUrl() }

    private var _segmentDurationUs: Int = 0
    private var _startTimeMs: Long = 0
    private var _startSegmentNum: Int = 0
    private var _startSegmentTimeUs: Long = -1
    private var _isStreamSeekable: Boolean = false

    private var _isSynced: Boolean = false
    private var _eventId: String? = null
    private var _visitorMonitoringData: String? = null
    private var _ofParam: String? = null
    private var _isAuth: Boolean = false

    private var _clickTrackingParams: String? = null

    private var _poToken: String? = null
    private var _visitorCookie: String? = null

    init {
        parseTrackingParams()
    }

    override val adaptiveFormats: List<MediaFormatImpl>? get() = _adaptiveFormats

    override val urlFormats: List<MediaFormatImpl>? get() = _legacyFormats

    /**
     * Asked of another client (see setSubtitles): null for none
     */
    @Volatile
    private var _setSubtitles: List<MediaSubtitle>? = null

    override val subtitles: List<MediaSubtitle>? get() = _setSubtitles ?: _subtitles

    override fun setSubtitles(subtitles: List<MediaSubtitle>?) {
        _setSubtitles = subtitles
    }

    override val hlsManifestUrl: String? get() = _hlsManifestUrl

    override val dashManifestUrl: String? get() = _dashManifestUrl

    /**
     * MPD file is not valid without duration
     */
    override val lengthSeconds: String? get() = _lengthSeconds

    override val title: String? get() = _title

    override val author: String? get() = _author

    override val viewCount: String? get() = _viewCount

    override val description: String? get() = _description

    override val videoId: String? get() = _videoId

    override val channelId: String? get() = _channelId

    override val isLive: Boolean get() = _isLive

    override val isLiveContent: Boolean get() = _isLiveContent

    // Only when the answer says so (see MediaItemFormatInfo#isLiveDvrDisabled)
    override val isLiveDvrDisabled get() = _isLive && videoDetails?.isLiveDvrEnabled == false

    override fun containsMedia() = containsDashUrl() || containsHlsUrl() || containsAdaptiveVideoFormats() || containsUrlFormats()

    override fun containsSabrFormats() = containsAdaptiveVideoFormats()
            && (adaptiveFormats?.firstOrNull()?.formatType == MediaFormat.FORMAT_TYPE_SABR
            || (serverAbrStreamingUrl != null && videoPlaybackUstreamerConfig != null))

    override fun containsDashFormats() = containsAdaptiveVideoFormats() && adaptiveFormats?.firstOrNull()?.formatType == MediaFormat.FORMAT_TYPE_DASH

    private fun containsAdaptiveVideoFormats() = _containsAdaptiveVideoFormats

    override fun containsHlsUrl() = _hlsManifestUrl != null

    override fun containsDashUrl() = _dashManifestUrl != null

    override fun containsUrlFormats() = _legacyFormats != null

    override fun hasExtendedHlsFormats(): Boolean = _hasExtendedHlsFormats

    override val volumeLevel: Float get() {
        var result = 1.0f // the live loudness
        
        if (_loudnessDb != 0f) {
            // Original tv web: Math.min(1, 10 ** (-loudnessDb / 20))
            // -5db...5db (0.7...1.4) Base formula: normalLevel*10^(-db/20)
            // Low test - R.E.M. and high test - Lindemann
            var normalLevel = 10.0.pow((_loudnessDb / 20.0f).toDouble()).toFloat()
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

    override fun createMpdStream(): InputStream? {
        return YouTubeMPDBuilder.from(this).build()
    }

    override fun createMpdStreamObservable(): Flow<InputStream?> {
        return Coroutines.fromCallable { createMpdStream() }
    }

    override fun createUrlList(): List<String>? {
        return YouTubeUrlListBuilder.from(this).buildUriList()
    }

    override fun createStoryboard(): MediaItemStoryboard? {
        if (_storyboardSpec == null) {
            return null
        }

        val storyParser = YouTubeStoryParser.from(_storyboardSpec)
        storyParser.setSegmentDurationUs(segmentDurationUs)

        // TODO: need to calculate real segment shift for 60 hrs streams (e.g. euronews live)
        storyParser.setStartSegmentNum(startSegmentNum)
        val storyboard = storyParser.extractStory()

        return YouTubeMediaItemStoryboard.from(storyboard)
    }

    override val isUnplayable: Boolean get() = _isUnplayable

    override val isSynced: Boolean get() = _isSynced

    override val isAuth: Boolean get() = _isAuth

    override val isUnknownError: Boolean get() = _isUnknownError

    override val playabilityReason: String? get() = _playabilityReason

    override val playabilityStatus: String? get() = _playabilityStatus

    override val isStreamSeekable: Boolean get() = _isHfr || _isStreamSeekable

    override val startTimestamp: String? get() = _startTimestamp

    override val uploadDate: String? get() = _uploadDate

    override val startTimeMs: Long get() = _startTimeMs

    override val startSegmentNum: Int get() = _startSegmentNum

    override val startSegmentTimeUs: Long get() = _startSegmentTimeUs

    override val segmentDurationUs: Int get() = _segmentDurationUs

    override val paidContentText: String? get() = _paidContentText

    override val videoPlaybackUstreamerConfig: String? get() = _videoPlaybackUstreamerConfig

    override val serverAbrStreamingUrl: String? get() = sabrUrlHolder.getUrl()

    override val streamsExpireTimeMs: Long get() {
        // Of a URL its streams are got by: SABR's, a format's or a manifest's
        val url = serverAbrStreamingUrl ?: adaptiveFormats?.firstNotNullOfOrNull { it.url }
            ?: urlFormats?.firstNotNullOfOrNull { it.url } ?: dashManifestUrl ?: hlsManifestUrl
        val lifetimeMs = YouTubeMediaItemFormatInfo.getStreamsLifetimeMs(url)

        return if (lifetimeMs > 0) createdTimeMs + lifetimeMs else 0
    }

    override val poToken: String? get() = _poToken

    fun setPoToken(poToken: String?) {
        _poToken = poToken
    }

    override val visitorCookie: String? get() = _visitorCookie

    fun setVisitorCookie(cookie: String?) {
        _visitorCookie = cookie
    }

    override val clientInfo: AppClient get() = _clientInfo

    override val eventId: String? get() = _eventId

    override val visitorMonitoringData: String? get() = _visitorMonitoringData

    override val ofParam: String? get() = _ofParam

    override val clickTrackingParams: String? get() = _clickTrackingParams

    override fun setClickTrackingParams(clickTrackingParams: String?) {
        _clickTrackingParams = clickTrackingParams
    }

    /**
     * Format is used between multiple functions. Do a little cache.
     */
    override val isCacheActual: Boolean get() {
        // NOTE: Musical live streams are ciphered too!

        // Check app cipher first. It's not robust check (cipher may be updated not by us).
        // So, also check internal cache state.
        // Future translations (no media) should be polled constantly.

        return containsMedia() && AppService.instance().isPlayerCacheActual() && !PoTokenGate.isPotExpired(clientInfo)
                && !YouTubeMediaItemFormatInfo.isStreamsExpiring(streamsExpireTimeMs)
                && !YouTubeMediaItemFormatInfo.isLiveCacheStale(_isLive, createdTimeMs)
    }

    /**
     * Sync history data<br></br>
     * Intended to merge signed and unsigned infos (no-playback fix)
     */
    override fun sync(formatInfo: MediaItemFormatInfo?) {
        _isSynced = true

        if (formatInfo == null || Helpers.anyNull(formatInfo.eventId, formatInfo.visitorMonitoringData, formatInfo.ofParam)) {
            return
        }

        // Intended to merge signed and unsigned infos (no-playback fix)
        _eventId = formatInfo.eventId
        _visitorMonitoringData = formatInfo.visitorMonitoringData
        _ofParam = formatInfo.ofParam
        _isAuth = formatInfo.isAuth
    }

    /**
     * Sync live data
     */
    fun sync(dashInfo: DashInfo?) {
        if (dashInfo == null) {
            return
        }

        _segmentDurationUs = dashInfo.getSegmentDurationUs()
        _startTimeMs = dashInfo.getStartTimeMs()
        _startSegmentNum = dashInfo.getStartSegmentNum()
        _startSegmentTimeUs = dashInfo.getStartSegmentTimeUs()
        _isStreamSeekable = dashInfo.isSeekable()
    }

    /**
     * Extracts time from video url (if present).
     * Url examples:
     * <br></br>
     * "http://example.com?dur=544.99&key=val&key2=val2"
     * <br></br>
     * "http://example.com/dur/544.99/key/val/key2/val2"
     *
     * @return duration as string
     */
    private fun extractDurationFromTrack(): String? {
        if (_adaptiveFormats == null && _legacyFormats == null) {
            return null
        }

        var url: String? = null
        // mMP4Videos
        val videos: List<MediaFormat> = _adaptiveFormats ?: _legacyFormats ?: return null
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

    private fun containsAdaptiveVideoInfo(): Boolean {
        return _adaptiveFormats
            ?.any { it.mimeType?.startsWith("video/") == true }
            ?: false
    }

    private fun containsLegacyVideoInfo(): Boolean {
        return _legacyFormats
            ?.any { it.mimeType?.startsWith("video/") == true }
            ?: false
    }

    private fun isRent(): Boolean {
        return _isUnplayable && _trailerVideoId != null
    }

    /**
     * Video cannot be embedded
     */
    private fun isEmbedRestricted() = !_isPlayableInEmbed

    /**
     * Reason of unavailability unknown or we received a temporal ban
     */
    private fun isUnknownRestricted(): Boolean {
        return ServiceHelper.atLeastOneEquals(_playabilityStatus, STATUS_UNPLAYABLE)
    }

    /**
     * Removed or hidden by the user
     */
    private fun isVisibilityRestricted(): Boolean {
        return ServiceHelper.atLeastOneEquals(_playabilityStatus, STATUS_ERROR)
    }

    /**
     * Age restricted video. AGE_VERIFICATION_REQUIRED too, as VideoInfo#isAgeRestricted (RFH1606Q #75).
     */
    private fun isAgeRestricted(): Boolean {
        return ServiceHelper.atLeastOneEquals(
            _playabilityStatus,
            STATUS_LOGIN_REQUIRED,
            STATUS_AGE_CHECK_REQUIRED,
            STATUS_AGE_VERIFICATION_REQUIRED,
            STATUS_CONTENT_CHECK_REQUIRED
        )
    }

    private fun parseTrackingParams() {
        val parseDone = _eventId != null || _visitorMonitoringData != null

        if (!parseDone && _watchTimeUrl != null) {
            val queryString: UrlQueryString = UrlQueryStringFactory.parse(_watchTimeUrl)

            _eventId = queryString.get(PARAM_EVENT_ID)
            _visitorMonitoringData = queryString.get(PARAM_VM)
            _ofParam = queryString.get(PARAM_OF)
        }
    }

}