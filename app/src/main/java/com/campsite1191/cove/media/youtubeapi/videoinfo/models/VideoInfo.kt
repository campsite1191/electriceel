package com.campsite1191.cove.media.youtubeapi.videoinfo.models

import com.campsite1191.cove.media.googlecommon.common.helpers.ServiceHelper
import com.campsite1191.cove.media.googlecommon.common.helpers.YouTubeHelper
import com.campsite1191.cove.media.googlecommon.common.models.V2.TextItem
import com.campsite1191.cove.media.youtubeapi.common.helpers.AppClient
import com.campsite1191.cove.media.youtubeapi.videoinfo.models.formats.AdaptiveVideoFormat
import com.campsite1191.cove.media.youtubeapi.videoinfo.models.formats.RegularVideoFormat
import com.campsite1191.cove.util.helpers.Helpers
import com.campsite1191.cove.util.querystringparser.UrlQueryStringFactory
import java.util.Locale
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder

@Serializable(with = VideoInfo.JsonSerializer2::class)
class VideoInfo {
    companion object {
        private const val PARAM_EVENT_ID = "ei"
        private const val PARAM_VM = "vm"
        private const val PARAM_OF = "of"
        private const val STATUS_OK = "OK"

        /**
         * Of an unplayable one whose status doesn't say why (see #getUnplayableCause, #isPostLiveSabrOnly)
         */
        const val UNPLAYABLE_POST_LIVE_SABR_ONLY = "post_live_sabr_only"
        private const val STATUS_UNPLAYABLE = "UNPLAYABLE"
        private const val STATUS_ERROR = "ERROR"
        private const val STATUS_OFFLINE = "LIVE_STREAM_OFFLINE"
        private const val STATUS_LOGIN_REQUIRED = "LOGIN_REQUIRED"
        private const val STATUS_AGE_CHECK_REQUIRED = "AGE_CHECK_REQUIRED"
        private const val STATUS_AGE_VERIFICATION_REQUIRED = "AGE_VERIFICATION_REQUIRED"
        private const val STATUS_CONTENT_CHECK_REQUIRED = "CONTENT_CHECK_REQUIRED"

        /**
         * The offer of a video only the channel's members watch, now or before everyone else (members only, members first), to an account
         * that isn't one: "Join this channel…"
         */
        private const val OFFER_MEMBERS = "sponsors_only_video"
    }

    private var mRegularFormats: MutableList<RegularVideoFormat>? = null

    private var mAdaptiveFormats: MutableList<AdaptiveVideoFormat>? = null

    private var mRestrictedFormats: MutableList<AdaptiveVideoFormat>? = null

    private var mCaptionTracks: MutableList<CaptionTrack>? = null

    private var mTranslationLanguages: List<TranslationLanguage>? = null

    private var mHlsManifestUrl: String? = null

    private var mVideoStatsWatchTimeUrl: String? = null

    private var mDashManifestUrl: String? = null

    private var mVideoDetails: VideoDetails? = null

    private var mPlaybackUrl: String? = null

    private var mWatchTimeUrl: String? = null

    private var mPlayabilityStatus: String? = null

    private var mPlayabilityReason: String? = null

    private var mIsPlayableInEmbed = false

    private var mPlayabilityDescription: TextItem? = null

    /**
     * Of one refused for the viewer's age: why (1 seen). Not translated, unlike the reason, and not in a bot check's answer, which has
     * the same status (LOGIN_REQUIRED).
     */
    private var mAgeGateReason = 0

    private var mStoryboardSpec: String? = null

    private var mTrailerVideoId: String? = null

    /**
     * Of what the video is sold with, when it isn't played: [OFFER_MEMBERS] for a members' one. Not translated, unlike the reason.
     */
    private var mOfferId: String? = null

    private var mStartTimestamp: String? = null

    private var mUploadDate: String? = null

    private var mLoudnessDb = 0f

    private var mPaidContentText: TextItem? = null

    private var mServerAbrStreamingUrl: String? = null // SABR format url

    private var mVideoPlaybackUstreamerConfig: String? = null // SABR config

    private var mEndScreenElements: MutableList<EndScreenElement>? = null

    // Set when the response has an end screen, even one without cards
    private var mEndScreenStartMs: String? = null

    // Values used in tracking actions
    private var mEventId: String? = null
    private var mVisitorMonitoringData: String? = null
    private var mOfParam: String? = null

    private var mStartTimeMs = 0L
    private var mStartSegmentNum = 0
    private var mStartSegmentTimeUs = -1L
    private var mSegmentDurationUs = 0
    private var mIsStreamSeekable = false
    private var mMergedCaptionTracks: MutableList<CaptionTrack>? = null
    private var mIsAuth = false
    private var mPoToken: String? = null
    private var mVisitorCookie: String? = null
    private var mClient: AppClient? = null

