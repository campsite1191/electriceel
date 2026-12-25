package com.campsite1191.cove.playback.exoplayer.controller
import android.content.Context
import android.os.Build
import android.os.SystemClock
import android.util.Log
import android.view.Surface
import android.view.SurfaceView
import android.view.TextureView
import android.view.View
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.Timeline
import androidx.media3.common.TrackSelectionParameters
import androidx.media3.common.Tracks
import androidx.media3.common.util.StuckPlayerException
import androidx.media3.exoplayer.DecoderCounters
import androidx.media3.exoplayer.ExoPlaybackException
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.analytics.AnalyticsListener
import androidx.media3.exoplayer.source.LoadEventInfo
import androidx.media3.exoplayer.source.MediaLoadData
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.exoplayer.source.MergingMediaSource
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import androidx.media3.extractor.text.Subtitle
import com.campsite1191.cove.BuildConfig
import com.campsite1191.cove.R
import com.campsite1191.cove.config.prefs.PlayerData
import com.campsite1191.cove.config.prefs.PlayerTweaksData
import com.campsite1191.cove.di.PlayerDataEntryPoint
import com.campsite1191.cove.di.PlayerTweaksDataEntryPoint
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaItemFormatInfo
import com.campsite1191.cove.media.sabr.SabrInitParts
import com.campsite1191.cove.media.sabr.SabrMediaSource
import com.campsite1191.cove.media.sabr.SabrSegmentTimes
import com.campsite1191.cove.media.sabr.manifest.SabrManifest
import com.campsite1191.cove.media.sabr.manifest.SabrManifestBuilder
import com.campsite1191.cove.model.Video
import com.campsite1191.cove.playback.autoframerate.VideoFrameRateHint
import com.campsite1191.cove.playback.exoplayer.CrawlCutDataSource
import com.campsite1191.cove.playback.exoplayer.ExoUtils
import com.campsite1191.cove.playback.exoplayer.PlayerMediaSourceFactory
import com.campsite1191.cove.playback.exoplayer.errors.LiveSegmentsGone
import com.campsite1191.cove.playback.exoplayer.errors.TrackErrorFixer
import com.campsite1191.cove.playback.exoplayer.other.CensoredWords.Range
import com.campsite1191.cove.playback.exoplayer.other.FrameDropCodecs
import com.campsite1191.cove.playback.exoplayer.other.FrameRateMeter
import com.campsite1191.cove.playback.exoplayer.other.FrameStepper
import com.campsite1191.cove.playback.exoplayer.other.KeyframeResume
import com.campsite1191.cove.playback.exoplayer.other.RangeMuter
import com.campsite1191.cove.playback.exoplayer.other.SentenceSubtitles
import com.campsite1191.cove.playback.exoplayer.other.TunnelingFallback
import com.campsite1191.cove.playback.exoplayer.other.VolumeBooster
import com.campsite1191.cove.playback.exoplayer.renderer.DebugInfoMediaCodecVideoRenderer
import com.campsite1191.cove.playback.exoplayer.selector.ExoFormatItem
import com.campsite1191.cove.playback.exoplayer.selector.FormatItem
import com.campsite1191.cove.playback.exoplayer.selector.TrackInfoFormatter
import com.campsite1191.cove.playback.exoplayer.selector.TrackSelectorManager
import com.campsite1191.cove.playback.exoplayer.selector.TrackSelectorUtil
import com.campsite1191.cove.playback.exoplayer.selector.track.MediaTrack
import com.campsite1191.cove.playback.exoplayer.selector.track.VideoTrack
import com.campsite1191.cove.playback.models.controllers.LiveEdge
import com.campsite1191.cove.playback.models.listener.PlayerEventListener
import com.campsite1191.cove.util.Utils
import com.campsite1191.cove.util.helpers.Helpers
import java.io.IOException
import java.io.InputStream
import java.lang.ref.WeakReference
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import org.json.JSONArray


class ExoPlayerController(appContext: Context, private val eventListener: PlayerEventListener) : Player.Listener {
    private val context: Context = appContext.applicationContext
    private val mediaSourceFactory = PlayerMediaSourceFactory(appContext)
    private val trackSelectorManager = TrackSelectorManager(appContext)
    private val trackFormatter = TrackInfoFormatter()
    private val trackErrorFixer = TrackErrorFixer(trackSelectorManager).apply {
        updateOnHttpError { responseCode, track, host, failed, switched ->
            onHttpError(responseCode, track, host, failed, switched)
        }
        updateLiveCheck {
            // Held weakly: read once
            val video = videoProp
            video != null && video.isLive
        }
        updateVideoId { videoProp?.videoId }
    }
    private val frameStepper = FrameStepper { positionMs -> onFramePositionChanged(positionMs) }
    private val rangeMuter = RangeMuter { muted -> onMuteChanged(muted) }
    private var onSourceChanged = false
    private var videoRef = WeakReference<Video>(null)
    private var player: ExoPlayer? = null
    private var playerView: PlayerView? = null
    private var volumeBooster: VolumeBooster? = null
    private var isEnded = false
    private var onVideoLoaded: Runnable? = null

    // The volume set, kept while the range muter has the sound off
    private var volume = 1f
    private var isMuted = false

    /**
     * The speed last asked of this player (see #setSpeed), -1 for none
     */
    private var requestedSpeed = -1f

    /**
     * The player's, for its tunneling (see #applyTunnelingForSpeed), null before it's set
     */
    private var trackSelector: DefaultTrackSelector? = null

    /**
     * A seek's discontinuity came, its end not told yet (see #onSeekProcessed). Main thread only.
     */
    private var isSeekPending = false

    /**
     * Of the SABR source prepared, null for another source: its streams can be fetched again (see refreshSabr)
     */
    private var sabrManifest: SabrManifest? = null

    /**
     * The video has a surface to be shown on. Without one (e.g. the sound plays on in the background) no frame is rendered.
     */
    private var hasSurface = false

    /**
     * Of the player set (see setVideoRenderer): the frames it decoded to reach a position
     */
    private var videoRenderer: DebugInfoMediaCodecVideoRenderer? = null
    private var activeProtocolValue: String = ""
    val activeProtocol: String get() = activeProtocolValue

    /**
     * Of the player set (see setSentenceSubtitles): its text renderer's decoders
     */
    private var sentenceSubtitles: SentenceSubtitles? = null

    /**
     * Shown under the first subtitles (see #setSecondSubtitles), kept for the players created after
     */
    private var secondSubtitles: Subtitle? = null

    /**
     * What the video surface tells the display (see #setVideoFrameRateHint), till the player is released
     */
    private var hasFrameRateHint = false
    private var frameRateHint: VideoFrameRateHint? = null

    /**
     * Of the resume going on (see #setResumePositionMs), till it goes back to its keyframe or another seek is made: -1 for none.
     * Main thread only.
     */
    private var resumePositionMs = -1L

