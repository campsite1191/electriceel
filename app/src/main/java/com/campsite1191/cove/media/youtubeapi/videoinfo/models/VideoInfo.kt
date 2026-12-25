package com.campsite1191.cove.media.youtubeapi.videoinfo.models

import com.campsite1191.cove.media.googlecommon.common.helpers.ServiceHelper
import com.campsite1191.cove.media.googlecommon.common.helpers.YouTubeHelper
import com.campsite1191.cove.media.googlecommon.common.models.items.TextItem
import com.campsite1191.cove.media.youtubeapi.common.helpers.AppClient
import com.campsite1191.cove.media.youtubeapi.videoinfo.models.formats.AdaptiveVideoFormat
import com.campsite1191.cove.media.youtubeapi.videoinfo.models.formats.RegularVideoFormat
import com.campsite1191.cove.util.helpers.Helpers
import java.util.Locale
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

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

    private var regularFormatsValue: MutableList<RegularVideoFormat>? = null

    private var adaptiveFormatsValue: MutableList<AdaptiveVideoFormat>? = null

    private var restrictedFormatsValue: MutableList<AdaptiveVideoFormat>? = null

    private var captionTracksValue: MutableList<CaptionTrack>? = null

    private var translationLanguagesValue: List<TranslationLanguage>? = null

    private var hlsManifestUrlValue: String? = null

    private var videoStatsWatchTimeUrlValue: String? = null

    private var dashManifestUrlValue: String? = null

    private var videoDetailsValue: VideoDetails? = null

    private var playbackUrlValue: String? = null

    private var watchTimeUrlValue: String? = null

    private var playabilityStatusValue: String? = null

    private var playabilityReason: String? = null

    private var isPlayableInEmbed = false

    private var playabilityDescription: TextItem? = null

    /**
     * Of one refused for the viewer's age: why (1 seen). Not translated, unlike the reason, and not in a bot check's answer, which has
     * the same status (LOGIN_REQUIRED).
     */
    private var ageGateReason = 0

    private var storyboardSpecValue: String? = null

    private var trailerVideoIdValue: String? = null

    /**
     * Of what the video is sold with, when it isn't played: [OFFER_MEMBERS] for a members' one. Not translated, unlike the reason.
     */
    private var offerIdValue: String? = null

    private var startTimestampValue: String? = null

    private var uploadDateValue: String? = null

    private var loudnessDbValue = 0f

    private var paidContentTextValue: TextItem? = null

    private var serverAbrStreamingUrlValue: String? = null // SABR format url

    private var videoPlaybackUstreamerConfigValue: String? = null // SABR config

    private var endScreenElements: MutableList<EndScreenElement>? = null

    // Set when the response has an end screen, even one without cards
    private var endScreenStartMs: String? = null

    // Values used in tracking actions
    private var eventIdValue: String? = null
    private var visitorMonitoringDataValue: String? = null
    private var ofParamValue: String? = null

    private var startTimeMs = 0L
    private var startSegmentNumValue = 0
    private var startSegmentTimeUsValue = -1L
    private var segmentDurationUsValue = 0
    private var isStreamSeekableValue = false
    private var mergedCaptionTracks: MutableList<CaptionTrack>? = null
    private var isAuthValue = false
    private var poTokenValue: String? = null
    private var visitorCookieValue: String? = null
    private var clientValue: AppClient? = null

    /**
     * The client playback nonce its request went with (see VideoInfoService#keepPlaybackNonce)
     */
    private var playbackNonceValue: String? = null
    private var urlHolderValue: VideoUrlHolder? = null

    val adaptiveFormatsProp: List<AdaptiveVideoFormat>? get() = adaptiveFormatsValue

    val regularFormats: List<RegularVideoFormat>? get() = regularFormatsValue

    val restrictedFormats: List<AdaptiveVideoFormat>? get() = restrictedFormatsValue

    val hlsManifestUrlProp: String? get() = hlsManifestUrlValue

    val videoStatsWatchTimeUrl: String? get() = videoStatsWatchTimeUrlValue

    val captionTracksProp: List<CaptionTrack>? get() = mergeCaptionTracks()

    fun updateCaptionTracks(tracks: MutableList<CaptionTrack>?) {
        mergedCaptionTracks = tracks
    }

    val translationLanguagesProp: List<TranslationLanguage>? get() = translationLanguagesValue

    fun updateTranslationLanguages(translationLanguages: List<TranslationLanguage>?) {
        translationLanguagesValue = translationLanguages
    }

    val dashManifestUrlProp: String? get() = dashManifestUrlValue

    fun updateDashManifestUrl(dashManifestUrl: String?) {
        dashManifestUrlValue = dashManifestUrl
    }

    fun updateHlsManifestUrl(hlsManifestUrl: String?) {
        hlsManifestUrlValue = hlsManifestUrl
    }

    fun updateStoryboardSpec(storyboardSpec: String?) {
        storyboardSpecValue = storyboardSpec
    }

    val videoDetailsProp: VideoDetails? get() = videoDetailsValue

    val eventId: String? get() {
        parseTrackingParams()

        return eventIdValue
    }

    val visitorMonitoringData: String? get() {
        parseTrackingParams()

        return visitorMonitoringDataValue
    }

    val ofParam: String? get() {
        parseTrackingParams()

        return ofParamValue
    }

    val playbackUrl: String? get() = playbackUrlValue

    val watchTimeUrl: String? get() = watchTimeUrlValue

    fun isRent(): Boolean = isUnplayable() && trailerVideoIdProp != null

    fun isUnplayable(): Boolean = isUnknownRestricted() || isVisibilityRestricted() || isAgeRestricted() || isPostLiveSabrOnly()

    /**
     * Why it's unplayable when its status doesn't say (OK): the check that judged it so. Null when the status says it, or it's
     * playable.
     */
    val unplayableCause: String? get() {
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
        if (isLive() || !isLiveContent() || adaptiveFormatsValue == null || requireNotNull(adaptiveFormatsValue).isEmpty()) {
            return false
        }

        val format = requireNotNull(adaptiveFormatsValue)[0]

        return format.isBroken() && format.indexProp == null
    }

    /**
     * Video cannot be embedded
     */
    fun isEmbedRestricted(): Boolean = !isPlayableInEmbed

    /**
     * Reason of unavailability unknown or we received a temporal ban
     */
    fun isUnknownRestricted(): Boolean = ServiceHelper.atLeastOneEquals(playabilityStatusValue, STATUS_UNPLAYABLE)

    /**
     * Only the channel's members watch it, and the account isn't one (or the client didn't send it): no client plays it then
     */
    fun isMembersOnly(): Boolean = OFFER_MEMBERS == offerIdValue

    /**
     * Refused for the viewer's age (the account's, or none signed in): it won't play for them in a while either. Unlike
     * #isAgeRestricted, not a bot check (see #mAgeGateReason). AGE_VERIFICATION_REQUIRED too: the account's age isn't verified, which
     * no client changes (RFH1606Q #75, see #isAgeRestricted).
     */
    fun isAgeGated(): Boolean = ageGateReason > 0 || STATUS_AGE_VERIFICATION_REQUIRED == playabilityStatusValue

    /**
     * Removed or hidden by the user
     */
    fun isVisibilityRestricted(): Boolean = ServiceHelper.atLeastOneEquals(playabilityStatusValue, STATUS_ERROR)

    /**
     * The client refused it unless signed in: the video's age, or the session itself (e.g. "Sign in to confirm you're not a bot")
     */
    fun isLoginRequired(): Boolean = STATUS_LOGIN_REQUIRED == playabilityStatusValue

    /**
     * Age restricted video. AGE_VERIFICATION_REQUIRED was taken for a playable answer with no formats: the fetch asked no other client,
     * and the app reloaded the video every 30 s (RFH1606Q #75 P7xnBdx70GU).
     */
    fun isAgeRestricted(): Boolean = ServiceHelper.atLeastOneEquals(
        playabilityStatusValue,
        STATUS_LOGIN_REQUIRED,
        STATUS_AGE_CHECK_REQUIRED,
        STATUS_AGE_VERIFICATION_REQUIRED,
        STATUS_CONTENT_CHECK_REQUIRED
    )

    fun isExtendedHlsFormatsBroken(): Boolean = !isLive() && hlsManifestUrlProp == null && isAdaptiveFullHD()

    /**
     * Its adaptive formats have no URL of their own: they're streamed by SABR (see YouTubeMediaFormat#from), never as DASH, which the
     * app plays when the first one has one (see YouTubeMediaItemFormatInfo#containsDashFormats)
     */
    fun isSabrFormats(): Boolean = adaptiveFormatsValue != null && requireNotNull(adaptiveFormatsValue).isNotEmpty() && requireNotNull(adaptiveFormatsValue)[0].isBroken()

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
        return !isLive() && hlsManifestUrlProp != null && isAdaptiveFullHD()
    }

    fun containsAdaptiveVideoInfo(): Boolean {
        if (adaptiveFormatsProp == null || isPostLiveSabrOnly()) {
            return false
        }

        var result = false

        for (format in requireNotNull(adaptiveFormatsProp)) {
            val mimeType = format.mimeTypeValue
            if (mimeType != null && mimeType.startsWith("video/")) {
                result = true
                break
            }
        }

        return result
    }

    fun containsRegularVideoInfo(): Boolean {
        if (regularFormats == null) {
            return false
        }

        var result = false

        for (format in requireNotNull(regularFormats)) {
            val mimeType = format.mimeTypeValue
            if (mimeType != null && mimeType.startsWith("video/")) {
                result = true
                break
            }
        }

        return result
    }

    fun isStoryboardBroken(): Boolean = !isLive() && storyboardSpec == null && (containsAdaptiveVideoInfo() || containsRegularVideoInfo())

    fun isLive(): Boolean = videoDetailsProp != null && requireNotNull(videoDetailsProp).isLive()

    fun isLiveContent(): Boolean = videoDetailsProp != null && requireNotNull(videoDetailsProp).isLiveContent()

    /**
     * A live stream with nothing the player plays it from: no HLS or DASH manifest and no formats, whatever its playability says
     */
    fun hasNoLiveMedia(): Boolean = isLive() && hlsManifestUrlProp == null && dashManifestUrlProp == null && regularFormats.isNullOrEmpty() &&
        adaptiveFormatsProp.isNullOrEmpty()

    fun hasSubtitles(): Boolean = captionTracksValue != null

    val playabilityStatusProp: String? get() = Helpers.toString(ServiceHelper.createInfo(playabilityReason, playabilityDescription))

    /**
     * E.g. OK, LOGIN_REQUIRED or UNPLAYABLE. Why, as the user is shown it, is [getPlayabilityStatus].
     */
    val playabilityStatusName: String? get() = playabilityStatusValue

    val storyboardSpec: String? get() = storyboardSpecValue

    val trailerVideoIdProp: String? get() = trailerVideoIdValue

    val startTimestampProp: String? get() = startTimestampValue

    val uploadDateProp: String? get() = uploadDateValue

    val startTimeMsValue: Long get() = startTimeMs

    val startSegmentNumProp: Int get() = startSegmentNumValue

    val segmentDurationUsProp: Int get() = segmentDurationUsValue

    /**
     * See DashInfo#getStartSegmentTimeUs
     */
    val startSegmentTimeUs: Long get() = startSegmentTimeUsValue

    val loudnessDbProp: Float get() = loudnessDbValue

    fun isStreamSeekable(): Boolean = isStreamSeekableValue

    fun isHfr(): Boolean = dashManifestUrlValue != null && requireNotNull(dashManifestUrlValue).contains("/hfr/all")

    val paidContentText: String? get() = if (paidContentTextValue != null) Helpers.toString(requireNotNull(paidContentTextValue).textValue) else null

    val serverAbrStreamingUrlProp: String? get() = urlHolder.urlProp

    val videoPlaybackUstreamerConfigProp: String? get() = videoPlaybackUstreamerConfigValue

    /**
     * The cards over the end of the video. A web client and the TV one send them whenever the video has them (TV without the links,
     * which it can't open): their response without them means none (empty). Another client's (e.g. iOS) without them tells nothing
     * (null): they're asked of the web client apart (see VideoInfoService#getEndScreen).
     */
    val endScreen: List<EndScreenElement>? get() {
        if (endScreenElements != null) {
            return endScreenElements
        }

        if (endScreenStartMs != null || isEndScreenClient(clientValue)) {
            return ArrayList()
        }

        return null
    }

    /**
     * Sends the end screen whenever the video has one: seen of TV (7.x) on the emulator, 2026-11-13
     */
    private fun isEndScreenClient(client: AppClient?): Boolean = client != null && (client.isWebClient || client == AppClient.TV || client == AppClient.TV_LEGACY)

    /**
     * Sync live data. Not from one whose segment duration is 0 or less: it tells no start, and its start segment's number divided by
     * it (RFH1606Q #28, an ArithmeticException that failed the fetch). As with none, the live stream's start isn't known then (see
     * VideoInfoService#applyLiveStartFix).
     */
    fun sync(dashInfo: DashInfo?) {
        if (dashInfo == null || dashInfo.segmentDurationUsProp <= 0) {
            return
        }

        segmentDurationUsValue = dashInfo.segmentDurationUsProp
        startTimeMs = dashInfo.startTimeMsValue
        startSegmentNumValue = dashInfo.startSegmentNumProp
        startSegmentTimeUsValue = dashInfo.startSegmentTimeUs
        isStreamSeekableValue = dashInfo.isSeekable()
    }

    fun updateAuth(auth: Boolean) {
        isAuthValue = auth
    }

    fun isAuth(): Boolean = isAuthValue

    private fun parseTrackingParams() {
        val parseDone = eventIdValue != null || visitorMonitoringDataValue != null

        if (!parseDone && watchTimeUrlValue != null) {
            val queryString = requireNotNull(watchTimeUrlValue).toHttpUrlOrNull()

            eventIdValue = queryString?.queryParameter(PARAM_EVENT_ID)
            visitorMonitoringDataValue = queryString?.queryParameter(PARAM_VM)
            ofParamValue = queryString?.queryParameter(PARAM_OF)
        }
    }

    private fun mergeCaptionTracks(): MutableList<CaptionTrack>? {
        if (mergedCaptionTracks == null) {
            mergedCaptionTracks = captionTracksValue
            // Of the video's own tracks: before the translations are added to them
            markOriginalTrack(captionTracksValue)

            if (!translationLanguagesValue.isNullOrEmpty() && !captionTracksValue.isNullOrEmpty()) {
                val originTrack = findOriginTrack(requireNotNull(captionTracksValue))
                val ownLanguages = getOwnAutoLanguages(requireNotNull(captionTracksValue), originTrack)
                for (language in requireNotNull(translationLanguagesValue)) {
                    // To a language the video has its auto-generated subtitles in: the same subtitles again in that list, a second
                    // "Russian" (the origin's very URL, see TranslatedCaptionTrack#getBaseUrl) or "English" (a dub's transcript)
                    val languageCode = language.languageCode

                    if (languageCode != null && ownLanguages.contains(languageCode.lowercase(Locale.ROOT))) {
                        continue
                    }

                    requireNotNull(mergedCaptionTracks).add(TranslatedCaptionTrack(originTrack, language))
                }
            }
        }

        return mergedCaptionTracks
    }

    /**
     * The languages, in lower case, of the video's own auto-generated subtitles (e.g. a dub's transcript) and of the track the
     * translations are made from (see findOriginTrack): the auto-generated subtitles list has them already
     */
    private fun getOwnAutoLanguages(captionTracks: List<CaptionTrack>, originTrack: CaptionTrack?): MutableSet<String> {
        val result = HashSet<String>()

        for (track in captionTracks) {
            if ((track === originTrack || track.isAutogenerated()) && track.languageCodeProp != null) {
                result.add(requireNotNull(track.languageCodeProp).lowercase(Locale.ROOT))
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
        val dubbedLanguages = autoDubbedLanguages

        for (track in captionTracks) {
            if (track.isAutogenerated() && !track.isDubTranscript() && !Helpers.containsIgnoreCase(dubbedLanguages, track.languageCodeProp)) {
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
        if (captionTracks.isNullOrEmpty()) {
            return
        }

        val autoTrack = findOwnAutoTrack(requireNotNull(captionTracks))
        val language = if (autoTrack != null && autoTrack.languageCodeProp != null) autoTrack.languageCodeProp else originalAudioLanguage
        val uploadedTrack = findUploadedTrack(captionTracks, language)
        val original = uploadedTrack ?: autoTrack
        val originalAuto = autoTrack ?: uploadedTrack

        original?.updateOriginal(true)
        originalAuto?.updateOriginalAuto(true)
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

            if (language.equals(track.languageCodeProp, ignoreCase = true)) {
                return track
            }

            if (sameLanguage == null && YouTubeHelper.isSameLanguage(language, track.languageCodeProp)) {
                sameLanguage = track
            }
        }

        return sameLanguage
    }

    /**
     * Of the audio track the video was made with, when it has more than one (e.g. "ru" of "ru.4"): null when it has one, or none is
     * told original
     */
    private val originalAudioLanguage: String? get() {
        if (adaptiveFormatsValue == null) {
            return null
        }

        for (format in requireNotNull(adaptiveFormatsValue)) {
            val language = YouTubeHelper.getOriginalAudioLang(format.audioTrackIdValue)

            if (language != null) {
                return language
            }
        }

        return null
    }

    private val autoDubbedLanguages: MutableList<String> get() {
        val result = ArrayList<String>()

        if (adaptiveFormatsValue == null) {
            return result
        }

        for (format in requireNotNull(adaptiveFormatsValue)) {
            val audioTrackId = format.audioTrackIdValue

            if (format.isAutoDubbed() && audioTrackId != null) {
                result.add(YouTubeHelper.extractLang(audioTrackId))
            }
        }

        return result
    }

    private fun isAdaptiveFullHD(): Boolean = adaptiveFormatsProp != null && requireNotNull(adaptiveFormatsProp).isNotEmpty() && "1080p" == requireNotNull(adaptiveFormatsProp)[0].qualityLabelValue

    val poToken: String? get() = poTokenValue

    fun updatePoToken(poToken: String?) {
        poTokenValue = poToken
    }

    val visitorCookie: String? get() = visitorCookieValue

    fun updateVisitorCookie(cookie: String?) {
        visitorCookieValue = cookie
    }

    val client: AppClient? get() = clientValue

    fun updateClient(client: AppClient?) {
        clientValue = client
    }

    val playbackNonce: String? get() = playbackNonceValue

    fun updatePlaybackNonce(nonce: String?) {
        playbackNonceValue = nonce
    }

    val urlHolder: VideoUrlHolder get() {
        if (urlHolderValue == null) {
            urlHolderValue = VideoUrlHolder(serverAbrStreamingUrlValue, null, null)
        }

        return requireNotNull(urlHolderValue)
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
        override fun deserialize(decoder: Decoder): VideoInfo = VideoInfo().also { it.applyWire(JsonWire.serializer().deserialize(decoder)) }
        override fun serialize(encoder: Encoder, value: VideoInfo) {
            error("VideoInfo is decode-only")
        }
    }

    private fun applyWire(wire: JsonWire) {
        val value0 = listOf(wire).mapNotNull { it?.streamingData }.mapNotNull { it?.formats }.flatMap { it ?: emptyList() }.takeIf { it.isNotEmpty() }
        val value1 = value0?.filterNotNull()?.takeIf { it.isNotEmpty() }
        val value2 = value1?.toMutableList()
        value2?.let { regularFormatsValue = it }
        val value3 = listOf(wire).mapNotNull { it?.streamingData }.mapNotNull { it?.adaptiveFormats }.flatMap { it ?: emptyList() }.takeIf { it.isNotEmpty() }
        val value4 = value3?.filterNotNull()?.takeIf { it.isNotEmpty() }
        val value5 = value4?.toMutableList()
        value5?.let { adaptiveFormatsValue = it }
        val value6 = listOf(wire).mapNotNull { it?.captions }.mapNotNull { it?.playerCaptionsTracklistRenderer }.mapNotNull { it?.captionTracks }.flatMap { it ?: emptyList() }.takeIf { it.isNotEmpty() }
        val value7 = value6?.filterNotNull()?.takeIf { it.isNotEmpty() }
        val value8 = value7?.toMutableList()
        value8?.let { captionTracksValue = it }
        val value9 = listOf(wire).mapNotNull { it?.captions }.mapNotNull { it?.playerCaptionsTracklistRenderer }.mapNotNull { it?.translationLanguages }.flatMap { it ?: emptyList() }.takeIf { it.isNotEmpty() }
        val value10 = value9?.filterNotNull()?.takeIf { it.isNotEmpty() }
        value10?.let { translationLanguagesValue = it }
        val value11 = listOf(wire).mapNotNull { it?.streamingData }.mapNotNull { it?.hlsManifestUrl }.firstOrNull()
        value11?.let { hlsManifestUrlValue = it }
        val value12 = listOf(wire).mapNotNull { it?.playbackTracking }.mapNotNull { it?.videostatsWatchtimeUrl }.mapNotNull { it?.baseUrl }.firstOrNull()
        value12?.let { videoStatsWatchTimeUrlValue = it }
        val value13 = listOf(wire).mapNotNull { it?.streamingData }.mapNotNull { it?.dashManifestUrl }.firstOrNull()
        value13?.let { dashManifestUrlValue = it }
        val value14 = listOf(wire).mapNotNull { it?.videoDetails }.firstOrNull()
        value14?.let { videoDetailsValue = it }
        val value15 = listOf(wire).mapNotNull { it?.playbackTracking }.mapNotNull { it?.videostatsPlaybackUrl }.mapNotNull { it?.baseUrl }.firstOrNull()
        value15?.let { playbackUrlValue = it }
        val value16 = listOf(wire).mapNotNull { it?.playbackTracking }.mapNotNull { it?.videostatsWatchtimeUrl }.mapNotNull { it?.baseUrl }.firstOrNull()
        value16?.let { watchTimeUrlValue = it }
        val value17 = listOf(wire).mapNotNull { it?.playabilityStatus }.mapNotNull { it?.status }.firstOrNull()
        value17?.let { playabilityStatusValue = it }
        val value18 = listOf(wire).mapNotNull { it?.playabilityStatus }.mapNotNull { it?.reason }.firstOrNull()
        value18?.let { playabilityReason = it }
        val value19 = listOf(wire).mapNotNull { it?.playabilityStatus }.mapNotNull { it?.playableInEmbed }.firstOrNull()
        value19?.let { isPlayableInEmbed = it }
        val value20 = listOf(wire).mapNotNull { it?.playabilityStatus }.mapNotNull { it?.errorScreen }.mapNotNull { it?.playerErrorMessageRenderer }.mapNotNull { it?.subreason }.firstOrNull()
        value20?.let { playabilityDescription = it }
        val value21 = listOf(wire).mapNotNull { it?.playabilityStatus }.mapNotNull { it?.desktopLegacyAgeGateReason }.firstOrNull()
        value21?.let { ageGateReason = it }
        val value22 = listOf(wire).mapNotNull { it?.storyboards }.mapNotNull { it?.playerStoryboardSpecRenderer }.mapNotNull { it?.spec }.firstOrNull()
        val value23 = listOf(wire).mapNotNull { it?.storyboards }.mapNotNull { it?.playerLiveStoryboardSpecRenderer }.mapNotNull { it?.spec }.firstOrNull()
        val value24 = value22 ?: value23
        value24?.let { storyboardSpecValue = it }
        val value25 = listOf(wire).mapNotNull { it?.playabilityStatus }.mapNotNull { it?.errorScreen }.mapNotNull { it?.playerLegacyDesktopYpcTrailerRenderer }.mapNotNull { it?.trailerVideoId }.firstOrNull()
        value25?.let { trailerVideoIdValue = it }
        val value26 = listOf(wire).mapNotNull { it?.playabilityStatus }.mapNotNull { it?.errorScreen }.mapNotNull { it?.playerLegacyDesktopYpcOfferRenderer }.mapNotNull { it?.offerId }.firstOrNull()
        value26?.let { offerIdValue = it }
        val value27 = listOf(wire).mapNotNull { it?.microformat }.mapNotNull { it?.playerMicroformatRenderer }.mapNotNull { it?.liveBroadcastDetails }.mapNotNull { it?.startTimestamp }.firstOrNull()
        value27?.let { startTimestampValue = it }
        val value28 = listOf(wire).mapNotNull { it?.microformat }.mapNotNull { it?.playerMicroformatRenderer }.mapNotNull { it?.uploadDate }.firstOrNull()
        value28?.let { uploadDateValue = it }
        val value29 = listOf(wire).mapNotNull { it?.playerConfig }.mapNotNull { it?.audioConfig }.mapNotNull { it?.loudnessDb }.firstOrNull()
        value29?.let { loudnessDbValue = it }
        val value30 = listOf(wire).mapNotNull { it?.paidContentOverlay }.mapNotNull { it?.paidContentOverlayRenderer }.mapNotNull { it?.text }.firstOrNull()
        value30?.let { paidContentTextValue = it }
        val value31 = listOf(wire).mapNotNull { it?.streamingData }.mapNotNull { it?.serverAbrStreamingUrl }.firstOrNull()
        value31?.let { serverAbrStreamingUrlValue = it }
        val value32 = listOf(wire).mapNotNull { it?.playerConfig }.mapNotNull { it?.mediaCommonConfig }.mapNotNull { it?.mediaUstreamerRequestConfig }.mapNotNull { it?.videoPlaybackUstreamerConfig }.firstOrNull()
        value32?.let { videoPlaybackUstreamerConfigValue = it }
        val value33 = listOf(wire).mapNotNull { it?.endscreen }.mapNotNull { it?.endscreenRenderer }.mapNotNull { it?.elements }.flatMap { it ?: emptyList() }.mapNotNull { it?.endscreenElementRenderer }.takeIf { it.isNotEmpty() }
        val value34 = value33?.filterNotNull()?.takeIf { it.isNotEmpty() }
        val value35 = value34?.toMutableList()
        value35?.let { endScreenElements = it }
        val value36 = listOf(wire).mapNotNull { it?.endscreen }.mapNotNull { it?.endscreenRenderer }.mapNotNull { it?.startMs }.firstOrNull()
        value36?.let { endScreenStartMs = it }
    }
}
