package com.liskovsoft.smartyoutubetv2.sabr.manifest

import android.os.SystemClock
import android.util.Base64
import androidx.annotation.NonNull
import androidx.annotation.Nullable
import androidx.annotation.VisibleForTesting
import androidx.media3.common.C
import androidx.media3.common.StreamKey
import androidx.media3.common.util.Util
import androidx.media3.exoplayer.offline.FilterableManifest
import com.google.protobuf.ByteString
import com.liskovsoft.sharedutils.mylogger.Log
import com.liskovsoft.smartyoutubetv2.sabr.parser.SabrStream
import com.liskovsoft.smartyoutubetv2.sabr.parser.misc.EnabledTrackTypes
import com.liskovsoft.smartyoutubetv2.sabr.parser.misc.Utils
import com.liskovsoft.smartyoutubetv2.sabr.parser.models.FormatSelector
import com.liskovsoft.smartyoutubetv2.sabr.parser.models.SabrFormatMetadata
import com.liskovsoft.smartyoutubetv2.sabr.protos.misc.FormatId
import com.liskovsoft.smartyoutubetv2.sabr.protos.videostreaming.BufferedRange
import com.liskovsoft.smartyoutubetv2.sabr.protos.videostreaming.ClientAbrState
import com.liskovsoft.smartyoutubetv2.sabr.protos.videostreaming.MediaHeader
import com.liskovsoft.smartyoutubetv2.sabr.protos.videostreaming.StreamerContext.ClientInfo
import com.liskovsoft.smartyoutubetv2.sabr.protos.videostreaming.TimeRange
import com.liskovsoft.smartyoutubetv2.sabr.protos.videostreaming.VideoPlaybackAbrRequest
import java.util.ArrayList
import java.util.HashMap
import java.util.concurrent.ConcurrentHashMap

/**
 * Represents a SABR media presentation
 */