    /**
     * The client playback nonce its request went with (see VideoInfoService#keepPlaybackNonce)
     */
    private var mPlaybackNonce: String? = null
    private var mUrlHolder: VideoUrlHolder? = null

    fun getAdaptiveFormats(): List<AdaptiveVideoFormat>? {
        return mAdaptiveFormats
    }

    fun getRegularFormats(): List<RegularVideoFormat>? {
        return mRegularFormats
    }

    fun getRestrictedFormats(): List<AdaptiveVideoFormat>? {
        return mRestrictedFormats
    }

    fun getHlsManifestUrl(): String? {
        return mHlsManifestUrl
    }

    fun getVideoStatsWatchTimeUrl(): String? {
        return mVideoStatsWatchTimeUrl
    }

    fun getCaptionTracks(): List<CaptionTrack>? {
        return mergeCaptionTracks()
    }

    fun setCaptionTracks(tracks: MutableList<CaptionTrack>?) {
        mMergedCaptionTracks = tracks
    }

    fun getTranslationLanguages(): List<TranslationLanguage>? {
        return mTranslationLanguages
    }

    fun setTranslationLanguages(translationLanguages: List<TranslationLanguage>?) {
        mTranslationLanguages = translationLanguages
    }

    fun getDashManifestUrl(): String? {
        return mDashManifestUrl
    }

    fun setDashManifestUrl(dashManifestUrl: String?) {
        mDashManifestUrl = dashManifestUrl
    }

    fun setHlsManifestUrl(hlsManifestUrl: String?) {
        mHlsManifestUrl = hlsManifestUrl
    }

    fun setStoryboardSpec(storyboardSpec: String?) {
        mStoryboardSpec = storyboardSpec
    }

    fun getVideoDetails(): VideoDetails? {
        return mVideoDetails
    }

    fun getEventId(): String? {
        parseTrackingParams()

        return mEventId
    }

    fun getVisitorMonitoringData(): String? {
        parseTrackingParams()

        return mVisitorMonitoringData
    }

    fun getOfParam(): String? {
        parseTrackingParams()

        return mOfParam
    }

    fun getPlaybackUrl(): String? {
        return mPlaybackUrl
    }

    fun getWatchTimeUrl(): String? {
        return mWatchTimeUrl
    }

    fun isRent(): Boolean {
        return isUnplayable() && getTrailerVideoId() != null
    }

    fun isUnplayable(): Boolean {
        return isUnknownRestricted() || isVisibilityRestricted() || isAgeRestricted() || isPostLiveSabrOnly()
    }

    /**
     * Why it's unplayable when its status doesn't say (OK): the check that judged it so. Null when the status says it, or it's
     * playable.
     */
    fun getUnplayableCause(): String? {
        if (isUnknownRestricted() || isVisibilityRestricted() || isAgeRestricted()) {
            return null
        }

        return if (isPostLiveSabrOnly()) UNPLAYABLE_POST_LIVE_SABR_ONLY else null
    }

    /**
     * A stream that ended minutes ago and isn't processed yet: its formats are only the SABR URL's, still the live stream's segments
     * (no index range). Neither a live stream for SABR (the player's live timeline) nor a video (no segment durations): untried, so
     * another client's answer is taken, as for any SABR-only answer of a live or finished stream before 2026-11-15. A finished
     * stream's (an index range, seen up to 12 h long and 4 h after its end) and a live one's play over SABR.
     */
    private fun isPostLiveSabrOnly(): Boolean {
        if (isLive() || !isLiveContent() || mAdaptiveFormats == null || mAdaptiveFormats!!.isEmpty()) {
            return false
        }

        val format = mAdaptiveFormats!![0]

        return format.isBroken() && format.getIndex() == null
    }

    /**
     * Video cannot be embedded
     */
    fun isEmbedRestricted(): Boolean {
        return !mIsPlayableInEmbed
    }

    /**
     * Reason of unavailability unknown or we received a temporal ban
     */
    fun isUnknownRestricted(): Boolean {
        return ServiceHelper.atLeastOneEquals(mPlayabilityStatus, STATUS_UNPLAYABLE)
    }

    /**
     * Only the channel's members watch it, and the account isn't one (or the client didn't send it): no client plays it then
     */
    fun isMembersOnly(): Boolean {
        return OFFER_MEMBERS == mOfferId
    }

    /**
     * Refused for the viewer's age (the account's, or none signed in): it won't play for them in a while either. Unlike
     * #isAgeRestricted, not a bot check (see #mAgeGateReason). AGE_VERIFICATION_REQUIRED too: the account's age isn't verified, which
     * no client changes (RFH1606Q #75, see #isAgeRestricted).
     */
    fun isAgeGated(): Boolean {
        return mAgeGateReason > 0 || STATUS_AGE_VERIFICATION_REQUIRED == mPlayabilityStatus
    }