    /**
     * An audio segment finished loading since the resume's seek (see #maybeResumeFromKeyframe). Main thread only.
     */
    private var isAudioLoadedSinceResume = false

    /**
     * The keyframe a resume didn't go back to while its audio loaded (see #maybeResumeFromKeyframe), and the resume's position: gone
     * back to once the audio is in, if the decoder is still short of the position. -1 for none. Main thread only.
     */
    private var pendingKeyframeMs = -1L
    private var pendingKeyframeResumeMs = -1L

    /**
     * The keyframe a resume didn't go back to, the decoder told to get to the position sooner, and the resume's position: asked again
     * once that time is up (see #recheckKeyframe). -1 for none. Main thread only.
     */
    private var recheckKeyframeMs = -1L
    private var recheckResumeMs = -1L

    /**
     * Of the resume going on, how many times it was asked again (see KeyframeResume#MAX_RECHECKS), and the decision told last (see
     * VideoStarts#onKeyframeResume): a re-check's says it after it
     */
    private var keyframeRechecks = 0
    private val keyframeRecheck: Runnable = { recheckKeyframe() }

    /**
     * A live stream's segments answer 404 on both tracks, none loaded since (see #onHttpError). Main thread only.
     */
    private val liveSegmentsGone = LiveSegmentsGone()

    /**
     * The player is a card's preview (see EmbedPlayerView), not the one the user watches: told in its failures
     */
    private var isEmbed = false

    /**
     * How the formats tried do (see FormatAttempts): a frame shown means the video works, plus the decoders, the frames dropped
     * and the throughput of the segments
     */
    private val diagnosticsListener = object : AnalyticsListener {
        override fun onSurfaceSizeChanged(eventTime: AnalyticsListener.EventTime, width: Int, height: Int) {
            // 0x0 is none. A surface of a size not known yet is -1x-1.
            val hasSurface = width != 0 || height != 0

            this@ExoPlayerController.hasSurface = hasSurface

            if (hasSurface) {
                // A surface made again gets the hint told to the one before (see sendFrameRateHint)
                sendFrameRateHint()
            }
        }

        override fun onLoadCompleted(
            eventTime: AnalyticsListener.EventTime,
            loadEventInfo: LoadEventInfo,
            mediaLoadData: MediaLoadData
        ) {
            // Muxed (e.g. the URL list's) has the audio too
            if (mediaLoadData.dataType == C.DATA_TYPE_MEDIA &&
                (mediaLoadData.trackType == C.TRACK_TYPE_AUDIO || mediaLoadData.trackType == C.TRACK_TYPE_DEFAULT)
            ) {
                isAudioLoadedSinceResume = true
                maybeResumeFromPendingKeyframe()
            }

            if (mediaLoadData.dataType == C.DATA_TYPE_MEDIA) {
                // The track's 404s before it were the live edge's. Muxed has the audio too.
                if (isVideoLoad(mediaLoadData)) {
                    liveSegmentsGone.onLoaded(true)
                }

                if (mediaLoadData.trackType == C.TRACK_TYPE_AUDIO || mediaLoadData.trackType == C.TRACK_TYPE_DEFAULT) {
                    liveSegmentsGone.onLoaded(false)
                }
            }
        }

        /**
         * Muxed (e.g. the URL list's) is video too
         */
        private fun isVideoLoad(mediaLoadData: MediaLoadData): Boolean = mediaLoadData.trackType == C.TRACK_TYPE_VIDEO || mediaLoadData.trackType == C.TRACK_TYPE_DEFAULT
    }

    init {
        mediaSourceFactory.updateTrackErrorFixer(trackErrorFixer)
        // A SABR stream's new session, swapped in while it plays: its formats' streams expire later
        mediaSourceFactory.updateStreamsRefreshListener { formatInfo -> eventListener.onStreamsRefreshed(formatInfo) }

        applyShield720pFix()
        TrackSelectorUtil.updateVoiceBoostMark(appContext.getString(R.string.audio_voice_boost))
    }

    /**
     * Of the embed player's controller, right after it's made
     */
    fun updateEmbed(isEmbed: Boolean) {
        this.isEmbed = isEmbed

        // A card's preview is its video, not audio only (see PlayerData#setVideoOff): the video off was picked in the constructor
        val playerData = PlayerDataEntryPoint.from(context)

        if (isEmbed && playerData.isVideoOff) {
            // A preview shows its video (by the policy ranking) even with audio only on
            trackSelectorManager.selectVideoByPolicy()
        }
    }

    /**
     * A load's HTTP error: ExoPlayer retries the segment, a fatal one comes again as an engine error.
     */
    private fun onHttpError(
        responseCode: Int,
        track: String,
        host: String?,
        failed: Format?,
        switched: Boolean
    ) {
        Log.e(TAG, "HTTP $responseCode for $track from ${host ?: "unknown"}${if (switched) " (switched codec)" else ""}")

        val goneMs = getLiveSegmentsGoneMs(responseCode, track)

        if (goneMs >= 0) {
            eventListener.onLiveSegmentsGone()
        } else if (TrackErrorFixer.TRACK_TEXT == track && isServerRefusal(responseCode)) {
            // ExoPlayer retries the subtitle every 5.4 s till a seek or a pick makes it fatal
            eventListener.onSubtitleLoadError(responseCode)
        }
    }

    /**
     * Of a live stream's 404 on its audio or video: how long the segments of both tracks have been gone (see LiveSegmentsGone), -1
     * when they aren't
     */
    private fun getLiveSegmentsGoneMs(responseCode: Int, track: String): Long {
        val video = videoProp
        val isVideo = TrackErrorFixer.TRACK_VIDEO == track

        if (responseCode != 404 || video == null || !video.isLive || (!isVideo && TrackErrorFixer.TRACK_AUDIO != track)) {
            return -1
        }

        return liveSegmentsGone.onNotFound(video.videoId, isVideo, SystemClock.elapsedRealtime())
    }

    private fun applyShield720pFix() {
        val playerData = PlayerDataEntryPoint.from(context)
        // No saved video format: the policy ranking unless the video is off (audio only)
        if (playerData.isVideoOff) {
            trackSelectorManager.selectTrack(FormatItem.toMediaTrack(FormatItem.NO_VIDEO))
        } else {
            trackSelectorManager.selectVideoByPolicy()
        }
        // No saved audio format either: the policy ranking unless the sound is off
        if (playerData.isSoundOff) {
            trackSelectorManager.selectTrack(FormatItem.toMediaTrack(FormatItem.NO_AUDIO))
        } else {
            trackSelectorManager.selectAudioByPolicy()
        }
        trackSelectorManager.selectTrack(FormatItem.toMediaTrack(playerData.getFormat(FormatItem.TYPE_SUBTITLE)))
    }