open class SabrManifest(
    /**
     * The `availabilityStartTime` value in milliseconds since epoch, or [C.TIME_UNSET] if not present.
     */
    @JvmField val availabilityStartTimeMs: Long,
    /**
     * The duration of the presentation in milliseconds, or [C.TIME_UNSET] if not applicable.
     */
    @JvmField val durationMs: Long,
    /**
     * The `minBufferTime` value in milliseconds, or [C.TIME_UNSET] if not present.
     */
    @JvmField val minBufferTimeMs: Long,
    /**
     * Whether the manifest has value "dynamic" for the `type` attribute.
     */
    @JvmField val dynamic: Boolean,
    /**
     * The `minimumUpdatePeriod` value in milliseconds, or [C.TIME_UNSET] if not applicable.
     */
    @JvmField val minUpdatePeriodMs: Long,
    /**
     * The `timeShiftBufferDepth` value in milliseconds, or [C.TIME_UNSET] if not present.
     */
    @JvmField val timeShiftBufferDepthMs: Long,
    /**
     * The `suggestedPresentationDelay` value in milliseconds, or [C.TIME_UNSET] if not present.
     */
    @JvmField val suggestedPresentationDelayMs: Long,
    /**
     * The `publishTime` value in milliseconds since epoch, or [C.TIME_UNSET] if not present.
     */
    @JvmField val publishTimeMs: Long,
    @JvmField val periods: List<Period>,
    serverAbrStreamingUrl: String,
    @Nullable videoPlaybackUstreamerConfig: String?,
    @Nullable `poToken`: String?,
    @JvmField val videoId: String,
    @JvmField val clientInfo: ClientInfo,
    @Nullable @JvmField val visitorCookie: String?,
    /**
     * A live stream's segment length (see SabrManifestBuilder), [NOT_LIVE] for a video or a finished stream
     */
    @JvmField val liveSegmentTargetDurationSec: Int,
    /**
     * Of a live stream: its DVR is turned off (see isPinnedToLiveEdge)
     */
    private val isLiveDvrDisabled: Boolean
) : FilterableManifest<SabrManifest?> {
    /**
     * The streams' session: replaced when they're fetched again (see refreshSession, requestSessionRefresh)
     */
    private var cdnSelector: SabrCdnSelector = SabrCdnSelector(serverAbrStreamingUrl)

    @Volatile
    private var videoPlaybackUstreamerConfig: String? = videoPlaybackUstreamerConfig

    @Volatile
    private var poToken: String? = poToken

    private val sabrStreams: MutableMap<Int, SabrStream> = HashMap()
    private var sabrRequestNumber = -1
    private val emptySelector = FormatSelector("ignored", true)

    @Nullable
    private var sessionRefresher: SessionRefresher? = null

    /**
     * Of the session in use: the next one's is one more (see getSessionId)
     */
    private var sessionId = 0

    /**
     * When the session in use was swapped in (SystemClock#elapsedRealtime), -1 for the first one
     */
    private var sessionStartMs = -1L

    /**
     * How the session in use came, one of the SESSION_ constants (see describeRequest). A refusal 38-95 ms into a new session
     * (0CW972QK, H8ZP1GPV) didn't come again with sessions the app asked for in a burst of seeks on the emulator (2026-11-23): the
     * server's asks, with their reload token, were the difference left.
     */
    @Volatile
    private var sessionOrigin = SESSION_FIRST

    /**
     * Of the session being asked for (see requestSessionRefresh)
     */
    @Nullable
    private var pendingSessionOrigin: String? = null

    /**
     * When the new session being asked for was (SystemClock#elapsedRealtime), -1 for none
     */
    private var sessionRefreshStartMs = -1L

    /**
     * When the renewal under way for crawling requests was asked for (see requestSessionRenewal), -1 for none; when the last one was, -1
     * for none yet
     */
    private var sessionRenewalStartMs = -1L
    private var lastRenewalAskMs = -1L

    /**
     * A new session was asked for and not had, or didn't help: the next ask for one fails the stream, which the app reloads with the
     * video. Not after another one was swapped in (see refreshSession).
     */
    private var isSessionRefreshFailed = false

    /**
     * Of each track, its last request (see describeRequest): what one the server refused asked for (see SabrProtocolError#setRequest).
     * Made on the loading threads.
     */
    private val lastRequests: MutableMap<Int, String> = ConcurrentHashMap()

    constructor(
        availabilityStartTimeMs: Long,
        durationMs: Long,
        minBufferTimeMs: Long,
        dynamic: Boolean,
        minUpdatePeriodMs: Long,
        timeShiftBufferDepthMs: Long,
        suggestedPresentationDelayMs: Long,
        publishTimeMs: Long,
        periods: List<Period>,
        serverAbrStreamingUrl: String,
        @Nullable videoPlaybackUstreamerConfig: String?,
        @Nullable `poToken`: String?,
        videoId: String,
        clientInfo: ClientInfo
    ) : this(
        availabilityStartTimeMs, durationMs, minBufferTimeMs, dynamic, minUpdatePeriodMs,
        timeShiftBufferDepthMs, suggestedPresentationDelayMs, publishTimeMs, periods,
        serverAbrStreamingUrl, videoPlaybackUstreamerConfig, poToken, videoId, clientInfo,
        null
    )

    constructor(
        availabilityStartTimeMs: Long,
        durationMs: Long,
        minBufferTimeMs: Long,
        dynamic: Boolean,
        minUpdatePeriodMs: Long,
        timeShiftBufferDepthMs: Long,
        suggestedPresentationDelayMs: Long,
        publishTimeMs: Long,
        periods: List<Period>,
        serverAbrStreamingUrl: String,
        @Nullable videoPlaybackUstreamerConfig: String?,
        @Nullable `poToken`: String?,
        videoId: String,
        clientInfo: ClientInfo,
        @Nullable visitorCookie: String?
    ) : this(
        availabilityStartTimeMs, durationMs, minBufferTimeMs, dynamic, minUpdatePeriodMs,
        timeShiftBufferDepthMs, suggestedPresentationDelayMs, publishTimeMs, periods,
        serverAbrStreamingUrl, videoPlaybackUstreamerConfig, poToken, videoId, clientInfo,
        visitorCookie, NOT_LIVE
    )

    constructor(
        availabilityStartTimeMs: Long,
        durationMs: Long,
        minBufferTimeMs: Long,
        dynamic: Boolean,
        minUpdatePeriodMs: Long,
        timeShiftBufferDepthMs: Long,
        suggestedPresentationDelayMs: Long,
        publishTimeMs: Long,
        periods: List<Period>,
        serverAbrStreamingUrl: String,
        @Nullable videoPlaybackUstreamerConfig: String?,
        @Nullable `poToken`: String?,
        videoId: String,
        clientInfo: ClientInfo,
        @Nullable visitorCookie: String?,
        liveSegmentTargetDurationSec: Int
    ) : this(
        availabilityStartTimeMs, durationMs, minBufferTimeMs, dynamic, minUpdatePeriodMs,
        timeShiftBufferDepthMs, suggestedPresentationDelayMs, publishTimeMs, periods,
        serverAbrStreamingUrl, videoPlaybackUstreamerConfig, poToken, videoId, clientInfo,
        visitorCookie, liveSegmentTargetDurationSec, false
    )

    fun getPeriodCount(): Int {
        return periods.size
    }

    fun getPeriod(index: Int): Period {
        return periods[index]
    }

    fun getPeriodDurationMs(index: Int): Long {
        return if (index == periods.size - 1) {
            if (durationMs == C.TIME_UNSET) C.TIME_UNSET else durationMs - periods[index].startMs
        } else {
            periods[index + 1].startMs - periods[index].startMs
        }
    }

    fun getPeriodDurationUs(index: Int): Long {
        return Util.msToUs(getPeriodDurationMs(index))
    }

    @Suppress("UNCHECKED_CAST")
    override fun copy(streamKeys: List<StreamKey>): SabrManifest {
        return null as SabrManifest
    }

    /**
     * A live stream's, not a finished one's (see [.liveSegmentTargetDurationSec])
     */
    fun isLive(): Boolean {
        return liveSegmentTargetDurationSec != NOT_LIVE
    }

    /**
     * The server plays the live stream at one position only, 10 s behind its head, and answers a request for any other time with
     * that one: it can't be rewound. A stream with its DVR turned off (YouTube's "Station" is one), as its answer says (see
     * MediaItemFormatInfo#isLiveDvrDisabled). Not as the server's live metadata says: of such a stream, its seekable span was 0 s
     * most of the time, 5 or 10 s while the playback was behind, and from 0 to its head in the answer to a seek, where a rule on it
     * let the next rewinds through (iioKLQTmkIk, 2026-12-09).
     */
    fun isPinnedToLiveEdge(): Boolean {
        return isLive() && isLiveDvrDisabled
    }

    fun getVideoId(): String {
        return videoId
    }

    @Synchronized
    fun getSabrStream(trackType: Int): SabrStream {
        var sabrStream = sabrStreams[trackType]

        if (sabrStream != null) {
            return sabrStream
        }

        val isLive = isLive()
        sabrStream = SabrStream(
            cdnSelector.getCurrentUrl()!!,
            videoPlaybackUstreamerConfig!!,
            clientInfo,
            if (isLive) liveSegmentTargetDurationSec else -1,
            -1,
            -1,
            poToken,
            false,
            videoId,
            durationMs
        )
        // The server's media headers of a live stream have no duration: estimated from the target (see SabrProcessor)
        sabrStream.setLive(isLive)

        sabrStreams[trackType] = sabrStream

        return sabrStream
    }

    /**
     * Moves all active SABR streams to the next media network advertised by the
     * signed URL. A failure from an earlier in-flight request is also retryable
     * after another track has already advanced the selector.
     */
    @Synchronized
    open fun maybeUseNextCdn(failedUrl: String?): Boolean {
        if (!cdnSelector.maybeAdvance(failedUrl)) {
            return false
        }

        val nextUrl = cdnSelector.getCurrentUrl()!!

        for (sabrStream in sabrStreams.values) {
            sabrStream.setServerAbrStreamingUrl(nextUrl)
        }

        return true
    }

    @Synchronized
    fun setSessionRefresher(@Nullable refresher: SessionRefresher?) {
        sessionRefresher = refresher
    }

    /**
     * Of the session the requests are made with now: a request answered with an ask for a new one tells which it was made with (see
     * requestSessionRefresh)
     */
    @Synchronized
    fun getSessionId(): Int {
        return sessionId
    }

    /**
     * The server asked for the player response again (see ReloadPlayerResponse): it sends no media with this session. A new one is
     * asked for (see SessionRefresher), and swapped in while the player plays what it buffered. Before, the player was failed and
     * the app reloaded the video with it: the playback stopped for about 3 s, and the audio output was closed and opened again
     * (SmartTube #6478, about 6 h into a long video).
     *
     * @param requestSessionId of the session the request was made with (see getSessionId)
     * @return whether the requests wait for the new session, or are made with one already in: false when there's no new one to
     * have here (no refresher, or one failed or didn't help), and the stream fails as before
     */
    fun requestSessionRefresh(requestSessionId: Int, @Nullable reloadPlaybackToken: String?): Boolean {
        val refresher: SessionRefresher
        val refreshedSessionId: Int

        synchronized(this) {
            if (requestSessionId != sessionId) {
                // Made with the session before: the next request has the new one
                return true
            }

            if (isSessionRefreshPending()) {
                return true // the other track asked for it
            }

            if (sessionRefresher == null || isSessionRefreshFailed) {
                return false
            }

            val nowMs = SystemClock.elapsedRealtime()

            // Not one renewed for crawling requests (see requestSessionRenewal): it was fetched with no reload token, which the server may
            // ask for in its own words, and its ask then isn't a sign a session it asked for didn't help
            if (sessionStartMs != -1L && SESSION_RENEWED != sessionOrigin && nowMs - sessionStartMs < MIN_SESSION_LIFETIME_MS) {
                Log.e(TAG, "Asked for a new session %s ms after the last one: it didn't help", nowMs - sessionStartMs)
                isSessionRefreshFailed = true
                return false
            }

            Log.d(TAG, "Asking for a new session of %s", videoId)
            sessionRefreshStartMs = nowMs
            pendingSessionOrigin = if (reloadPlaybackToken != null && !reloadPlaybackToken.isEmpty()) SESSION_ASKED_WITH_TOKEN else SESSION_ASKED
            refresher = sessionRefresher!!
            refreshedSessionId = sessionId
        }

        // Not holding the lock: the callback may come at once
        try {
            refresher.refresh(reloadPlaybackToken) { session -> onSessionRefreshed(refreshedSessionId, session) }
        } catch (e: RuntimeException) {
            Log.e(TAG, "Session refresh failed to start: %s", e.message)
            onSessionRefreshed(refreshedSessionId, null)
        }

        synchronized(this) {
            return !isSessionRefreshFailed
        }
    }

    /**
     * A new session is asked for and not given yet (see requestSessionRefresh): the requests wait for it. One not given in
     * SESSION_REFRESH_TIMEOUT_MS failed.
     */
    @Synchronized
    fun isSessionRefreshPending(): Boolean {
        if (sessionRefreshStartMs == -1L) {
            return false
        }

        if (SystemClock.elapsedRealtime() - sessionRefreshStartMs >= SESSION_REFRESH_TIMEOUT_MS) {
            Log.e(TAG, "No new session in %s ms", SESSION_REFRESH_TIMEOUT_MS)
            sessionRefreshStartMs = -1
            isSessionRefreshFailed = true
            return false
        }

        return true
    }

    /**
     * @param refreshedSessionId of the session in use when the new one was asked for
     * @return whether the session was swapped in
     */
    @Synchronized
    private fun onSessionRefreshed(refreshedSessionId: Int, @Nullable session: SabrSession?): Boolean {
        if (refreshedSessionId != sessionId || sessionRefreshStartMs == -1L) {
            Log.w(TAG, "A new session came after the ask for it timed out, or after another one was swapped in")
            return false
        }

        sessionRefreshStartMs = -1
        val rejection = if (session != null) getRejection(session) else "none came"

        if (rejection != null) {
            Log.e(TAG, "No new session: %s", rejection)
            isSessionRefreshFailed = true
            return false
        }

        refreshSession(session!!.serverAbrStreamingUrl, session.videoPlaybackUstreamerConfig, session.poToken)
        sessionOrigin = pendingSessionOrigin ?: SESSION_ASKED

        return true
    }

    /**
     * The stream's requests crawl on host after host (see the app's CrawlCutDataSource): a new session is asked for before the buffer
     * runs out, and swapped in when it comes while the player plays what it buffered, as a server's ask's is (see requestSessionRefresh).
     * Unlike that one, the requests aren't held for it: this session still answers, slowly. KQTV8EAX #2: 4K60 at 48 Mbps for 3m32s, then
     * a video response crawled at 5.5 Mbps on server 1, the next host's at 1.85 Mbps, and the next one at 280 kbps for 29 s; the buffer
     * ran out, and the reload 26 s into the stall, on other servers, played at once. Once a session, not while a new one is asked for,
     * and not within MIN_RENEWAL_INTERVAL_MS of the last ask.
     *
     * @param requestSessionId of the session the crawling request was made with (see getSessionId)
     * @return whether one was asked for
     */
    fun requestSessionRenewal(requestSessionId: Int): Boolean {
        val refresher: SessionRefresher
        val renewedSessionId: Int

        synchronized(this) {
            val nowMs = SystemClock.elapsedRealtime()

            // Made with the session before (one came meanwhile), no refresher, or one asked for already
            if (requestSessionId != sessionId || sessionRefresher == null || isLive() || isSessionRefreshPending() ||
                sessionRenewalStartMs != -1L && nowMs - sessionRenewalStartMs < SESSION_REFRESH_TIMEOUT_MS
            ) {
                return false
            }

            if (lastRenewalAskMs != -1L && nowMs - lastRenewalAskMs < MIN_RENEWAL_INTERVAL_MS) {
                Log.d(TAG, "Crawling again %s ms after the last renewal: not asked again", nowMs - lastRenewalAskMs)
                return false
            }

            Log.d(TAG, "The requests of %s crawl on its hosts: asking for a new session", videoId)
            sessionRenewalStartMs = nowMs
            lastRenewalAskMs = nowMs
            refresher = sessionRefresher!!
            renewedSessionId = sessionId
        }

        // Not holding the lock: the callback may come at once
        try {
            refresher.refresh(null) { session -> onSessionRenewed(renewedSessionId, session) }
        } catch (e: RuntimeException) {
            Log.e(TAG, "Session renewal failed to start: %s", e.message)
            onSessionRenewed(renewedSessionId, null)
            return false
        }

        return true
    }

    /**
     * @param renewedSessionId of the session in use when the renewal was asked for
     * @return whether the session was swapped in
     */
    @Synchronized
    private fun onSessionRenewed(renewedSessionId: Int, @Nullable session: SabrSession?): Boolean {
        sessionRenewalStartMs = -1

        if (renewedSessionId != sessionId) {
            Log.w(TAG, "A renewed session came after another one was swapped in")
            return false
        }

        val rejection = if (session != null) getRejection(session) else "none came"

        if (rejection != null) {
            Log.e(TAG, "No renewed session: %s", rejection)
            return false
        }

        refreshSession(session!!.serverAbrStreamingUrl, session.videoPlaybackUstreamerConfig, session.poToken)
        sessionOrigin = SESSION_RENEWED

        return true
    }

    /**
     * @return why the streams can't go on with the session, null when they can
     */
    @Nullable
    private fun getRejection(session: SabrSession): String? {
        if (session.clientInfo.clientName != clientInfo.clientName) {
            return String.format("of the client %s, not %s", session.clientInfo.clientName, clientInfo.clientName)
        }

        for (sabrStream in sabrStreams.values) {
            if (!sabrStream.acceptsUrl(session.serverAbrStreamingUrl)) {
                return "of another broadcast"
            }

            for (formatId in sabrStream.getFormatSelector().formatIds) {
                if (!session.itags.contains(formatId.itag)) {
                    return String.format("without the format %s", formatId.itag)
                }
            }
        }

        return null
    }

    /**
     * The streams fetched again: before they expire (see SabrManifestBuilder#refresh), or as the server asked (see
     * requestSessionRefresh). The next request of each track goes to their URL with their config and poToken, while the media buffered
     * plays on. A request under way keeps the old ones, and one answered with an ask for a new session is made again with this one.
     * What the server said of the streams so far (e.g. the playback cookie, the formats initialized) stays.
     */
    @Synchronized
    fun refreshSession(serverAbrStreamingUrl: String, videoPlaybackUstreamerConfig: String, @Nullable poToken: String?) {
        cdnSelector = SabrCdnSelector(serverAbrStreamingUrl)
        this.videoPlaybackUstreamerConfig = videoPlaybackUstreamerConfig
        this.poToken = poToken
        val url = cdnSelector.getCurrentUrl()!!

        for (sabrStream in sabrStreams.values) {
            sabrStream.setServerAbrStreamingUrl(url)
            sabrStream.setPoToken(poToken)
        }

        sessionId++
        sessionStartMs = SystemClock.elapsedRealtime()
        // Asked for by the server, it's set after this (see onSessionRefreshed)
        sessionOrigin = SESSION_REFETCHED
        // The requests waiting for a new session (see requestSessionRefresh) go on with this one: the one asked for is dropped when it
        // comes (see onSessionRefreshed)
        sessionRefreshStartMs = -1
        isSessionRefreshFailed = false
        Log.d(TAG, "New session swapped in: %s", url)
    }

    fun getClientInfo(): ClientInfo {
        return clientInfo
    }

    fun getSabrRequestNumber(): Int {
        return sabrRequestNumber
    }

    @Synchronized
    fun getRequestUrl(trackType: Int): String {
        val activeStream = sabrStreams[trackType]
            ?: throw IllegalStateException("Active SabrStream not found for track type $trackType")

        return Utils.updateQuery(activeStream.getUrl(), "rn", ++sabrRequestNumber)!!
    }

    fun createVideoPlaybackAbrRequest(trackType: Int, isInit: Boolean): VideoPlaybackAbrRequest {
        return createVideoPlaybackAbrRequest(trackType, isInit, C.TIME_UNSET)
    }

    fun createVideoPlaybackAbrRequest(trackType: Int, isInit: Boolean, seekTimeUs: Long): VideoPlaybackAbrRequest {
        return createVideoPlaybackAbrRequest(trackType, isInit, seekTimeUs, null)
    }

    /**
     * A live stream's request for the segment after the given one, as if it were the newest received: the player asks for one segment
     * of a track at a time, and an edge answers each in about a second however old it is (see DefaultSabrChunkSource's prefetch)
     *
     * @param lastSegment the format's segment taken as the newest one buffered: its sequence number, start and duration
     */
    fun createLiveRequestAfter(trackType: Int, lastSegment: MediaHeader): VideoPlaybackAbrRequest {
        return createVideoPlaybackAbrRequest(
            trackType, false,
            (lastSegment.startMs + lastSegment.durationMs) * 1_000L, lastSegment
        )
    }

    private fun createVideoPlaybackAbrRequest(
        trackType: Int,
        isInit: Boolean,
        seekTimeUs: Long,
        @Nullable lastSegment: MediaHeader?
    ): VideoPlaybackAbrRequest {
        val activeStream = sabrStreams[trackType]
            ?: throw IllegalStateException("Active SabrStream not found for track type $trackType")

        val selectedVideoFormat = getFormatSelector(C.TRACK_TYPE_VIDEO).getSelectedFormat()
        val selectedAudioFormat = getFormatSelector(C.TRACK_TYPE_AUDIO).getSelectedFormat()
        val height = if (trackType == C.TRACK_TYPE_VIDEO && selectedVideoFormat != null)
            selectedVideoFormat.height else -1
        val bandwidthEstimate = if (trackType == C.TRACK_TYPE_VIDEO && selectedVideoFormat != null)
            selectedVideoFormat.bitrate else if (selectedAudioFormat != null) selectedAudioFormat.bitrate else -1

        val formatId = getFormatSelector(trackType).getSelectedFormatId()
        val startTimeMs = if (isInit) 0L else if (seekTimeUs != C.TIME_UNSET)
            seekTimeUs / 1_000 else activeStream.getSegmentStartTimeMs(formatId?.itag ?: -1)

        val clientAbrStateBuilder = ClientAbrState.newBuilder()
            .setSabrForceMaxNetworkInterruptionDurationMs(0L)
            .setPlaybackRate(1f)
            .setPlayerTimeMs(startTimeMs)
            .setClientViewportIsFlexible(false)
            .setBandwidthEstimate(bandwidthEstimate.toLong())
            .setDrcEnabled(false)
            .setEnabledTrackTypesBitfield(if (height != -1) EnabledTrackTypes.VIDEO_ONLY else EnabledTrackTypes.AUDIO_ONLY)

        if (height != -1) {
            clientAbrStateBuilder
                .setStickyResolution(height)
                .setLastManualSelectedResolution(height)
        }

        // Voice boost is opt-in. Tell the server when the user has picked it.
        val selectedAudioMetadata = if (selectedAudioFormat != null) SabrFormatMetadata.from(selectedAudioFormat) else null

        if (selectedAudioMetadata != null && selectedAudioMetadata.isVb) {
            clientAbrStateBuilder.setEnableVoiceBoost(true)
        }

        if (trackType == C.TRACK_TYPE_AUDIO &&
            selectedAudioFormat != null &&
            selectedAudioFormat.metadata != null
        ) {
            for (i in 0 until selectedAudioFormat.metadata!!.length()) {
                if (selectedAudioFormat.metadata!!.get(i) is SabrFormatMetadata) {
                    val audioTrackId = (selectedAudioFormat.metadata!!.get(i) as SabrFormatMetadata).audioTrackId

                    if (audioTrackId != null && audioTrackId.isNotEmpty()) {
                        clientAbrStateBuilder.setAudioTrackId(audioTrackId)
                    }
                }
            }
        }

        val clientAbrState = clientAbrStateBuilder.build()

        val bufferRanges = addBufferingInfoToAbrRequest(trackType, lastSegment)

        val selectedFormats = createSelectedFormatIds(trackType)

        if (isInit) {
            selectedFormats.clear()
        }

        if (bufferRanges.second != null) {
            selectedFormats.add(0, bufferRanges.second!!)
        }

        val request = VideoPlaybackAbrRequest.newBuilder()
            .setClientAbrState(clientAbrState)
            .addAllPreferredVideoFormatIds(getFormatSelector(C.TRACK_TYPE_VIDEO).formatIds)
            .addAllPreferredAudioFormatIds(getFormatSelector(C.TRACK_TYPE_AUDIO).formatIds)
            .addAllPreferredSubtitleFormatIds(getFormatSelector(C.TRACK_TYPE_TEXT).formatIds)
            .addAllSelectedFormatIds(selectedFormats)
            .addAllBufferedRanges(bufferRanges.first)
            .setVideoPlaybackUstreamerConfig(
                ByteString.copyFrom(
                    Base64.decode(videoPlaybackUstreamerConfig!!, Base64.URL_SAFE)
                )
            )
            .setStreamerContext(createStreamerContext(trackType))
            .build()

        lastRequests[trackType] = describeRequest(request, isInit, getSessionId(), sessionOrigin)

        return request
    }

    /**
     * The track's last request (see describeRequest), null for none yet
     */
    @Nullable
    fun getLastRequest(trackType: Int): String? {
        return lastRequests[trackType]
    }

    /**
     * How long ago the session in use was swapped in (see refreshSession), -1 for the stream's first one
     */
    @Synchronized
    fun getSessionAgeMs(): Long {
        return if (sessionStartMs == -1L) -1 else SystemClock.elapsedRealtime() - sessionStartMs
    }

    /**
     * How the session in use came: first, server-asked (with a token or not), or refetched (see describeRequest)
     */
    fun getSessionOrigin(): String {
        return sessionOrigin
    }

    /**
     * Adds buffering information to the ABR request for all active formats.<br></br><br></br>
     *
     * NOTE:
     * On the web, mobile, and TV clients, buffered ranges in combination to player time is what dictates the segments you get.
     * In our case, we are cheating a bit by abusing the player time field (in clientAbrState), setting it to the exact start
     * time value of the segment we want, while YouTube simply uses the actual player time.<br></br><br></br>
     *
     * We don't have to fully replicate this behavior for two reasons:
     * 1. The SABR server will only send so much segments for a given player time. That means players like Shaka would
     * not be able to buffer more than what the server thinks is enough. It would behave like YouTube's.
     * 2. We don't have to know what segment a buffered range starts/ends at. It is easy to do in Shaka, but not in other players.
     *
     * @return The format to discard (if any) - typically formats that are active but not currently requested.
     */
    private fun addBufferingInfoToAbrRequest(
        trackType: Int,
        @Nullable lastSegment: MediaHeader?
    ): Pair<List<BufferedRange>, FormatId?> {
        if (!sabrStreams.containsKey(trackType)) {
            throw IllegalStateException("Active SabrStream not found for track type $trackType")
        }

        val audioFormat = getFormatSelector(C.TRACK_TYPE_AUDIO).getSelectedFormatId()
        val videoFormat = getFormatSelector(C.TRACK_TYPE_VIDEO).getSelectedFormatId()

        var formatToDiscard: FormatId? = null
        val bufferedRanges = ArrayList<BufferedRange>()

        val currentFormat = if (trackType == C.TRACK_TYPE_VIDEO) videoFormat else audioFormat
        val currentFormatKey = currentFormat?.itag ?: -1

        for (activeFormat in arrayOf(videoFormat, audioFormat)) {
            if (activeFormat == null) {
                continue
            }

            val activeFormatKey = activeFormat.itag
            val shouldDiscard = currentFormatKey != activeFormatKey
            val initializedFormat = if (!shouldDiscard && lastSegment != null) lastSegment else getInitializedFormat(activeFormatKey)

            val bufferedRange = if (shouldDiscard) createFullBufferRange(activeFormat) else createPartialBufferRange(initializedFormat)

            if (bufferedRange != null) {
                bufferedRanges.add(bufferedRange)

                if (shouldDiscard) {
                    formatToDiscard = activeFormat
                }
            }
        }

        return Pair(bufferedRanges, formatToDiscard)
    }

    @Nullable
    private fun getInitializedFormat(iTag: Int): MediaHeader? {
        var initializedFormat: MediaHeader? = null

        for (sabrStream in sabrStreams.values) {
            val mediaHeader = sabrStream.getInitializedFormat(iTag)

            if (mediaHeader != null) {
                initializedFormat = mediaHeader
                break
            }
        }

        return initializedFormat
    }

    @NonNull
    private fun getFormatSelector(trackType: Int): FormatSelector {
        val sabrStream = sabrStreams[trackType]

        return sabrStream?.getFormatSelector() ?: emptySelector
    }

    /**
     * Creates a bogus buffered range for a format. Used when we want to signal to the server to not send any
     * segments for this format.
     * @param format - The format to create a full buffer range for.
     * @return A BufferedRange object indicating the entire format is buffered.
     */
    private fun createFullBufferRange(@NonNull format: FormatId): BufferedRange {
        // FIX: of a live stream, every segment from the first. [MAX, MAX] covered none: its server goes by the segment numbers and
        // sent the other track's segment to each request, which threw it away and never got its own (see yt-dlp's consumed range of a
        // discarded format: sequence numbers 0 to max). A video's keeps [MAX, MAX]: with [0, MAX] its server sent the other
        // track's media headers with no format metadata before them, and the init chunk failed (Initialized format not found).
        return BufferedRange.newBuilder()
            .setFormatId(format)
            .setDurationMs(Integer.MAX_VALUE.toLong())
            .setStartTimeMs(0)
            .setStartSegmentIndex(if (isLive()) 0 else Integer.MAX_VALUE)
            .setEndSegmentIndex(Integer.MAX_VALUE)
            .setTimeRange(
                TimeRange.newBuilder()
                    .setDurationTicks(Integer.MAX_VALUE.toLong())
                    .setStartTicks(0)
                    .setTimescale(1_000)
                    .build()
            )
            .build()
    }

    /**
     * Creates a buffered range representing a partially buffered format.
     * @param initializedFormat - The format with initialization data.
     * @return A BufferedRange object with segment information, or null if no metadata is available.
     */
    private fun createPartialBufferRange(initializedFormat: MediaHeader?): BufferedRange? {
        if (initializedFormat == null) {
            return null
        }

        val sequenceNumber = if (initializedFormat.hasSequenceNumber()) initializedFormat.sequenceNumber else 1

        // A live stream's server goes by the times: the segment's own, in ms. With a start at 0 and the duration's ms as ticks of the
        // media's timescale (44100 for audio), the time asked for wasn't buffered, and each request was answered with a seek back to
        // the segment's start and no media (see yt-dlp's buffered ranges)
        if (isLive() && initializedFormat.hasStartMs() && initializedFormat.startMs >= 0) {
            val segmentStartMs = initializedFormat.startMs
            val segmentDurationMs = if (initializedFormat.hasDurationMs()) initializedFormat.durationMs else 0
            return BufferedRange.newBuilder()
                .setFormatId(initializedFormat.formatId)
                .setStartSegmentIndex(sequenceNumber)
                .setEndSegmentIndex(sequenceNumber)
                .setStartTimeMs(segmentStartMs)
                .setDurationMs(segmentDurationMs)
                .setTimeRange(
                    TimeRange.newBuilder()
                        .setTimescale(1_000)
                        .setStartTicks(segmentStartMs)
                        .setDurationTicks(segmentDurationMs)
                        .build()
                )
                .build()
        }

        val timeRange = if (initializedFormat.hasTimeRange()) initializedFormat.timeRange else null
        val timeScale = if (timeRange != null && timeRange.hasTimescale()) timeRange.timescale else 1_000
        val startMs = if (initializedFormat.hasStartMs()) initializedFormat.startMs else 0
        val durationMs = if (initializedFormat.hasDurationMs()) initializedFormat.durationMs else 0
        return BufferedRange.newBuilder()
            .setFormatId(initializedFormat.formatId)
            .setStartSegmentIndex(sequenceNumber) // should be the real start position
            .setEndSegmentIndex(sequenceNumber) // should be the real start position
            .setStartTimeMs(0) // not used
            .setDurationMs(durationMs)
            .setTimeRange(
                TimeRange.newBuilder()
                    .setTimescale(timeScale)
                    .setStartTicks(0) // not used
                    .setDurationTicks(durationMs)
                    .build()
            )
            .build()
    }

    private fun createSelectedFormatIds(trackType: Int): MutableList<FormatId> {
        val formatSelector = getFormatSelector(trackType)

        return ArrayList(formatSelector.formatIds)
    }

    private fun createStreamerContext(trackType: Int): com.liskovsoft.smartyoutubetv2.sabr.protos.videostreaming.StreamerContext {
        val activeStream = sabrStreams[trackType]
            ?: throw IllegalStateException("Active SabrStream not found for track type $trackType")

        return activeStream.createStreamerContext()
    }

    /**
     * Asks for the player response again when the server asks for it (see SabrReloadPlayerError), e.g. as the session expires about
     * 6 h into a video
     */
    fun interface SessionRefresher {
        /**
         * Called on the playback thread, once per ask: the player response is fetched on another thread, and its session given to
         * the callback.
         *
         * @param reloadPlaybackToken the server's, for the player request (see ReloadPlayerResponse), null if it gave none
         */
        fun refresh(@Nullable `reloadPlaybackToken`: String?, callback: SessionCallback)
    }

    fun interface SessionCallback {
        /**
         * On any thread
         *
         * @param session null when there's none (e.g. the fetch failed)
         * @return whether it was swapped in: not one of another client, without the stream's formats, or late
         */
        fun onSession(@Nullable session: SabrSession?): Boolean
    }

    companion object {
        private val TAG = SabrManifest::class.java.simpleName

        /**
         * Of [.liveSegmentTargetDurationSec]: the stream isn't live
         */
        const val NOT_LIVE = -1

        /**
         * A new session asked for (see requestSessionRefresh) and not given in this long: it failed
         */
        @VisibleForTesting
        internal const val SESSION_REFRESH_TIMEOUT_MS = 30_000L

        /**
         * Asked for again this soon after a new session was swapped in: it didn't help
         */
        @VisibleForTesting
        internal const val MIN_SESSION_LIFETIME_MS = 60_000L

        /**
         * A renewal for crawling requests (see requestSessionRenewal) isn't asked for again this soon: a line that slowed for good crawls
         * with every session, and each ask is a player request
         */
        @VisibleForTesting
        internal const val MIN_RENEWAL_INTERVAL_MS = 2 * 60_000L

        internal const val SESSION_FIRST = "first"
        internal const val SESSION_ASKED = "server" + "-asked"
        internal const val SESSION_ASKED_WITH_TOKEN = "server" + "-asked with a token"
        internal const val SESSION_REFETCHED = "refetched"
        internal const val SESSION_RENEWED = "renewed"

        /**
         * The formats a request names, for a refusal's diagnostics: e.g. "init, video 248, audio 251:drc, selected none, session 1 (server-asked)"
         */
        internal fun describeRequest(request: VideoPlaybackAbrRequest, isInit: Boolean, sessionId: Int, sessionOrigin: String): String {
            return (if (isInit) "init" else "media") +
                    ", video " + describeFormats(request.preferredVideoFormatIdsList) +
                    ", audio " + describeFormats(request.preferredAudioFormatIdsList) +
                    ", selected " + describeFormats(request.selectedFormatIdsList) +
                    ", session " + sessionId + " (" + sessionOrigin + ")"
        }

        private fun describeFormats(formats: List<FormatId>): String {
            if (formats.isEmpty()) {
                return "none"
            }

            val result = StringBuilder()

            for (format in formats) {
                if (result.isNotEmpty()) {
                    result.append(' ')
                }

                result.append(format.itag)

                if (format.hasXtags() && !format.xtags.isEmpty()) {
                    result.append(':').append(format.xtags)
                }
            }

            return result.toString()
        }
    }
}