    /**
     * Removed or hidden by the user
     */
    fun isVisibilityRestricted(): Boolean {
        return ServiceHelper.atLeastOneEquals(mPlayabilityStatus, STATUS_ERROR)
    }

    /**
     * The client refused it unless signed in: the video's age, or the session itself (e.g. "Sign in to confirm you're not a bot")
     */
    fun isLoginRequired(): Boolean {
        return STATUS_LOGIN_REQUIRED == mPlayabilityStatus
    }

    /**
     * Age restricted video. AGE_VERIFICATION_REQUIRED was taken for a playable answer with no formats: the fetch asked no other client,
     * and the app reloaded the video every 30 s (RFH1606Q #75 P7xnBdx70GU).
     */
    fun isAgeRestricted(): Boolean {
        return ServiceHelper.atLeastOneEquals(mPlayabilityStatus, STATUS_LOGIN_REQUIRED, STATUS_AGE_CHECK_REQUIRED,
            STATUS_AGE_VERIFICATION_REQUIRED, STATUS_CONTENT_CHECK_REQUIRED)
    }

    fun isExtendedHlsFormatsBroken(): Boolean {
        return !isLive() && getHlsManifestUrl() == null && isAdaptiveFullHD()
    }

    /**
     * Its adaptive formats have no URL of their own: they're streamed by SABR (see YouTubeMediaFormat#from), never as DASH, which the
     * app plays when the first one has one (see YouTubeMediaItemFormatInfo#containsDashFormats)
     */
    fun isSabrFormats(): Boolean {
        return mAdaptiveFormats != null && mAdaptiveFormats!!.isNotEmpty() && mAdaptiveFormats!![0].isBroken()
    }

    // public fun hasExtendedHlsFormats(): Boolean {
    //    if (!isLive() && getHlsManifestUrl() != null && isAdaptiveFullHD()) {
    //        long uploadTimeMs = DateHelper.toUnixTimeMs(getUploadDate());
    //        // Extended formats may not work during 3 days after publication
    //        return uploadTimeMs > 0 && System.currentTimeMillis() - uploadTimeMs > 4*24*60*60*1_000;
    //    }
    //
    //    return false;
    // }

    fun hasExtendedHlsFormats(): Boolean {
        // Need upload date check?
        // Extended formats may not work up to 3 days after publication.
        return !isLive() && getHlsManifestUrl() != null && isAdaptiveFullHD()
    }

    fun containsAdaptiveVideoInfo(): Boolean {
        if (getAdaptiveFormats() == null || isPostLiveSabrOnly()) {
            return false
        }

        var result = false

        for (format in getAdaptiveFormats()!!) {
            val mimeType = format.getMimeType()
            if (mimeType != null && mimeType.startsWith("video/")) {
                result = true
                break
            }
        }

        return result
    }

    fun containsRegularVideoInfo(): Boolean {
        if (getRegularFormats() == null) {
            return false
        }

        var result = false

        for (format in getRegularFormats()!!) {
            val mimeType = format.getMimeType()
            if (mimeType != null && mimeType.startsWith("video/")) {
                result = true
                break
            }
        }

        return result
    }

    fun isStoryboardBroken(): Boolean {
        return !isLive() && getStoryboardSpec() == null && (containsAdaptiveVideoInfo() || containsRegularVideoInfo())
    }

    fun isLive(): Boolean {
        return getVideoDetails() != null && getVideoDetails()!!.isLive()
    }

    fun isLiveContent(): Boolean {
        return getVideoDetails() != null && getVideoDetails()!!.isLiveContent()
    }

    /**
     * A live stream with nothing the player plays it from: no HLS or DASH manifest and no formats, whatever its playability says
     */
    fun hasNoLiveMedia(): Boolean {
        return isLive() && getHlsManifestUrl() == null && getDashManifestUrl() == null && Helpers.isNullOrEmpty(getRegularFormats())
                && Helpers.isNullOrEmpty(getAdaptiveFormats())
    }

    fun hasSubtitles(): Boolean {
        return mCaptionTracks != null
    }

    fun getPlayabilityStatus(): String? {
        return Helpers.toString(ServiceHelper.createInfo(mPlayabilityReason, mPlayabilityDescription))
    }

    /**
     * E.g. OK, LOGIN_REQUIRED or UNPLAYABLE. Why, as the user is shown it, is [getPlayabilityStatus].
     */
    fun getPlayabilityStatusName(): String? {
        return mPlayabilityStatus
    }

    fun getStoryboardSpec(): String? {
        return mStoryboardSpec
    }

    fun getTrailerVideoId(): String? {
        return mTrailerVideoId
    }