    /**
     * The video's metadata, on the MediaItem of the source opened next (see PlaybackController#updateMediaSessionMetadata)
     */
    fun updateMediaMetadata(mediaMetadata: MediaMetadata?) {
        mediaSourceFactory.updateMediaMetadata(mediaMetadata)
    }

    fun openSabr(formatInfo: MediaItemFormatInfo) {
        activeProtocolValue = "SABR"
        val mediaSource = buildSource { mediaSourceFactory.fromSabrFormatInfo(formatInfo) }
        openMediaSource(mediaSource)
    }

    /**
     * The streams of the SABR video playing, fetched again before they expire: the source goes on with them (see
     * SabrManifestBuilder#refresh), its buffer plays on
     *
     * @return whether they were put in use: not when another source plays, or they don't fit it (e.g. other formats)
     */
    fun refreshSabr(formatInfo: MediaItemFormatInfo): Boolean {
        val manifest = sabrManifest

        return player != null && manifest != null && SabrManifestBuilder.refresh(manifest, formatInfo)
    }

    fun openDash(formatInfo: MediaItemFormatInfo) {
        activeProtocolValue = "DASH"
        val mediaSource = buildSource { mediaSourceFactory.fromDashFormatInfo(formatInfo) }
        openMediaSource(mediaSource)
    }

    fun openDash(dashManifest: InputStream) {
        activeProtocolValue = "DASH"
        val mediaSource = buildSource { mediaSourceFactory.fromDashManifest(dashManifest) }
        openMediaSource(mediaSource)
    }

    fun openDashUrl(dashManifestUrl: String) {
        activeProtocolValue = "DASH"
        val mediaSource = buildSource { mediaSourceFactory.fromDashManifestUrl(dashManifestUrl) }
        openMediaSource(mediaSource)
    }

    fun openHlsUrl(hlsPlaylistUrl: String) {
        activeProtocolValue = "HLS"
        val mediaSource = buildSource { mediaSourceFactory.fromHlsPlaylist(hlsPlaylistUrl) }
        openMediaSource(mediaSource)
    }

    fun openUrlList(urlList: List<String>) {
        activeProtocolValue = "Progressive"
        val mediaSource = buildSource { mediaSourceFactory.fromUrlList(urlList) }
        openMediaSource(mediaSource)
    }

    fun openMerged(formatInfo: MediaItemFormatInfo, hlsPlaylistUrl: String) {
        activeProtocolValue = "DASH+HLS"
        val dashMediaSource = buildSource { mediaSourceFactory.fromDashFormatInfo(formatInfo) }
        val hlsMediaSource = buildSource { mediaSourceFactory.fromHlsPlaylist(hlsPlaylistUrl) }
        openMediaSource(MergingMediaSource(dashMediaSource, hlsMediaSource))
    }

    fun openMerged(dashManifest: InputStream, hlsPlaylistUrl: String) {
        activeProtocolValue = "DASH+HLS"
        val dashMediaSource = buildSource { mediaSourceFactory.fromDashManifest(dashManifest) }
        val hlsMediaSource = buildSource { mediaSourceFactory.fromHlsPlaylist(hlsPlaylistUrl) }
        openMediaSource(MergingMediaSource(dashMediaSource, hlsMediaSource))
    }

    /**
     * Its time, a step of the start's open stage (see VideoStarts#timeOpenValue)
     */
    private fun buildSource(build: () -> MediaSource): MediaSource = build()

    private fun openMediaSource(mediaSource: MediaSource) {
        val player = player ?: return

        resumePositionMs = -1 // the previous source's
        pendingKeyframeMs = -1
        cancelKeyframeRecheck()
        frameStepper.reset()
        rangeMuter.reset()
        // Fixes occasional video artifacts and problems with quality switching. The decoders are kept (see #resetPlayerState): their init
        // took 0.6-1.9 s of each start on Q9Z128AF and MGVXCBXR.
        resetPlayerState()
        updateQualityInfo("")

        trackSelectorManager.updateMergedSource(mediaSource is MergingMediaSource)
        trackSelectorManager.invalidate()
        onSourceChanged = true
        val video = videoProp
        // Each controller's part, of those that take long (see PlaybackPresenter#onSourceChanged)
        eventListener.onSourceChanged(video)
        // The engine its factory was built with: the settings may give another by now (see PlayerMediaSourceFactory#getBuiltEngine)
        sabrManifest = (mediaSource as? SabrMediaSource)?.manifestValue
        player.setMediaSource(mediaSource)
        player.prepare()
    }

    val positionMsValue: Long get() {
        val player = player ?: return -1

        val framePositionMs = frameStepper.positionMsValue

        return if (framePositionMs != -1L) framePositionMs else player.currentPosition
    }

    /**
     * NOTE: Pos gathered from content block data may slightly exceed video duration
     * (e.g. 302200 when duration is 302000).
     */
    fun updatePositionMs(positionMs: Long) {
        // Not made: the resume going on and its keyframe stay as they are
        if (isRewindRefused(positionMs)) {
            return
        }

        resumePositionMs = -1 // another seek: the resume's is done with
        pendingKeyframeMs = -1
        cancelKeyframeRecheck()

        // Url list videos at load stage has undefined (-1) length. So, we need to remove length check.
        if (canSeekTo(positionMs)) {
            // A live one's says where it was and the live end, which a jump to the end went by (2M1DY5CD -BwLZBMKW4g): the end as the
            // player's screen gives it (see PlaybackController#getDurationMs), the video's live duration for a SABR window longer than a
            // day, not the window's 48 h
            val video = videoProp
            val isLive = video != null && video.isLive
            var liveEndMs = -1L

            if (isLive) {
                val durationMs = durationMsValue
                val liveDurationMs = video.liveDurationMs
                liveEndMs = if (durationMs > Video.MAX_LIVE_DURATION_MS && liveDurationMs != 0L) liveDurationMs else durationMs
            }

            player?.let {
                it.seekTo(positionMs)
            }
        }
    }

    /**
     * A seek back on a live stream its server plays at one position only (see LiveEdge#isRewindRefused): not made, by this controller
     * or by the player's controls and the media session, which seek without it (see PlaybackController). A SABR source's only: the same
     * stream's format URLs gave each segment asked for, back to 24 h.
     *
     * @param positionMs where to, C.TIME_UNSET for the default position (a live stream's live one)
     */
    fun isRewindRefused(positionMs: Long): Boolean {
        val manifest = sabrManifest
        val player = player

        return player != null && manifest != null && positionMs != C.TIME_UNSET &&
            LiveEdge.isRewindRefused(manifest.isPinnedToLiveEdge(), positionMs, player.currentPosition)
    }

    /**
     * Of a live stream, how long before now the window the player has ends (its manifest's, as the server's clock gave it): C.TIME_UNSET
     * when unknown (e.g. no timeline yet). See VideoStarts#onSeek.
     */
    private val liveWindowEndAgoMs: Long get() {
        val player = player ?: return C.TIME_UNSET

        val timeline = player.currentTimeline
        val windowIndex = player.currentMediaItemIndex

        if (timeline.isEmpty || windowIndex >= timeline.windowCount) {
            return C.TIME_UNSET
        }

        val window = timeline.getWindow(windowIndex, Timeline.Window())

        if (!window.isDynamic || window.windowStartTimeMs == C.TIME_UNSET || window.durationUs == C.TIME_UNSET) {
            return C.TIME_UNSET
        }

        return System.currentTimeMillis() - (window.windowStartTimeMs + window.durationUs / 1000)
    }

    /**
     * A resume (see VideoStateController): played from the keyframe before the position, once it's known (see #onDecodedFromKeyframe).
     * Before, every frame from that keyframe to the position was decoded unseen first (AWHPECZK zTkEMVxv6F8: 1661 ms for 210 frames
     * of a 4K stream on a Shield). Its keyframes aren't known before the seek (SABR has no segment index, DASH loads it later), so
     * SeekParameters.PREVIOUS_SYNC can't do it, and a global one would make SponsorBlock skip again and again. Only when the decoder
     * would take longer to get to the position than going back costs (see #maybeResumeFromKeyframe).
     */
    fun updateResumePositionMs(positionMs: Long) {
        // Not made (see #setPositionMs, which says so): no resume begins
        if (isRewindRefused(positionMs)) {
            updatePositionMs(positionMs)
            return
        }

        isAudioLoadedSinceResume = false
        updatePositionMs(positionMs)
        resumePositionMs = if (canSeekTo(positionMs)) positionMs else -1
        keyframeRechecks = 0
    }

    private fun canSeekTo(positionMs: Long): Boolean = player != null && positionMs >= 0 && positionMs <= durationMsValue

    /**
     * On the playback thread: the decoder started from this keyframe to reach the position (see DebugInfoMediaCodecVideoRenderer)
     */
    private fun onDecodedFromKeyframe(keyframeUs: Long, positionUs: Long) {
        Utils.post { maybeResumeFromKeyframe(keyframeUs, positionUs) }
    }

    /**
     * The resume goes back to the keyframe: its frames are shown from there at once. The samples before the position aren't kept (see
     * PlayerFactory#createLoadControl): a resume may load its segment again.
     */
    private fun maybeResumeFromKeyframe(keyframeUs: Long, positionUs: Long) {
        val player = player ?: return
        val resumeMs = resumePositionMs

        if (resumeMs < 0) {
            return
        }

        // Decoded to another position: not the resume's (e.g. the video track enabled later, where a resume had none). Its start says
        // so: a resume's decision went to the log only (see VideoStarts#onKeyframeResume).
        if (abs(positionUs / 1_000 - resumeMs) > 1) {
            Log.d(TAG, "Keyframe resume: another position")
            return
        }

        resumePositionMs = -1
        // At or just past it, in ms: a seek before it would find no keyframe in the buffer, and load the segment again
        val keyframeMs = (keyframeUs + 999) / 1_000

        if (keyframeUs < 0 || resumeMs <= keyframeMs) {
            return
        }

        if (!isKeyframeWorthGoingBack(resumeMs, keyframeMs, false, false)) {
            return
        }

        // The audio's first segment still loading: the seek back drops it and asks for the audio again (CX17FXZW 18:04:16: 1.65 s more
        // for it, the start took 4.6 s, where the other resumes played 54-116 ms after their seek). The decoder goes on to the position.
        // A segment's times don't tell where the audio starts: SABR's are of the segment before, or none, till one comes.
        if (!isAudioLoadedSinceResume) {
            // Gone back to once it's in, if the decoder hasn't reached the position by then (V9H5DRS0 20:21:31: the audio came 333 ms
            // later, then 1.9 s more went to 228 4K frames; F0SVV9N8 18:32:49: 4 ms later, then 1.5 s)
            Log.d(TAG, String.format("Resume at %s ms, not from the keyframe at %s ms yet: its audio is still loading", resumeMs, keyframeMs))
            tellKeyframeDecision("audio loading", false)
            pendingKeyframeMs = keyframeMs
            pendingKeyframeResumeMs = resumeMs
            return
        }

        Log.d(TAG, String.format("Resume from the keyframe at %s ms, not %s ms", keyframeMs, resumeMs))
        player.seekTo(keyframeMs)
        // After its seek, which ends the decision before
        tellKeyframeDecision("gone back", false)
    }

    /**
     * A resume not gone back to its keyframe, the decoder told to get to the position sooner (see #isKeyframeWorthGoingBack): asked
     * again once that time is up, while the decoder is short of the position. Gone back then, when it still saves the time going back
     * costs: an Amlogic box's AV1 decoder took 1.3 s where 408 ms was told (NBFFQG45 G1hi8wvhDjk 17:28:06).
     */
    private fun recheckKeyframe() {
        val player = player ?: return
        val keyframeMs = recheckKeyframeMs
        val resumeMs = recheckResumeMs
        recheckKeyframeMs = -1
        recheckResumeMs = -1

        if (keyframeMs < 0 || player.playbackState == Player.STATE_READY || abs(player.currentPosition - resumeMs) > 1) {
            return
        }

        keyframeRechecks++

        if (!isKeyframeWorthGoingBack(resumeMs, keyframeMs, false, true)) {
            return
        }

        // The audio's first segment still loading: gone back to once it's in (see #maybeResumeFromKeyframe)
        if (!isAudioLoadedSinceResume) {
            Log.d(TAG, String.format("Resume at %s ms, not from the keyframe at %s ms yet on its re-check: its audio is still loading", resumeMs, keyframeMs))
            tellKeyframeDecision("audio loading", true)
            pendingKeyframeMs = keyframeMs
            pendingKeyframeResumeMs = resumeMs
            return
        }

        Log.d(TAG, String.format("Resume from the keyframe at %s ms, not %s ms, on its re-check", keyframeMs, resumeMs))
        player.seekTo(keyframeMs)
        tellKeyframeDecision("gone back", true)
    }

    /**
     * To the start (see VideoStarts#onKeyframeResume): a re-check's after the decision before it
     *
     * @param isRecheck made again once the time told left was up (see #recheckKeyframe)
     */
    private fun tellKeyframeDecision(decision: String, isRecheck: Boolean) {
        Log.d(TAG, "Keyframe resume: $decision" + if (isRecheck) " (re-check)" else "")
    }

    private fun cancelKeyframeRecheck() {
        recheckKeyframeMs = -1
        recheckResumeMs = -1
        Utils.removeCallbacks(keyframeRecheck)
    }