    fun getStartTimestamp(): String? {
        return mStartTimestamp
    }

    fun getUploadDate(): String? {
        return mUploadDate
    }

    fun getStartTimeMs(): Long {
        return mStartTimeMs
    }

    fun getStartSegmentNum(): Int {
        return mStartSegmentNum
    }

    fun getSegmentDurationUs(): Int {
        return mSegmentDurationUs
    }

    /**
     * See DashInfo#getStartSegmentTimeUs
     */
    fun getStartSegmentTimeUs(): Long {
        return mStartSegmentTimeUs
    }

    fun getLoudnessDb(): Float {
        return mLoudnessDb
    }

    fun isStreamSeekable(): Boolean {
        return mIsStreamSeekable
    }

    fun isHfr(): Boolean {
        return mDashManifestUrl != null && mDashManifestUrl!!.contains("/hfr/all")
    }

    fun getPaidContentText(): String? {
        return if (mPaidContentText != null) Helpers.toString(mPaidContentText!!.getText()) else null
    }

    fun getServerAbrStreamingUrl(): String? {
        return getUrlHolder().getUrl()
    }

    fun getVideoPlaybackUstreamerConfig(): String? {
        return mVideoPlaybackUstreamerConfig
    }

    /**
     * The cards over the end of the video. A web client and the TV one send them whenever the video has them (TV without the links,
     * which it can't open): their response without them means none (empty). Another client's (e.g. iOS) without them tells nothing
     * (null): they're asked of the web client apart (see VideoInfoService#getEndScreen).
     */
    fun getEndScreen(): List<EndScreenElement>? {
        if (mEndScreenElements != null) {
            return mEndScreenElements
        }

        if (mEndScreenStartMs != null || isEndScreenClient(mClient)) {
            return ArrayList()
        }

        return null
    }

    /**
     * Sends the end screen whenever the video has one: seen of TV (7.x) on the emulator, 2026-11-13
     */
    private fun isEndScreenClient(client: AppClient?): Boolean {
        return client != null && (client.isWebClient || client == AppClient.TV || client == AppClient.TV_LEGACY)
    }

    /**
     * Sync live data. Not from one whose segment duration is 0 or less: it tells no start, and its start segment's number divided by
     * it (RFH1606Q #28, an ArithmeticException that failed the fetch). As with none, the live stream's start isn't known then (see
     * VideoInfoService#applyLiveStartFix).
     */
    fun sync(dashInfo: DashInfo?) {
        if (dashInfo == null || dashInfo.getSegmentDurationUs() <= 0) {
            return
        }

        mSegmentDurationUs = dashInfo.getSegmentDurationUs()
        mStartTimeMs = dashInfo.getStartTimeMs()
        mStartSegmentNum = dashInfo.getStartSegmentNum()
        mStartSegmentTimeUs = dashInfo.getStartSegmentTimeUs()
        mIsStreamSeekable = dashInfo.isSeekable()
    }

    fun setAuth(auth: Boolean) {
        mIsAuth = auth
    }

    fun isAuth(): Boolean {
        return mIsAuth
    }

    private fun parseTrackingParams() {
        val parseDone = mEventId != null || mVisitorMonitoringData != null

        if (!parseDone && mWatchTimeUrl != null) {
            val queryString = UrlQueryStringFactory.parse(mWatchTimeUrl)

            mEventId = queryString.get(PARAM_EVENT_ID)
            mVisitorMonitoringData = queryString.get(PARAM_VM)
            mOfParam = queryString.get(PARAM_OF)
        }
    }

    private fun mergeCaptionTracks(): MutableList<CaptionTrack>? {
        if (mMergedCaptionTracks == null) {
            mMergedCaptionTracks = mCaptionTracks
            // Of the video's own tracks: before the translations are added to them
            markOriginalTrack(mCaptionTracks)

            if (!Helpers.isNullOrEmpty(mTranslationLanguages) && !Helpers.isNullOrEmpty(mCaptionTracks)) {
                val originTrack = findOriginTrack(mCaptionTracks!!)
                val ownLanguages = getOwnAutoLanguages(mCaptionTracks!!, originTrack)
                for (language in mTranslationLanguages!!) {
                    // To a language the video has its auto-generated subtitles in: the same subtitles again in that list, a second
                    // "Russian" (the origin's very URL, see TranslatedCaptionTrack#getBaseUrl) or "English" (a dub's transcript)
                    val languageCode = language.languageCode

                    if (languageCode != null && ownLanguages.contains(languageCode.lowercase(Locale.ROOT))) {
                        continue
                    }

                    mMergedCaptionTracks!!.add(TranslatedCaptionTrack(originTrack, language))
                }
            }
        }

        return mMergedCaptionTracks
    }