    /**
     * The audio of a resume came in after its keyframe was known (see #maybeResumeFromKeyframe): back to the keyframe, if the decoder is
     * still on its way to the position. Not once the player is ready there: its first frame is up.
     */
    private fun maybeResumeFromPendingKeyframe() {
        val player = player ?: return
        val keyframeMs = pendingKeyframeMs
        val resumeMs = pendingKeyframeResumeMs
        pendingKeyframeMs = -1
        pendingKeyframeResumeMs = -1

        if (keyframeMs < 0 || player.playbackState == Player.STATE_READY || abs(player.currentPosition - resumeMs) > 1) {
            return
        }

        // Asked again now: the decoder went on while the audio loaded, and may be at the position or nearly
        // A re-check's (see #recheckKeyframe) is said after the decision before it
        val isRecheck = keyframeRechecks > 0

        if (!isKeyframeWorthGoingBack(resumeMs, keyframeMs, true, isRecheck)) {
            return
        }

        Log.d(TAG, String.format("Resume from the keyframe at %s ms, not %s ms, its audio in", keyframeMs, resumeMs))
        player.seekTo(keyframeMs)
        tellKeyframeDecision("gone back", isRecheck)
    }

    /**
     * Going back to the keyframe gets the resume's first frame up sooner than the decoder's way to the position (see KeyframeResume):
     * not once the decoder is there. Why not goes to the start too (see VideoStarts#onKeyframeResume).
     *
     * @param isAfterAudio asked again once the resume's audio came in (see #maybeResumeFromPendingKeyframe)
     * @param isRecheck asked again once the time told left was up (see #recheckKeyframe). Not gone back to, it's asked again then,
     *                  KeyframeResume#MAX_RECHECKS times at most.
     */
    private fun isKeyframeWorthGoingBack(
        resumeMs: Long,
        keyframeMs: Long,
        isAfterAudio: Boolean,
        isRecheck: Boolean
    ): Boolean {
        val renderer = videoRenderer

        // This runs after the main thread's other work, and the decoder went on meanwhile: 292 ms later, the 58 frames to the position
        // were decoded and its frame shown. Going back then threw it away, showed 1:19 after 1:20, and played 282 ms later (6EZTNXBF).
        if (renderer != null && renderer.hasReachedPosition()) {
            Log.d(TAG, String.format("Resume at %s ms, not from the keyframe at %s ms: the decoder is there", resumeMs, keyframeMs))
            tellKeyframeDecision("decoder there", isRecheck)
            return false
        }

        val player = player ?: return false
        val format = player.videoFormat
        val skipStartMs = renderer?.skipStartMs ?: -1
        val gapMs = resumeMs - keyframeMs
        val frameRate = format?.frameRate ?: Format.NO_VALUE.toFloat()
        val height = format?.height ?: Format.NO_VALUE
        val decodedFrames = renderer?.skippedToPosition ?: 0
        val decodingMs = if (skipStartMs >= 0) SystemClock.elapsedRealtime() - skipStartMs else 0

        // A keyframe the decoder gets to the position from sooner than going back costs isn't gone back to (see KeyframeResume). Asked
        // again once that time is up.
        if (!KeyframeResume.isWorthIt(gapMs, frameRate, height, decodedFrames, decodingMs)) {
            val remainingMs = KeyframeResume.getRemainingMs(gapMs, frameRate, height, decodedFrames, decodingMs)
            Log.d(TAG, String.format("Resume at %s ms, not from the keyframe at %s ms: the decoder gets there sooner", resumeMs, keyframeMs))
            tellKeyframeDecision("not worth it ($remainingMs ms left)", isRecheck)

            if (keyframeRechecks < KeyframeResume.MAX_RECHECKS) {
                Utils.removeCallbacks(keyframeRecheck)
                recheckKeyframeMs = keyframeMs
                recheckResumeMs = resumeMs
                Utils.postDelayed(keyframeRecheck, KeyframeResume.getRecheckDelayMs(remainingMs))
            }

            return false
        }

        return true
    }

    val bufferedPositionMs: Long get() = player?.bufferedPosition ?: -1

    val durationMsValue: Long get() {
        val player = player ?: return -1

        val duration = player.duration
        return if (duration != C.TIME_UNSET) duration else -1
    }

    fun updatePlayWhenReady(play: Boolean) {
        val player = player ?: return

        if (player.playWhenReady != play) {
        }

        player.playWhenReady = play
    }

    val playWhenReady: Boolean get() = player?.playWhenReady ?: false

    fun isPlaying(): Boolean = ExoUtils.isPlaying(player)

    fun isLoading(): Boolean = ExoUtils.isLoading(player)

    fun isBuffering(): Boolean = ExoUtils.isBuffering(player)

    fun containsMedia(): Boolean = player?.playbackState != Player.STATE_IDLE && player != null

    fun release() {
        trackSelectorManager.release()
        mediaSourceFactory.release()
        releasePlayer()
        playerView = null
        // Don't destroy it (needed inside the bridge)!
    }

    fun updatePlayer(player: ExoPlayer) {
        this.player = player
        // A new player starts at its default speed
        requestedSpeed = -1f
        player.addListener(this)
        // Set by the view after this (see onSurfaceSizeChanged)
        hasSurface = false
        player.addAnalyticsListener(diagnosticsListener)
        rangeMuter.updatePlayer(player)
    }

    /**
     * Enables [nextFrame]. Pass the video renderer of the player set with [setPlayer].
     */
    fun updateVideoRenderer(renderer: DebugInfoMediaCodecVideoRenderer?) {
        frameStepper.updatePlayer(player, renderer)
        videoRenderer = renderer

        if (renderer != null) {
            renderer.updateKeyframeListener { keyframeUs: Long, positionUs: Long -> onDecodedFromKeyframe(keyframeUs, positionUs) }
        }

        sendFrameRateHint()
    }

    /**
     * Of the player set (see setVideoRenderer), null when none
     */
    val videoRendererProp: DebugInfoMediaCodecVideoRenderer? get() = videoRenderer

    fun resendFrameRateHint() {
        sendFrameRateHint()
    }

    /**
     * The frame rate the video surface tells the display it plays at (see VideoFrameRateHint), null for none: given to the video renderer
     * of the player set, and of one set after, till the player is released
     */
    fun updateVideoFrameRateHint(hint: VideoFrameRateHint?) {
        // The same again (e.g. the AFR applied again): the renderer has it, given as it was set (see setVideoRenderer)
        if (hasFrameRateHint && Helpers.equals(frameRateHint, hint)) {
            return
        }

        hasFrameRateHint = true
        frameRateHint = hint
        sendFrameRateHint()
    }

    private fun sendFrameRateHint() {
        if (!hasFrameRateHint) {
            return
        }

        // Told to the surface itself: Media3's own Surface#setFrameRate calls are off (see PlayerFactory), so the app's hint is the
        // one the surface gets.
        val surfaceView = playerView?.videoSurfaceView
        var surface: Surface? = null
        var releaseSurface = false

        if (surfaceView is SurfaceView) {
            surface = surfaceView.holder.surface
        } else if (surfaceView is TextureView) {
            val surfaceTexture = surfaceView.surfaceTexture
            if (surfaceTexture != null) {
                surface = Surface(surfaceTexture)
                releaseSurface = true
            }
        }

        var failed = surface == null || !surface.isValid

        if (!failed) {
            try {
                val hint = frameRateHint
                if (hint != null) {
                    surface?.setFrameRate(hint.frameRate, hint.changeFrameRateStrategy)
                } else {
                    surface?.setFrameRate(0f, Surface.FRAME_RATE_COMPATIBILITY_DEFAULT)
                }
            } catch (e: IllegalArgumentException) {
                failed = true
            } finally {
                if (releaseSurface) {
                    surface?.release()
                }
            }
        }

        videoRenderer?.setSurfaceFrameRateHint(frameRateHint, failed)
    }

    /**
     * The decoders of the text renderer of the player set with [setPlayer] (see TvRenderersFactory#getSentenceSubtitles): they show
     * the second subtitles (see #setSecondSubtitles)
     */
    fun updateSentenceSubtitles(sentenceSubtitles: SentenceSubtitles?) {
        this.sentenceSubtitles = sentenceSubtitles

        if (sentenceSubtitles != null && secondSubtitles != null) {
            sentenceSubtitles.updateSecond(secondSubtitles)
        }
    }

    /**
     * A second subtitle file shown under the first subtitles, at once (see SecondSubtitles), null for none. Kept for the players
     * created after.
     */
    fun updateSecondSubtitles(subtitle: Subtitle?) {
        secondSubtitles = subtitle

        sentenceSubtitles?.updateSecond(subtitle)
    }

    /**
     * Pauses (if playing) and shows the next frame. Live streams aren't stepped.
     */
    fun nextFrame() {
        val video = videoProp
        if (video != null && video.isLive) {
            return
        }

        frameStepper.stepForward()
    }

    fun updatePlayerView(playerView: PlayerView?) {
        this.playerView = playerView
    }

    fun updateTrackSelector(trackSelector: DefaultTrackSelector) {
        trackSelectorManager.updateTrackSelector(trackSelector)
        this.trackSelector = trackSelector

        // Let the device keep compressed audio in its decoder (offload) where it supports it: less CPU/power in the
        // background. A no-op on devices/formats without support, and never while tunneling (the sink decides).
        trackSelector.setParameters(
            trackSelector.buildUponParameters().setAudioOffloadPreferences(
                TrackSelectionParameters.AudioOffloadPreferences.Builder()
                    .setAudioOffloadMode(TrackSelectionParameters.AudioOffloadPreferences.AUDIO_OFFLOAD_MODE_ENABLED)
                    .setIsGaplessSupportRequired(false)
                    .setIsSpeedChangeSupportRequired(false)
                    .build()
            )
        )

        // Not after it froze the picture or stalled the player in this run (see TunnelingFallback)
        if (isTunnelingAllowed()) {
            // Enable tunneling if supported by the current media and device configuration.
            trackSelector.setParameters(trackSelector.buildUponParameters().setTunnelingEnabled(true))
        }
    }

    /**
     * The setting is on, and it wasn't turned off in this run (see TunnelingFallback)
     */
    private fun isTunnelingAllowed(): Boolean = trackSelector != null && PlayerTweaksDataEntryPoint.from(context).isTunneledPlaybackEnabled &&
        !TunnelingFallback.isOff(context)

    /**
     * Tunneled at 1x only, as it is again when 1x is set again: a tunneled decoder shows its frames on the audio's clock, and the audio
     * can't change its speed while tunneled (see DefaultAudioSink, "speed adjustment is not possible while using tunneling").
     * C80HM6HQ #1: 11 s after the user set 0.25x, the tunneled decoder showed no frame for 20 s while the position went on, and
     * tunneling was turned off for the rest of the run (and counted toward suspending it on the device) for a freeze the speed made.
     * The track selector's change takes the renderers through a new configuration: a short buffering, as a track change's.
     */
    private fun applyTunnelingForSpeed(speed: Float) {
        if (!isTunnelingAllowed()) {
            return
        }

        val trackSelector = trackSelector ?: return
        val isTunneled = trackSelector.parameters.tunnelingEnabled
        val isTunneledSpeed = abs(speed - 1f) < 0.001f

        if (isTunneled != isTunneledSpeed) {
            Log.d(TAG, String.format("Tunneling %s at the speed %s", if (isTunneledSpeed) "on" else "off", speed))
            trackSelector.setParameters(trackSelector.buildUponParameters().setTunnelingEnabled(isTunneledSpeed))
        }
    }

    fun updateVideo(video: Video?) {
        videoRef = WeakReference(video)
        // A dialog pick of another video is gone (nothing persists across videos)
        trackSelectorManager.updateCurrentVideoId(video?.videoId)
    }

    val videoProp: Video? get() = videoRef.get()

    val videoFormats: List<FormatItem> get() = ExoFormatItem.from(trackSelectorManager.videoTracks) ?: emptyList()

    fun hasHiddenHdrFormats(): Boolean = trackSelectorManager.hasHiddenHdrFormats()

    val audioFormats: List<FormatItem> get() = ExoFormatItem.from(trackSelectorManager.audioTracks) ?: emptyList()

    val subtitleFormats: List<FormatItem> get() = ExoFormatItem.from(trackSelectorManager.subtitleTracks) ?: emptyList()

    fun selectVideoByPolicy() {
        trackSelectorManager.selectVideoByPolicy()
    }

    fun selectAudioByPolicy() {
        trackSelectorManager.selectAudioByPolicy()
    }

    fun selectFormat(formatItem: FormatItem?) {
        if (formatItem != null) {
            val track = formatItem.track ?: return
            val selectedFormatItem = getSelectedFormat(track.rendererIndex)
            if (formatItem != selectedFormatItem) {
                trackSelectorManager.selectTrack(track)
                eventListener.onTrackSelected(formatItem)
            }
        }
    }

    val videoFormatValue: FormatItem? get() {
        val format = getSelectedFormat(TrackSelectorManager.RENDERER_INDEX_VIDEO)
        val meter = FrameRateMeter.of(videoRenderer)

        if (meter != null && format is ExoFormatItem) {
            format.updateMeasuredFrameRate(meter.getFrameRate(format.formatId, getFormatFrameRate(format)))
        }

        return format
    }

    /**
     * The format's own frame rate (see Format#frameRate), -1 if not known: FormatItem#getFrameRate takes 30 then
     */
    private fun getFormatFrameRate(format: FormatItem): Float {
        val track = format.track
        val trackFormat = track?.format

        return trackFormat?.frameRate ?: -1f
    }

    val audioFormat: FormatItem? get() = getSelectedFormat(TrackSelectorManager.RENDERER_INDEX_AUDIO)

    val subtitleFormat: FormatItem? get() = getSelectedFormat(TrackSelectorManager.RENDERER_INDEX_SUBTITLE)