    /**
     * The languages, in lower case, of the video's own auto-generated subtitles (e.g. a dub's transcript) and of the track the
     * translations are made from (see findOriginTrack): the auto-generated subtitles list has them already
     */
    private fun getOwnAutoLanguages(captionTracks: List<CaptionTrack>, originTrack: CaptionTrack?): MutableSet<String> {
        val result = HashSet<String>()

        for (track in captionTracks) {
            if ((track === originTrack || track.isAutogenerated()) && track.getLanguageCode() != null) {
                result.add(track.getLanguageCode()!!.lowercase(Locale.ROOT))
            }
        }

        return result
    }

    /**
     * We need auto sub because the lang param doesn't contain country name (e.g. en instead of en-US)<br></br>
     * This needed to exclude already translated tracks later in [TranslatedCaptionTrack]<br></br>
     * Auto-dubbed videos have an extra auto sub per dub (e.g. a.de-DE for the de-DE.10 audio), sorted by the localized name
     * Skipped or the translations will be made from the dub transcript
     */
    private fun findOriginTrack(captionTracks: List<CaptionTrack>): CaptionTrack {
        val result = findOwnAutoTrack(captionTracks)

        if (result != null) {
            return result
        }

        // A dub's, when the video's own audio has none
        for (track in captionTracks) {
            if (track.isAutogenerated()) {
                return track
            }
        }

        return captionTracks[0]
    }

    /**
     * The auto-generated captions of the video's own audio, not of a dub's (see findOriginTrack): in the language it was made in. Null
     * for none.
     */
    private fun findOwnAutoTrack(captionTracks: List<CaptionTrack>): CaptionTrack? {
        val dubbedLanguages = getAutoDubbedLanguages()

        for (track in captionTracks) {
            if (track.isAutogenerated() && !track.isDubTranscript() && !Helpers.containsIgnoreCase(dubbedLanguages, track.getLanguageCode())) {
                return track
            }
        }

        return null
    }

    /**
     * The video's subtitles in the language it was made in, marked: its uploaded ones in the language of its own auto-generated ones,
     * else those (see CaptionTrack#isOriginal); its auto-generated ones, else the uploaded ones (see CaptionTrack#isOriginalAuto). With
     * no auto-generated ones, the uploaded ones in the language of its original audio track (see YouTubeHelper#getOriginalAudioLang).
     * None marked when the language isn't known.
     */
    private fun markOriginalTrack(captionTracks: List<CaptionTrack>?) {
        if (Helpers.isNullOrEmpty(captionTracks)) {
            return
        }

        val autoTrack = findOwnAutoTrack(captionTracks!!)
        val language = if (autoTrack != null && autoTrack.getLanguageCode() != null) autoTrack.getLanguageCode() else getOriginalAudioLanguage()
        val uploadedTrack = findUploadedTrack(captionTracks, language)
        val original = uploadedTrack ?: autoTrack
        val originalAuto = autoTrack ?: uploadedTrack

        original?.setOriginal(true)
        originalAuto?.setOriginalAuto(true)
    }

    /**
     * The uploaded subtitles in the language: of the same code first (e.g. "en-GB" over "en" for "en-GB"), else the first of the
     * language. Null for none.
     */
    private fun findUploadedTrack(captionTracks: List<CaptionTrack>, language: String?): CaptionTrack? {
        if (language == null) {
            return null
        }

        var sameLanguage: CaptionTrack? = null

        for (track in captionTracks) {
            if (track.isAutogenerated() || track is TranslatedCaptionTrack) {
                continue
            }

            if (language.equals(track.getLanguageCode(), ignoreCase = true)) {
                return track
            }

            if (sameLanguage == null && YouTubeHelper.isSameLanguage(language, track.getLanguageCode())) {
                sameLanguage = track
            }
        }

        return sameLanguage
    }

    /**
     * Of the audio track the video was made with, when it has more than one (e.g. "ru" of "ru.4"): null when it has one, or none is
     * told original
     */
    private fun getOriginalAudioLanguage(): String? {
        if (mAdaptiveFormats == null) {
            return null
        }

        for (format in mAdaptiveFormats!!) {
            val language = YouTubeHelper.getOriginalAudioLang(format.getAudioTrackId())

            if (language != null) {
                return language
            }
        }

        return null
    }

    private fun getAutoDubbedLanguages(): MutableList<String> {
        val result = ArrayList<String>()

        if (mAdaptiveFormats == null) {
            return result
        }

        for (format in mAdaptiveFormats!!) {
            val audioTrackId = format.getAudioTrackId()

            if (format.isAutoDubbed() && audioTrackId != null) {
                result.add(YouTubeHelper.extractLang(audioTrackId))
            }
        }

        return result
    }

    private fun isAdaptiveFullHD(): Boolean {
        return getAdaptiveFormats() != null && getAdaptiveFormats()!!.isNotEmpty() && "1080p" == getAdaptiveFormats()!![0].getQualityLabel()
    }

    fun getPoToken(): String? {
        return mPoToken
    }

    fun setPoToken(poToken: String?) {
        mPoToken = poToken
    }

    fun getVisitorCookie(): String? {
        return mVisitorCookie
    }

    fun setVisitorCookie(cookie: String?) {
        mVisitorCookie = cookie
    }

    fun getClient(): AppClient? {
        return mClient
    }

    fun setClient(client: AppClient?) {
        mClient = client
    }

    fun getPlaybackNonce(): String? {
        return mPlaybackNonce
    }

    fun setPlaybackNonce(nonce: String?) {
        mPlaybackNonce = nonce
    }

    fun getUrlHolder(): VideoUrlHolder {
        if (mUrlHolder == null) {
            mUrlHolder = VideoUrlHolder(mServerAbrStreamingUrl, null, null)
        }

        return mUrlHolder!!
    }

    @Serializable
    internal data class JsonWire(
            val streamingData: JsonWireStreamingData? = null,
            val captions: JsonWireCaptions? = null,
            val playbackTracking: JsonWirePlaybackTracking? = null,
            val videoDetails: VideoDetails? = null,
            val playabilityStatus: JsonWirePlayabilityStatus? = null,
            val storyboards: JsonWireStoryboards? = null,
            val microformat: JsonWireMicroformat? = null,
            val playerConfig: JsonWirePlayerConfig? = null,
            val paidContentOverlay: JsonWirePaidContentOverlay? = null,
            val endscreen: JsonWireEndscreen? = null
    ) {

        @Serializable
        internal data class JsonWireStreamingData(
                val formats: List<RegularVideoFormat?>? = null,
                val adaptiveFormats: List<AdaptiveVideoFormat?>? = null,
                val hlsManifestUrl: String? = null,
                val dashManifestUrl: String? = null,
                val serverAbrStreamingUrl: String? = null
        )

        @Serializable
        internal data class JsonWirePlayerCaptionsTracklistRenderer(
                val captionTracks: List<CaptionTrack?>? = null,
                val translationLanguages: List<TranslationLanguage?>? = null
        )

        @Serializable
        internal data class JsonWireCaptions(
                val playerCaptionsTracklistRenderer: JsonWirePlayerCaptionsTracklistRenderer? = null
        )

        @Serializable
        internal data class JsonWireVideostatsWatchtimeUrl(
                val baseUrl: String? = null
        )

        @Serializable
        internal data class JsonWireVideostatsPlaybackUrl(
                val baseUrl: String? = null
        )

        @Serializable
        internal data class JsonWirePlaybackTracking(
                val videostatsWatchtimeUrl: JsonWireVideostatsWatchtimeUrl? = null,
                val videostatsPlaybackUrl: JsonWireVideostatsPlaybackUrl? = null
        )

        @Serializable
        internal data class JsonWirePlayerErrorMessageRenderer(
                val subreason: TextItem? = null
        )

        @Serializable
        internal data class JsonWirePlayerLegacyDesktopYpcTrailerRenderer(
                val trailerVideoId: String? = null
        )

        @Serializable
        internal data class JsonWirePlayerLegacyDesktopYpcOfferRenderer(
                val offerId: String? = null
        )

        @Serializable
        internal data class JsonWireErrorScreen(
                val playerErrorMessageRenderer: JsonWirePlayerErrorMessageRenderer? = null,
                val playerLegacyDesktopYpcTrailerRenderer: JsonWirePlayerLegacyDesktopYpcTrailerRenderer? = null,
                val playerLegacyDesktopYpcOfferRenderer: JsonWirePlayerLegacyDesktopYpcOfferRenderer? = null
        )

        @Serializable
        internal data class JsonWirePlayabilityStatus(
                val status: String? = null,
                val reason: String? = null,
                val playableInEmbed: Boolean? = null,
                val errorScreen: JsonWireErrorScreen? = null,
                val desktopLegacyAgeGateReason: Int? = null
        )

        @Serializable
        internal data class JsonWirePlayerStoryboardSpecRenderer(
                val spec: String? = null
        )

        @Serializable
        internal data class JsonWirePlayerLiveStoryboardSpecRenderer(
                val spec: String? = null
        )

        @Serializable
        internal data class JsonWireStoryboards(
                val playerStoryboardSpecRenderer: JsonWirePlayerStoryboardSpecRenderer? = null,
                val playerLiveStoryboardSpecRenderer: JsonWirePlayerLiveStoryboardSpecRenderer? = null
        )

        @Serializable
        internal data class JsonWireLiveBroadcastDetails(
                val startTimestamp: String? = null
        )

        @Serializable
        internal data class JsonWirePlayerMicroformatRenderer(
                val liveBroadcastDetails: JsonWireLiveBroadcastDetails? = null,
                val uploadDate: String? = null
        )

        @Serializable
        internal data class JsonWireMicroformat(
                val playerMicroformatRenderer: JsonWirePlayerMicroformatRenderer? = null
        )

        @Serializable
        internal data class JsonWireAudioConfig(
                val loudnessDb: Float? = null
        )

        @Serializable
        internal data class JsonWireMediaUstreamerRequestConfig(
                val videoPlaybackUstreamerConfig: String? = null
        )

        @Serializable
        internal data class JsonWireMediaCommonConfig(
                val mediaUstreamerRequestConfig: JsonWireMediaUstreamerRequestConfig? = null
        )

        @Serializable
        internal data class JsonWirePlayerConfig(
                val audioConfig: JsonWireAudioConfig? = null,
                val mediaCommonConfig: JsonWireMediaCommonConfig? = null
        )

        @Serializable
        internal data class JsonWirePaidContentOverlayRenderer(
                val text: TextItem? = null
        )

        @Serializable
        internal data class JsonWirePaidContentOverlay(
                val paidContentOverlayRenderer: JsonWirePaidContentOverlayRenderer? = null
        )

        @Serializable
        internal data class JsonWireElementsItem(
                val endscreenElementRenderer: EndScreenElement? = null
        )

        @Serializable
        internal data class JsonWireEndscreenRenderer(
                val elements: List<JsonWireElementsItem?>? = null,
                val startMs: String? = null
        )

        @Serializable
        internal data class JsonWireEndscreen(
                val endscreenRenderer: JsonWireEndscreenRenderer? = null
        )
    }