    private fun getSelectedFormat(rendererIndex: Int): FormatItem? = ExoFormatItem.from(trackSelectorManager.getSelectedTrack(rendererIndex))

    override fun onTracksChanged(tracks: Tracks) {
        Log.d(TAG, "onTracksChanged: start: groups length: " + tracks.groups.size)

        if (tracks.groups.isEmpty()) {
            Log.i(TAG, "onTracksChanged: Hmm. Strange. Received empty groups, no selections. Why is this happens only on next/prev videos?")
            return
        }

        notifyOnVideoLoad()

        trackFormatter.resetFormats()

        var videoFormat: Format? = null

        for (group in tracks.groups) {
            for (i in 0 until group.length) {
                if (group.isTrackSelected(i)) {
                    val format = group.getTrackFormat(i)

                    eventListener.onTrackChanged(ExoFormatItem.from(format))

                    trackFormatter.applyFormat(format)

                    if (group.type == C.TRACK_TYPE_VIDEO) {
                        videoFormat = format
                    }
                }
            }
        }

        playerView?.onVideoFormatChanged(videoFormat?.let { ExoFormatItem.from(it) })

        updateQualityInfo(trackFormatter.qualityLabelValue)

    }

    private fun notifyOnVideoLoad() {
        if (onSourceChanged) {
            onSourceChanged = false

            eventListener.onVideoLoaded(videoProp)

            onVideoLoaded?.run()
        }
    }

    override fun onPlayerError(error: PlaybackException) {
        Log.e(TAG, "onPlayerError: $error")

        // NOTE: Player is released at this point. So, there is no sense to restore the playback here.

        val nested: Throwable = error.cause ?: error

        // Media3's stuck detector (see PlayerFactory): name the stall that ended playback
        if (nested is StuckPlayerException) {
            Log.e(TAG, "onStuckPlayerDetected: type=" + nested.stuckType + ", timeoutMs=" + nested.timeoutMs)
        }

        if (error is ExoPlaybackException) {
            eventListener.onEngineError(error.type, error.rendererIndex, nested)
        } else {
            eventListener.onEngineError(ExoPlaybackException.TYPE_UNEXPECTED, TrackSelectorManager.RENDERER_INDEX_UNKNOWN, nested)
        }
    }

    override fun onPlaybackStateChanged(playbackState: Int) {
        handlePlayerStateChanged(player?.playWhenReady ?: false, playbackState)
    }