    internal object JsonSerializer2 : KSerializer<VideoInfo> {
        override val descriptor: SerialDescriptor = JsonWire.serializer().descriptor
        override fun deserialize(decoder: Decoder): VideoInfo =
            VideoInfo().also { it.applyWire(JsonWire.serializer().deserialize(decoder)) }
        override fun serialize(encoder: Encoder, value: VideoInfo) {
            error("VideoInfo is decode-only")
        }
    }

    private fun applyWire(wire: JsonWire) {
        val value0 = listOf(wire).mapNotNull { it?.streamingData }.mapNotNull { it?.formats }.flatMap { it ?: emptyList() }.takeIf { it.isNotEmpty() }
        val value1 = value0?.filterNotNull()?.takeIf { it.isNotEmpty() }
        val value2 = value1?.toMutableList()
        value2?.let { mRegularFormats = it }
        val value3 = listOf(wire).mapNotNull { it?.streamingData }.mapNotNull { it?.adaptiveFormats }.flatMap { it ?: emptyList() }.takeIf { it.isNotEmpty() }
        val value4 = value3?.filterNotNull()?.takeIf { it.isNotEmpty() }
        val value5 = value4?.toMutableList()
        value5?.let { mAdaptiveFormats = it }
        val value6 = listOf(wire).mapNotNull { it?.captions }.mapNotNull { it?.playerCaptionsTracklistRenderer }.mapNotNull { it?.captionTracks }.flatMap { it ?: emptyList() }.takeIf { it.isNotEmpty() }
        val value7 = value6?.filterNotNull()?.takeIf { it.isNotEmpty() }
        val value8 = value7?.toMutableList()
        value8?.let { mCaptionTracks = it }
        val value9 = listOf(wire).mapNotNull { it?.captions }.mapNotNull { it?.playerCaptionsTracklistRenderer }.mapNotNull { it?.translationLanguages }.flatMap { it ?: emptyList() }.takeIf { it.isNotEmpty() }
        val value10 = value9?.filterNotNull()?.takeIf { it.isNotEmpty() }
        value10?.let { mTranslationLanguages = it }
        val value11 = listOf(wire).mapNotNull { it?.streamingData }.mapNotNull { it?.hlsManifestUrl }.firstOrNull()
        value11?.let { mHlsManifestUrl = it }
        val value12 = listOf(wire).mapNotNull { it?.playbackTracking }.mapNotNull { it?.videostatsWatchtimeUrl }.mapNotNull { it?.baseUrl }.firstOrNull()
        value12?.let { mVideoStatsWatchTimeUrl = it }
        val value13 = listOf(wire).mapNotNull { it?.streamingData }.mapNotNull { it?.dashManifestUrl }.firstOrNull()
        value13?.let { mDashManifestUrl = it }
        val value14 = listOf(wire).mapNotNull { it?.videoDetails }.firstOrNull()
        value14?.let { mVideoDetails = it }
        val value15 = listOf(wire).mapNotNull { it?.playbackTracking }.mapNotNull { it?.videostatsPlaybackUrl }.mapNotNull { it?.baseUrl }.firstOrNull()
        value15?.let { mPlaybackUrl = it }
        val value16 = listOf(wire).mapNotNull { it?.playbackTracking }.mapNotNull { it?.videostatsWatchtimeUrl }.mapNotNull { it?.baseUrl }.firstOrNull()
        value16?.let { mWatchTimeUrl = it }
        val value17 = listOf(wire).mapNotNull { it?.playabilityStatus }.mapNotNull { it?.status }.firstOrNull()
        value17?.let { mPlayabilityStatus = it }
        val value18 = listOf(wire).mapNotNull { it?.playabilityStatus }.mapNotNull { it?.reason }.firstOrNull()
        value18?.let { mPlayabilityReason = it }
        val value19 = listOf(wire).mapNotNull { it?.playabilityStatus }.mapNotNull { it?.playableInEmbed }.firstOrNull()
        value19?.let { mIsPlayableInEmbed = it }
        val value20 = listOf(wire).mapNotNull { it?.playabilityStatus }.mapNotNull { it?.errorScreen }.mapNotNull { it?.playerErrorMessageRenderer }.mapNotNull { it?.subreason }.firstOrNull()
        value20?.let { mPlayabilityDescription = it }
        val value21 = listOf(wire).mapNotNull { it?.playabilityStatus }.mapNotNull { it?.desktopLegacyAgeGateReason }.firstOrNull()
        value21?.let { mAgeGateReason = it }
        val value22 = listOf(wire).mapNotNull { it?.storyboards }.mapNotNull { it?.playerStoryboardSpecRenderer }.mapNotNull { it?.spec }.firstOrNull()
        val value23 = listOf(wire).mapNotNull { it?.storyboards }.mapNotNull { it?.playerLiveStoryboardSpecRenderer }.mapNotNull { it?.spec }.firstOrNull()
        val value24 = value22 ?: value23
        value24?.let { mStoryboardSpec = it }
        val value25 = listOf(wire).mapNotNull { it?.playabilityStatus }.mapNotNull { it?.errorScreen }.mapNotNull { it?.playerLegacyDesktopYpcTrailerRenderer }.mapNotNull { it?.trailerVideoId }.firstOrNull()
        value25?.let { mTrailerVideoId = it }
        val value26 = listOf(wire).mapNotNull { it?.playabilityStatus }.mapNotNull { it?.errorScreen }.mapNotNull { it?.playerLegacyDesktopYpcOfferRenderer }.mapNotNull { it?.offerId }.firstOrNull()
        value26?.let { mOfferId = it }
        val value27 = listOf(wire).mapNotNull { it?.microformat }.mapNotNull { it?.playerMicroformatRenderer }.mapNotNull { it?.liveBroadcastDetails }.mapNotNull { it?.startTimestamp }.firstOrNull()
        value27?.let { mStartTimestamp = it }
        val value28 = listOf(wire).mapNotNull { it?.microformat }.mapNotNull { it?.playerMicroformatRenderer }.mapNotNull { it?.uploadDate }.firstOrNull()
        value28?.let { mUploadDate = it }
        val value29 = listOf(wire).mapNotNull { it?.playerConfig }.mapNotNull { it?.audioConfig }.mapNotNull { it?.loudnessDb }.firstOrNull()
        value29?.let { mLoudnessDb = it }
        val value30 = listOf(wire).mapNotNull { it?.paidContentOverlay }.mapNotNull { it?.paidContentOverlayRenderer }.mapNotNull { it?.text }.firstOrNull()
        value30?.let { mPaidContentText = it }
        val value31 = listOf(wire).mapNotNull { it?.streamingData }.mapNotNull { it?.serverAbrStreamingUrl }.firstOrNull()
        value31?.let { mServerAbrStreamingUrl = it }
        val value32 = listOf(wire).mapNotNull { it?.playerConfig }.mapNotNull { it?.mediaCommonConfig }.mapNotNull { it?.mediaUstreamerRequestConfig }.mapNotNull { it?.videoPlaybackUstreamerConfig }.firstOrNull()
        value32?.let { mVideoPlaybackUstreamerConfig = it }
        val value33 = listOf(wire).mapNotNull { it?.endscreen }.mapNotNull { it?.endscreenRenderer }.mapNotNull { it?.elements }.flatMap { it ?: emptyList() }.mapNotNull { it?.endscreenElementRenderer }.takeIf { it.isNotEmpty() }
        val value34 = value33?.filterNotNull()?.takeIf { it.isNotEmpty() }
        val value35 = value34?.toMutableList()
        value35?.let { mEndScreenElements = it }
        val value36 = listOf(wire).mapNotNull { it?.endscreen }.mapNotNull { it?.endscreenRenderer }.mapNotNull { it?.startMs }.firstOrNull()
        value36?.let { mEndScreenStartMs = it }
    }
}