    override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
        handlePlayerStateChanged(playWhenReady, player?.playbackState ?: Player.STATE_IDLE)
    }

    private fun handlePlayerStateChanged(playWhenReady: Boolean, playbackState: Int) {
        if (BuildConfig.DEBUG) {
            Log.d(TAG, "onPlayerStateChanged: " + TrackSelectorUtil.stateToString(playbackState))
        }

        if (isSeekPending && (playbackState == Player.STATE_READY || playbackState == Player.STATE_ENDED)) {
            onSeekProcessed()
        }

        val isPlayPressed = Player.STATE_READY == playbackState && playWhenReady
        val isPausePressed = Player.STATE_READY == playbackState && !playWhenReady
        val isPlaybackEnded = Player.STATE_ENDED == playbackState && playWhenReady
        val isBuffering = Player.STATE_BUFFERING == playbackState && playWhenReady

        // Fix chapters (seek and play) after playback ends
        if (isPlaybackEnded && isEnded) {
            return
        }

        if (playWhenReady) {
            frameStepper.onPlay()
        }

        if (isPlayPressed) {
            // Audio only (video off, see PlayerData#setVideoOff): no frame comes, the start is timed to its sound. 0PH4WF62 10:46:44: an
            // audio-only open ready in 3.5 s read as a 24 s start, timed to the first frame after the user turned the video on.
            val isAudioOnly = !isEmbed && PlayerDataEntryPoint.from(context).isVideoOff
            eventListener.onPlay()
        } else if (isPausePressed) {
            eventListener.onPause()
        } else if (isPlaybackEnded) {
            eventListener.onPlayEnd()
            isEnded = true
        } else if (isBuffering) {
            eventListener.onBuffering()
        } else if (Player.STATE_BUFFERING == playbackState) {
            // Paused while it buffers: no pause is told the controllers (see ErrorFixerController#onLongBuffering), the stall going on
            // ends for the formats tried (RFH1606Q #100: its third stall counted on through a pause, 3 stalls of 209 s against 10.5 s)
            // Its resume is a catch-up, as a seek's
        } else if (Player.STATE_IDLE == playbackState && playWhenReady) {
            // Played with no media (e.g. a live stream that ended, stopped at its end, see VideoLoaderController#stopEndedLive): the
            // UI's play, the media keys', a remote's and a media session's all come here, none of them through the UI's listener
            eventListener.onPlayClicked()
        }

        if (positionMsValue < durationMsValue) {
            isEnded = false
        }
    }

    override fun onPositionDiscontinuity(
        oldPosition: Player.PositionInfo,
        newPosition: Player.PositionInfo,
        reason: Int,
    ) {
        Log.e(TAG, "onPositionDiscontinuity")

        val player = player

        if (reason == Player.DISCONTINUITY_REASON_SEEK) {
            isSeekPending = true
            // A seek landing in what's buffered may never leave the ready state (no state change to tell its end by):
            // told after this dispatch, once the state has settled, if it's ready then.
            Utils.post {
                if (isSeekPending && this.player != null && this.player?.playbackState == Player.STATE_READY) {
                    onSeekProcessed()
                }
            }
            frameStepper.onSeek()
            // Any seek (SponsorBlock, chapters, remote, not only the UI's): its buffering comes before onSeekProcessed and isn't a stall
            // Where it's sent, as the player tells it till the seek is done
            if (player != null) {
            }
        }

        rangeMuter.onSeek()

        // Fix video loop on 480p with legacy codes enabled
        if (reason == Player.DISCONTINUITY_REASON_AUTO_TRANSITION && player != null) {
            player.stop()
            eventListener.onPlayEnd()
        }
    }

    // Media3 has no seek-processed callback: a seek's end is told when the player is ready again after it (see #handlePlayerStateChanged)
    private fun onSeekProcessed() {
        isSeekPending = false
        eventListener.onSeekEnd()
    }

    /**
     * Its speed changed (see #setSpeed): the diagnostics' time played goes on at it, and its frame drops are reported again
     */
    override fun onPlaybackParametersChanged(playbackParameters: PlaybackParameters) {
        CrawlCutDataSource.playbackSpeed = playbackParameters.speed
    }

    val speedValue: Float get() = player?.playbackParameters?.speed ?: -1f

    /**
     * Keeps the user's pitch effect (see PlayerData#getPitch): the speed is set again after every seek (see
     * VideoStateController#onBuffering), and without time stretching that put the pitch back to the speed's.
     */
    fun updateSpeed(speed: Float) {
        val player = player
        if (player != null && speed > 0) {
            requestedSpeed = speed
            applyTunnelingForSpeed(speed)
            player.playbackParameters =
                PlaybackParameters(speed, toPlayerPitch(speed, pitchEffect, isTimeStretching()))

            trackFormatter.updateSpeed(speed)
            updateQualityInfo(trackFormatter.qualityLabelValue)
            eventListener.onSpeedChanged(speed)
        }
    }

    /**
     * The pitch effect, without the speed's part when the pitch follows the speed (see #toPlayerPitch)
     */
    val pitchValue: Float get() {
        val player = player ?: return -1f
        val parameters = player.playbackParameters
        return toPitchEffect(parameters.speed, parameters.pitch, isTimeStretching())
    }

    fun updatePitch(pitch: Float) {
        val player = player
        if (player != null && pitch > 0) {
            // The speed asked for: the player tells its parameters once its playback thread has taken them, so the speed set just
            // before (e.g. at a video's start) would be undone
            val speed = if (requestedSpeed > 0) requestedSpeed else player.playbackParameters.speed
            player.playbackParameters = PlaybackParameters(speed, toPlayerPitch(speed, pitch, isTimeStretching()))
        }
    }

    /**
     * The user's pitch effect, 1 for none
     */
    private val pitchEffect: Float get() {
        val pitch = PlayerDataEntryPoint.from(context).pitch
        return if (pitch > 0) pitch else 1.0f
    }

    private fun isTimeStretching(): Boolean = PlayerTweaksDataEntryPoint.from(context).isAudioTimeStretchingEnabled

    fun updateVolume(volume: Float) {
        val player = player
        if (player != null && volume >= 0) {
            this.volume = min(volume, 1f)
            player.volume = if (isMuted) 0f else this.volume
        }
    }

    val volumeValue: Float get() = player?.let { if (isMuted) volume else it.volume } ?: 1f

    /**
     * Mutes the sound during the ranges of the video that's open (see CensoredWords). Opening another video drops them.
     */
    fun updateMuteRanges(ranges: List<Range>?) {
        rangeMuter.updateRanges(ranges)
    }

    private fun onMuteChanged(muted: Boolean) {
        val player = player
        if (player == null) {
            isMuted = false
            return
        }

        if (muted && !isMuted) {
            volume = player.volume
        }

        isMuted = muted
        player.volume = if (muted) 0f else volume
    }

    /**
     * Fixes video artifacts when switching to the next video.<br></br>
     * ...
     */
    fun resetPlayerState() {
        // FIX: the hint is the video before's (see setVideoFrameRateHint): a surface made again before the next video's hint was told the
        // rate of before. The surface there keeps it, not switched back and forth.
        if (hasFrameRateHint) {
            hasFrameRateHint = false
            frameRateHint = null
        }

        if (containsMedia()) {
            val player = player ?: return
            if (isEmbed) {
            } else {
                // Before the stop, which the playback thread takes after it
                player.setForegroundMode(true)
            }

            player.stop()
        }
    }

    fun updateOnVideoLoaded(onVideoLoaded: Runnable?) {
        this.onVideoLoaded = onVideoLoaded
    }

    private fun onFramePositionChanged(positionMs: Long) {
        playerView?.updateFramePositionMs(positionMs)
    }

    private fun updateQualityInfo(qualityInfoStr: String?) {
        if (qualityInfoStr != null) {
            playerView?.updateQualityInfo(qualityInfoStr)
        }
    }

    private fun applyVolumeBoost(volume: Float) {
        val player = player ?: return

        val booster = volumeBooster
        if (booster != null) {
            player.removeListener(booster)
            volumeBooster = null
        }

        // 5.1 audio cannot be boosted (format isn't supported error)
        // also, other 2.0 tracks in 5.1 group is already too loud. so cancel them too.
        if (volume > 1f && !contains51Audio()) {
            val newBooster = VolumeBooster(true, volume, null)
            volumeBooster = newBooster
            player.addListener(newBooster)
        }
    }

    private fun contains51Audio(): Boolean {
        val audioTracks = trackSelectorManager.audioTracks ?: return false

        for (track in audioTracks) {
            if (TrackSelectorUtil.is51Audio(track.format)) {
                return true
            }
        }

        return false
    }

    private fun releasePlayer() {
        cancelKeyframeRecheck()
        sabrManifest = null
        frameStepper.updatePlayer(null, null)
        videoRenderer = null
        activeProtocolValue = ""
        sentenceSubtitles = null
        // The next video's is given once it's known: till then the surface keeps the one it has, not switched back and forth
        hasFrameRateHint = false
        frameRateHint = null
        rangeMuter.updatePlayer(null)

        val player = player ?: return

        try {
            player.removeListener(this)
            player.removeAnalyticsListener(diagnosticsListener)
            player.stop() // Cause input lags due to high cpu load?
            player.clearVideoSurface()
            player.release()
        } catch (e: ArrayIndexOutOfBoundsException) { // thrown on stop()
            e.printStackTrace()
        } finally {
            this.player = null
        }
    }

    companion object {
        private const val TAG = "ExoPlayerController"

        /**
         * A main-thread hold this long in the window of frame drops: they're the device's catch-up after it (see #isDropsAtHold). The
         * Proeletronic box's start drops each came with a 0.5-1.1 s hold.
         */
        private const val DROPS_HOLD_MS = 500L

        /**
         * Before the drops' window of a start, a hold this long before it counts too (see #isDropsAtHold)
         */
        private const val START_HOLD_LOOKBACK_MS = 1_000L

        /**
         * Of a start's first 10 s faster than 1x, the frames dropped that count it against its kind (see #maybeAddSpeedDrops): under a
         * frame_drops report's quarter of the frames, over what a kind that keeps up drops (VP9 1080p75 on the Sansui: 9 of 808)
         */
        private const val START_SPEED_DROPS_RATIO = 0.05
        private const val START_SPEED_DROPS_MIN = 20

        /**
         * The player's pitch for the pitch effect: without time stretching the pitch follows the speed, the effect on top of it
         */
        fun toPlayerPitch(speed: Float, pitchEffect: Float, isTimeStretching: Boolean): Float = if (isTimeStretching) pitchEffect else speed * pitchEffect

        /**
         * The pitch effect of the player's pitch (see #toPlayerPitch)
         */
        fun toPitchEffect(speed: Float, playerPitch: Float, isTimeStretching: Boolean): Float = if (isTimeStretching || speed <= 0) playerPitch else playerPitch / speed

        /**
         * Too many requests, or the server's error: it answers the same when asked again soon (see #onHttpError)
         */
        private fun isServerRefusal(responseCode: Int): Boolean = responseCode == 429 || responseCode == 500 || responseCode == 502 || responseCode == 503 || responseCode == 504
    }
}
