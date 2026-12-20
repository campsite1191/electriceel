package com.campsite1191.cove.smartyoutubetv2.common.exoplayer.controller

import android.content.Context
import android.os.Build
import android.os.SystemClock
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
import android.util.Log
import com.campsite1191.cove.mediaserviceinterfaces.data.MediaItemFormatInfo
import com.campsite1191.cove.sharedutils.helpers.Helpers
import com.campsite1191.cove.smartyoutubetv2.common.BuildConfig
import com.campsite1191.cove.smartyoutubetv2.common.R
import com.campsite1191.cove.smartyoutubetv2.common.app.models.data.Video
import com.campsite1191.cove.smartyoutubetv2.common.app.models.playback.controllers.LiveEdge
import com.campsite1191.cove.smartyoutubetv2.common.app.models.playback.listener.PlayerEventListener
import com.campsite1191.cove.smartyoutubetv2.common.autoframerate.VideoFrameRateHint
import com.campsite1191.cove.smartyoutubetv2.common.diagnostics.Connections
import com.campsite1191.cove.smartyoutubetv2.common.diagnostics.FormatAttempts
import com.campsite1191.cove.smartyoutubetv2.common.diagnostics.HeapContents
import com.campsite1191.cove.smartyoutubetv2.common.diagnostics.LastState
import com.campsite1191.cove.smartyoutubetv2.common.diagnostics.LoadErrors
import com.campsite1191.cove.smartyoutubetv2.common.diagnostics.MainThreadHolds
import com.campsite1191.cove.smartyoutubetv2.common.diagnostics.PlaybackHealth
import com.campsite1191.cove.smartyoutubetv2.common.diagnostics.PlaybackSpeed
import com.campsite1191.cove.smartyoutubetv2.common.diagnostics.PlaybackThreadHolds
import com.campsite1191.cove.smartyoutubetv2.common.diagnostics.PlayerCommands
import com.campsite1191.cove.smartyoutubetv2.common.diagnostics.PlayerFailure
import com.campsite1191.cove.smartyoutubetv2.common.diagnostics.Plays
import com.campsite1191.cove.smartyoutubetv2.common.diagnostics.RendererWaits
import com.campsite1191.cove.smartyoutubetv2.common.diagnostics.VideoDecoderState
import com.campsite1191.cove.smartyoutubetv2.common.diagnostics.VideoStarts
import com.campsite1191.cove.smartyoutubetv2.common.exoplayer.ExoUtils
import com.campsite1191.cove.smartyoutubetv2.common.exoplayer.PlayerMediaSourceFactory
import com.campsite1191.cove.smartyoutubetv2.common.exoplayer.errors.LiveSegmentsGone
import com.campsite1191.cove.smartyoutubetv2.common.exoplayer.errors.TrackErrorFixer
import com.campsite1191.cove.smartyoutubetv2.common.exoplayer.other.CensoredWords.Range
import com.campsite1191.cove.smartyoutubetv2.common.exoplayer.other.FrameDropCodecs
import com.campsite1191.cove.smartyoutubetv2.common.exoplayer.other.FrameRateMeter
import com.campsite1191.cove.smartyoutubetv2.common.exoplayer.other.FrameStepper
import com.campsite1191.cove.smartyoutubetv2.common.exoplayer.other.KeyframeResume
import com.campsite1191.cove.smartyoutubetv2.common.exoplayer.other.RangeMuter
import com.campsite1191.cove.smartyoutubetv2.common.exoplayer.other.SentenceSubtitles
import com.campsite1191.cove.smartyoutubetv2.common.exoplayer.other.TunnelingFallback
import com.campsite1191.cove.smartyoutubetv2.common.exoplayer.other.VolumeBooster
import com.campsite1191.cove.smartyoutubetv2.common.exoplayer.renderer.DebugInfoMediaCodecVideoRenderer
import com.campsite1191.cove.smartyoutubetv2.common.exoplayer.selector.ExoFormatItem
import com.campsite1191.cove.smartyoutubetv2.common.exoplayer.selector.FormatItem
import com.campsite1191.cove.smartyoutubetv2.common.exoplayer.selector.TrackInfoFormatter
import com.campsite1191.cove.smartyoutubetv2.common.exoplayer.selector.TrackSelectorManager
import com.campsite1191.cove.smartyoutubetv2.common.exoplayer.selector.TrackSelectorUtil
import com.campsite1191.cove.smartyoutubetv2.common.exoplayer.selector.track.MediaTrack
import com.campsite1191.cove.smartyoutubetv2.common.exoplayer.selector.track.VideoTrack
import com.campsite1191.cove.smartyoutubetv2.common.prefs.PlayerData
import com.campsite1191.cove.smartyoutubetv2.common.prefs.PlayerTweaksData
import com.campsite1191.cove.smartyoutubetv2.common.utils.Utils
import com.campsite1191.cove.smartyoutubetv2.sabr.SabrInitParts
import com.campsite1191.cove.smartyoutubetv2.sabr.SabrMediaSource
import com.campsite1191.cove.smartyoutubetv2.sabr.SabrSegmentTimes
import com.campsite1191.cove.smartyoutubetv2.sabr.manifest.SabrManifest
import com.campsite1191.cove.smartyoutubetv2.sabr.manifest.SabrManifestBuilder
import org.json.JSONArray
import java.io.IOException
import java.io.InputStream
import java.lang.ref.WeakReference
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

class ExoPlayerController(appContext: Context, private val eventListener: PlayerEventListener) :
    Player.Listener {
    private val context: Context = appContext.applicationContext
    private val mediaSourceFactory = PlayerMediaSourceFactory(appContext)
    private val trackSelectorManager = TrackSelectorManager(appContext)
    private val trackFormatter = TrackInfoFormatter()
    private val trackErrorFixer = TrackErrorFixer(trackSelectorManager).apply {
        setOnHttpError { responseCode, track, host, failed, switched ->
            onHttpError(responseCode, track, host, failed, switched)
        }
        setLiveCheck {
            // Held weakly: read once
            val video = getVideo()
            video != null && video.isLive
        }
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
    private val health = PlaybackHealth()

    private val healthCheck: Runnable = Runnable { checkHealth() }

    /**
     * When the next check of the playback is due ([SystemClock.elapsedRealtime]), -1 for none: one that runs later tells how
     * late (see #postHealthCheck)
     */
    private var healthCheckDueMs = -1L

    /**
     * Where the player was when the seeks going on began (see AnalyticsListener#onSeekStarted), -1 when unknown. Main thread only.
     */
    private var seekFromMs = -1L

    /**
     * A seek's discontinuity came, its end not told yet (see #onSeekProcessed). Main thread only.
     */
    private var isSeekPending = false

    /**
     * It played since the player was prepared with its source: playing again is a resume (see PlaybackHealth#onResumed), not the start
     */
    private var hasPlayedSource = false

    /**
     * Of the SABR source prepared, null for another source: its streams can be fetched again (see refreshSabr)
     */
    private var sabrManifest: SabrManifest? = null

    /**
     * The video has a surface to be shown on. Without one (e.g. the sound plays on in the background) no frame is rendered.
     */
    private var hasSurface = false

    /**
     * Since the source was prepared, the times the surface was lost (see #onSurfaceSizeChanged) and when it last was; when the surface
     * went, -1 while it has one or it's not known (none since the player was set). Main thread only.
     */
    private var surfaceLosses = 0
    private var lastSurfaceLossMs = -1L
    private var surfaceLostAtMs = -1L

    /**
     * The video decoder's counters, from its enabling (see AnalyticsListener#onDecoderEnabled), and the frames dropped told of them so
     * far: the rest is told at a release (see #flushDroppedFrames). Null for none. Main thread only.
     */
    private var dropCounters: DecoderCounters? = null
    private var toldDrops = 0L

    /**
     * Of the player set (see setVideoRenderer): the frames it decoded to reach a position
     */
    private var videoRenderer: DebugInfoMediaCodecVideoRenderer? = null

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
    private var keyframeDecision: String? = null
    private val keyframeRecheck = Runnable { recheckKeyframe() }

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
        override fun onRenderedFirstFrame(
            eventTime: AnalyticsListener.EventTime,
            surface: Any,
            renderedFrameTimeUs: Long
        ) {
            FormatAttempts.onVideoRendered()
            VideoStarts.onFirstFrame(getFirstFrame())
        }

        override fun onSurfaceSizeChanged(eventTime: AnalyticsListener.EventTime, width: Int, height: Int) {
            // 0x0 is none. A surface of a size not known yet is -1x-1.
            val hasSurface = width != 0 || height != 0
            val nowMs = SystemClock.elapsedRealtime()

            // Lost: told with the health failures (see #addSamplingDetails)
            if (this@ExoPlayerController.hasSurface && !hasSurface) {
                surfaceLosses++
                surfaceLostAtMs = nowMs
                lastSurfaceLossMs = nowMs
            } else if (hasSurface) {
                surfaceLostAtMs = -1
            }

            this@ExoPlayerController.hasSurface = hasSurface

            if (hasSurface) {
                // A surface made again gets the hint told to the one before (see sendFrameRateHint)
                sendFrameRateHint()
            }
        }

        override fun onVideoInputFormatChanged(
            eventTime: AnalyticsListener.EventTime,
            format: Format,
            reuseEvaluation: androidx.media3.exoplayer.DecoderReuseEvaluation?
        ) {
            // What the decoder plays, when the tracks didn't tell it (see FormatAttempts#onTracks)
            FormatAttempts.onVideoFormat(format)
        }

        override fun onVideoDecoderInitialized(
            eventTime: AnalyticsListener.EventTime,
            decoderName: String,
            initializedTimestampMs: Long,
            initializationDurationMs: Long
        ) {
            FormatAttempts.onDecoder(true, decoderName)
            VideoStarts.onDecoder(true, decoderName, initializationDurationMs)
        }

        override fun onAudioDecoderInitialized(
            eventTime: AnalyticsListener.EventTime,
            decoderName: String,
            initializedTimestampMs: Long,
            initializationDurationMs: Long
        ) {
            FormatAttempts.onDecoder(false, decoderName)
            VideoStarts.onDecoder(false, decoderName, initializationDurationMs)
        }

        /**
         * The video decoder's counters, from its enabling: its drops are told from them (see #onDroppedVideoFrames, #flushDroppedFrames)
         */
        override fun onVideoEnabled(eventTime: AnalyticsListener.EventTime, decoderCounters: DecoderCounters) {
            dropCounters = decoderCounters
            toldDrops = 0
        }

        /**
         * Told every 50 frames dropped (see DefaultRenderersFactory#MAX_DROPPED_VIDEO_FRAME_COUNT_TO_NOTIFY), or as the renderer stops
         */
        override fun onDroppedVideoFrames(
            eventTime: AnalyticsListener.EventTime,
            droppedFrames: Int,
            elapsedMs: Long
        ) {
            toldDrops += droppedFrames
            FormatAttempts.onDroppedFrames(droppedFrames)
        }

        /**
         * Before the seek's discontinuity (see #onPositionDiscontinuity), once till it's processed: a seek made meanwhile is from here
         * too
         */
        override fun onSeekStarted(eventTime: AnalyticsListener.EventTime) {
            seekFromMs = eventTime.currentPlaybackPositionMs
        }

        override fun onLoadStarted(
            eventTime: AnalyticsListener.EventTime,
            loadEventInfo: LoadEventInfo,
            mediaLoadData: MediaLoadData
        ) {
            // Asked of, here: one that never answers has a server too. Not the subtitles': their server isn't the video's.
            if (isTimedLoad(mediaLoadData) &&
                (isVideoLoad(mediaLoadData) || mediaLoadData.trackType == C.TRACK_TYPE_AUDIO)
            ) {
                FormatAttempts.onRequest(loadEventInfo.uri?.host)
            }

            if (isTimedLoad(mediaLoadData)) {
                VideoStarts.onLoadStarted(
                    mediaLoadData.dataType == C.DATA_TYPE_MEDIA_INITIALIZATION,
                    isVideoLoad(mediaLoadData),
                    mediaLoadData.trackType == C.TRACK_TYPE_AUDIO,
                    loadEventInfo.elapsedRealtimeMs,
                    getMediaStartMs(mediaLoadData)
                )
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

            // A SABR segment's start, as its media header said (the chunk's own was guessed when asked for), -1 when none came. Taken once:
            // for the formats tried and the start's record.
            val segmentStartMs =
                if (isTimedLoad(mediaLoadData)) SabrSegmentTimes.take(loadEventInfo.dataSpec.uri.toString()) else -1

            // What a SABR init response held, for the start's row of an init asked for again (see SabrInitParts). Taken once.
            if (mediaLoadData.dataType == C.DATA_TYPE_MEDIA_INITIALIZATION) {
                val initParts = SabrInitParts.take(loadEventInfo.dataSpec.uri.toString())

                if (isTimedLoad(mediaLoadData)) {
                    VideoStarts.onInitParts(
                        isVideoLoad(mediaLoadData),
                        mediaLoadData.trackType == C.TRACK_TYPE_AUDIO,
                        initParts
                    )
                }
            }

            if (mediaLoadData.dataType == C.DATA_TYPE_MEDIA) {
                val isVideo = isVideoLoad(mediaLoadData)
                val isAudio = mediaLoadData.trackType == C.TRACK_TYPE_AUDIO
                // A SABR answer for a track that brought no segment brought no media: a live stream's head wait (see
                // DefaultSabrChunkSource#maybeWaitForLiveSegment), its bounds only its request's guess (6BX0H5B1 kdzde6WEifE: "loaded 5000
                // ahead" on both tracks, 0 video input buffers)
                val isSabr = sabrManifest != null
                val hasMedia = !isSabr || !(isVideo || isAudio) || segmentStartMs >= 0
                FormatAttempts.onLoad(
                    loadEventInfo.bytesLoaded, loadEventInfo.loadDurationMs, isVideo, isAudio,
                    getLoadStartMs(mediaLoadData, segmentStartMs), getLoadEndMs(mediaLoadData, segmentStartMs), hasMedia
                )

                // The track's 404s before it were the live edge's. Muxed has the audio too.
                if (isVideoLoad(mediaLoadData)) {
                    liveSegmentsGone.onLoaded(true)
                }

                if (mediaLoadData.trackType == C.TRACK_TYPE_AUDIO || mediaLoadData.trackType == C.TRACK_TYPE_DEFAULT) {
                    liveSegmentsGone.onLoaded(false)
                }
            }

            if (isTimedLoad(mediaLoadData)) {
                VideoStarts.onLoad(
                    mediaLoadData.dataType == C.DATA_TYPE_MEDIA_INITIALIZATION,
                    isVideoLoad(mediaLoadData),
                    mediaLoadData.trackType == C.TRACK_TYPE_AUDIO,
                    loadEventInfo.elapsedRealtimeMs - loadEventInfo.loadDurationMs,
                    loadEventInfo.elapsedRealtimeMs,
                    loadEventInfo.bytesLoaded,
                    if (segmentStartMs >= 0) segmentStartMs else getMediaStartMs(mediaLoadData),
                    segmentStartMs >= 0
                )
            }
        }

        /**
         * A load cut off while the video starts, e.g. by a seek: the start's row for it (2M1DY5CD -BwLZBMKW4g: nothing was recorded
         * loading between a live start's init chunks and its third jump to the live end, whose media loads then needed new connections)
         */
        override fun onLoadCanceled(
            eventTime: AnalyticsListener.EventTime,
            loadEventInfo: LoadEventInfo,
            mediaLoadData: MediaLoadData
        ) {
            if (isTimedLoad(mediaLoadData)) {
                VideoStarts.onLoadCanceled(
                    mediaLoadData.dataType == C.DATA_TYPE_MEDIA_INITIALIZATION,
                    isVideoLoad(mediaLoadData),
                    mediaLoadData.trackType == C.TRACK_TYPE_AUDIO,
                    loadEventInfo.elapsedRealtimeMs - loadEventInfo.loadDurationMs,
                    loadEventInfo.elapsedRealtimeMs,
                    loadEventInfo.bytesLoaded
                )
            }
        }

        /**
         * The player tries it again after a wait, or fails: either is a gap in the start without it (see LoadErrors)
         */
        override fun onLoadError(
            eventTime: AnalyticsListener.EventTime,
            loadEventInfo: LoadEventInfo,
            mediaLoadData: MediaLoadData,
            error: IOException,
            wasCanceled: Boolean
        ) {
            LoadErrors.onLoadError(
                loadEventInfo.elapsedRealtimeMs - loadEventInfo.loadDurationMs,
                loadEventInfo.elapsedRealtimeMs,
                mediaLoadData.dataType,
                mediaLoadData.trackType,
                error
            )
        }

        /**
         * A segment of the media or its initialization (see VideoStarts)
         */
        private fun isTimedLoad(mediaLoadData: MediaLoadData): Boolean =
            mediaLoadData.dataType == C.DATA_TYPE_MEDIA || mediaLoadData.dataType == C.DATA_TYPE_MEDIA_INITIALIZATION

        /**
         * Where in the media the load's segment begins, -1 for not known
         */
        private fun getMediaStartMs(mediaLoadData: MediaLoadData): Long =
            if (mediaLoadData.mediaStartTimeMs != C.TIME_UNSET && mediaLoadData.mediaStartTimeMs >= 0) {
                mediaLoadData.mediaStartTimeMs
            } else {
                -1
            }

        /**
         * Where a media load begins in the video, for the formats tried (see FormatAttempts#onLoad): a SABR segment's where its header
         * said (see SabrSegmentTimes), as the start's record has it, else where its request guessed. Negative when unknown.
         */
        private fun getLoadStartMs(mediaLoadData: MediaLoadData, segmentStartMs: Long): Long =
            if (segmentStartMs >= 0) segmentStartMs else mediaLoadData.mediaStartTimeMs

        /**
         * Where it ends: of a SABR segment whose header told its start, the length its request guessed (a segment's) from there. MN33MSW2
         * #5's last video load "ended" 2.8 s behind a position already played (videoLoadedAheadMs -2766), where its request had guessed
         * it, while the load in flight ran at 37.8 Mbps. A response may bring more segments: where its last ends isn't told (see
         * SabrSegmentTimes). Negative when unknown.
         */
        private fun getLoadEndMs(mediaLoadData: MediaLoadData, segmentStartMs: Long): Long {
            val startMs = mediaLoadData.mediaStartTimeMs
            val endMs = mediaLoadData.mediaEndTimeMs

            if (segmentStartMs < 0 || startMs == C.TIME_UNSET || endMs == C.TIME_UNSET || endMs <= startMs) {
                return endMs
            }

            return segmentStartMs + (endMs - startMs)
        }

        /**
         * Muxed (e.g. the URL list's) is video too
         */
        private fun isVideoLoad(mediaLoadData: MediaLoadData): Boolean =
            mediaLoadData.trackType == C.TRACK_TYPE_VIDEO || mediaLoadData.trackType == C.TRACK_TYPE_DEFAULT
    }

    init {
        mediaSourceFactory.setTrackErrorFixer(trackErrorFixer)
        // A SABR stream's new session, swapped in while it plays: its formats' streams expire later
        mediaSourceFactory.setStreamsRefreshListener { formatInfo -> eventListener.onStreamsRefreshed(formatInfo) }

        applyShield720pFix()
        TrackSelectorUtil.setVoiceBoostMark(appContext.getString(R.string.audio_voice_boost))
    }

    /**
     * Of the embed player's controller, right after it's made
     */
    fun setEmbed(isEmbed: Boolean) {
        this.isEmbed = isEmbed

        // A card's preview is its video, not audio only (see PlayerData#setVideoOff): the video off was picked in the constructor
        val playerData = PlayerData.instance(context)

        if (isEmbed && playerData.isVideoOff()) {
            // A preview shows its video (by the policy ranking) even with audio only on
            trackSelectorManager.selectVideoByPolicy()
        }
    }

    /**
     * To the player failure log: ExoPlayer retries the segment, a fatal one comes again as an engine error
     */
    private fun onHttpError(
        responseCode: Int,
        track: String,
        host: String?,
        failed: Format?,
        switched: Boolean
    ) {
        // Where the formats came from, as for the other failures: a SABR stream's HTTP 401s told neither (CX17FXZW #1-#4)
        val failure = PlayerFailure.create(context, PlayerFailure.KIND_TRACK_LOAD_ERROR)
            .video(getVideo())
            .embed(isEmbed)
            .source(FormatAttempts.getClient(), FormatAttempts.getProtocol())
            .http(responseCode, track, host, failed)

        val player = player
        if (player != null) {
            failure.position(player.currentPosition, player.duration)
                .formats(getVideoFormat(), getAudioFormat())
        }

        // A card's preview refused: how old its formats were, whether cached, and its fetch's answers (3FE9JHPQ, see FormatAttempts)
        if (isEmbed && (responseCode == 401 || responseCode == 403)) {
            val video = getVideo()
            FormatAttempts.addRefusedPreviewDetails(failure, video?.videoId ?: FormatAttempts.getVideoId())
        }

        if (switched) {
            failure.action("select_other_codec")

            // Given up on: ExoPlayer retries the segments of one it hasn't
            if (PlayerFailure.TRACK_AUDIO == track || PlayerFailure.TRACK_VIDEO == track) {
                FormatAttempts.onStreamFailed(PlayerFailure.TRACK_VIDEO == track)
            }
        }

        val goneMs = getLiveSegmentsGoneMs(responseCode, track)

        try {
            if (goneMs >= 0) {
                // A fix, with its actions recorded (see ErrorFixerController#onLiveSegmentsGone)
                failure.detail("liveSegmentsGoneMs", goneMs)
                eventListener.onLiveSegmentsGone(failure)
            } else if (PlayerFailure.TRACK_TEXT == track && isServerRefusal(responseCode)) {
                // A fix when it happens, with its actions recorded (see ErrorFixerController#onSubtitleLoadError): ExoPlayer retries the
                // subtitle every 5.4 s till a seek or a pick makes it fatal (EQ82C19S: 219 requests; 5BNBH1NN: 108, 5 reloads)
                eventListener.onSubtitleLoadError(failure, responseCode)
            }
        } finally {
            failure.record()
        }
    }

    /**
     * Of a live stream's 404 on its audio or video: how long the segments of both tracks have been gone (see LiveSegmentsGone), -1
     * when they aren't
     */
    private fun getLiveSegmentsGoneMs(responseCode: Int, track: String): Long {
        val video = getVideo()
        val isVideo = PlayerFailure.TRACK_VIDEO == track

        if (responseCode != 404 || video == null || !video.isLive || !isVideo && PlayerFailure.TRACK_AUDIO != track) {
            return -1
        }

        return liveSegmentsGone.onNotFound(video.videoId, isVideo, SystemClock.elapsedRealtime())
    }

    /**
     * The failures that throw no error (see PlaybackHealth): the video never shows or freezes, frames drop, it stalls again and
     * again, the sound is silent
     */
    private fun checkHealth() {
        val player = player ?: return

        try {
            val sample = PlaybackHealth.Sample()
            sample.nowMs = SystemClock.elapsedRealtime()
            sample.tickLateMs = if (healthCheckDueMs >= 0) max(0, sample.nowMs - healthCheckDueMs) else -1
            sample.attempt = FormatAttempts.getAttemptId()
            sample.videoId = FormatAttempts.getVideoId()
            sample.isPlaying = player.playWhenReady && player.playbackState == Player.STATE_READY
            // Not buffering: a freeze it ends is the user's doing, or the app's (see PlaybackHealth#onSample)
            sample.isPaused = !player.playWhenReady && player.playbackState == Player.STATE_READY
            sample.positionMs = player.currentPosition
            val video = getVideo()
            sample.isLive = video != null && video.isLive || player.isCurrentWindowDynamic
            // Not shown, the video isn't checked
            sample.hasVideo = player.videoFormat != null && hasSurface
            sample.hasVideoFormat = player.videoFormat != null
            sample.hasSurface = hasSurface
            sample.isViewInFront = Plays.isViewInFront()
            sample.hasAudio = player.audioFormat != null
            sample.isMuted = isMuted || player.volume == 0f
            sample.stalls = FormatAttempts.getStalls()
            sample.stallMs = FormatAttempts.getStallMs()
            sample.longestStallMs = FormatAttempts.getLongestStallMs()
            sample.longestUnfailedStallMs = FormatAttempts.getLongestUnfailedStallMs()
            sample.playedMs = FormatAttempts.getPlayedMs()

            val counters = player.videoDecoderCounters

            if (counters != null) {
                counters.ensureUpdated()

                // Unknown, not none: a tunneled decoder that doesn't report each frame it shows (see isRenderedCountKnown)
                val renderer = videoRenderer
                if (renderer == null || renderer.isRenderedCountKnown()) {
                    sample.renderedFrames = counters.renderedOutputBufferCount.toLong()
                    sample.droppedFrames = counters.droppedBufferCount.toLong()
                    sample.droppedToKeyframes = counters.droppedToKeyframeCount.toLong()
                }

                sample.inputBuffers = counters.queuedInputBufferCount.toLong()
            }

            // For the failures recorded elsewhere and the fixes that depend on it (e.g. a long stall's, see ErrorFixerController)
            val renderer = videoRenderer
            sample.videoBufferedAheadMs = getVideoBufferedAheadMs(renderer, sample.positionMs)
            sample.nextFrameDueInMs = renderer?.getNextFrameDueInMs() ?: -1
            val durationMs = player.duration
            sample.durationMs = if (durationMs != C.TIME_UNSET && !sample.isLive) durationMs else -1
            val isTunneling = renderer != null && renderer.isTunneling()
            VideoDecoderState.onSample(
                sample.inputBuffers, sample.renderedFrames, isTunneling,
                renderer?.getTunneledFrames()
            )

            // The renderer goes on with the same video when only the audio is switched: its first frame isn't rendered again.
            // Its counters start over each time it's enabled, so frames rendered are of the format tried.
            if (sample.hasVideo && sample.renderedFrames > 0 && !FormatAttempts.isVideoRendered()) {
                FormatAttempts.onVideoRendered()
            }

            sample.isVideoRendered = FormatAttempts.isVideoRendered()

            for (kind in health.onSample(sample)) {
                recordHealthFailure(kind, sample)
            }

            onStartFrames(health.takeStartFrames())
            // For an app exit to tell (see AppExits)
            LastState.onPlayer(context, true, sample.isPlaying)
        } catch (e: RuntimeException) {
            Log.e(TAG, "Can't check the playback: " + e.message)
        } finally {
            if (player != null) {
                postHealthCheck(health.getTickMs())
            }
        }
    }

    /**
     * The next check of the playback (see #checkHealth), in that long: when it's due, for it to tell how late it ran. 500 ms apart at
     * the start, T26RECBZ #1 had no sample for 2.1 s: the main thread was held up, and nothing said so.
     */
    private fun postHealthCheck(delayMs: Long) {
        healthCheckDueMs = SystemClock.elapsedRealtime() + delayMs
        Utils.postDelayed(healthCheck, delayMs)
    }

    /**
     * Of the video track alone, how far past the position its samples are loaded (see
     * DebugInfoMediaCodecVideoRenderer#getBufferedAheadUs): the player's buffered position is the least of its tracks. -1 when unknown.
     */
    private fun getVideoBufferedAheadMs(renderer: DebugInfoMediaCodecVideoRenderer?, positionMs: Long): Long {
        val aheadUs = renderer?.getBufferedAheadUs() ?: C.TIME_UNSET

        if (aheadUs == C.TIME_END_OF_SOURCE) {
            // Loaded to its end
            val durationMs = getDurationMs()

            return if (durationMs >= 0) max(0, durationMs - positionMs) else -1
        }

        // Behind the position is none ahead
        return if (aheadUs != C.TIME_UNSET) max(0, aheadUs / 1_000) else -1
    }

    private fun recordHealthFailure(kind: String, sample: PlaybackHealth.Sample) {
        val player = player ?: return

        val failure = PlayerFailure.create(context, kind)
            .video(getVideo())
            .embed(isEmbed)
            .position(sample.positionMs, player.duration)
            .formats(getVideoFormat(), getAudioFormat())
            .source(FormatAttempts.getClient(), FormatAttempts.getProtocol())
            .detail("renderedFrames", sample.renderedFrames)
            .detail("droppedFrames", sample.droppedFrames)
            .detail("droppedToKeyframes", sample.droppedToKeyframes)
            .detail("inputBuffers", sample.inputBuffers)
            .detail("bufferedMs", player.bufferedPosition - sample.positionMs)
            .detail("stalls", sample.stalls)
            .detail("stallMs", sample.stallMs)
            .detail("longestStallMs", sample.longestStallMs)
            .detail("playedMs", sample.playedMs)

        if (PlaybackHealth.KIND_START_FROZEN == kind) {
            failure.detail("frozenMs", health.getStartFrozenMs())
            failure.detail("clockStill", health.isStartClockStill())
        }

        // The clock stood still with no AudioTrack position past 0: the player waited for its audio to start (9EABRFQF #1, D8W9FGTK #1)
        if (PlaybackHealth.KIND_START_FROZEN == kind && health.isStartClockStill() ||
            PlaybackHealth.KIND_VIDEO_FROZEN == kind && health.isClockStuck()
        ) {
            failure.detail("noAudioPosition", health.isClockStillWithoutAudio())
        }

        // What held the main thread longest since the source was prepared: a health sample 1.6 s late, its frames dropped after, didn't
        // tell what ran (GBA6VF5G #1, 8NVP9A7A #1)
        MainThreadHolds.addDetails(failure)
        addSamplingDetails(failure, sample)

        // And the playback thread's, with the collections that ran, over the drops' window: a renderer that stood still while a chunk
        // landed on its thread, or the collector, isn't a decoder that can't keep up (8GM3WZN2)
        if (PlaybackHealth.KIND_FRAME_DROPS == kind) {
            PlaybackThreadHolds.addDetails(failure, health.getDropsWindowMs(sample.nowMs))
        }

        // The clock crawled: how long, how far it moved meanwhile and the frames shown (see PlaybackHealth#KIND_CLOCK_CRAWL)
        if (PlaybackHealth.KIND_CLOCK_CRAWL == kind) {
            val crawlFrames = health.getCrawlFrames()
            failure.detail("crawlMs", health.getCrawlMs())
            failure.detail("crawlMovedMs", health.getCrawlMovedMs())
            failure.detail("crawlFrames", if (crawlFrames >= 0) crawlFrames else null)
            failure.detail("crawlShown", health.isCrawlShown())
        }

        // The position went back with no seek: the audio clock started over from earlier media, and the picture waits for it (KR3PR5X5
        // #2: 23:56.5, then 23:50.4, the picture still for 5.5 s; told only by its trail)
        val clockBackMs = health.getClockBackMs()

        if (clockBackMs > 0 && (PlaybackHealth.KIND_START_FROZEN == kind || PlaybackHealth.KIND_VIDEO_FROZEN == kind ||
                PlaybackHealth.KIND_FRAME_DROPS == kind)
        ) {
            failure.detail("clockBackMs", clockBackMs)
        }

        // The position stands still with the picture: the clock's, as a start freeze whose clock stood still (see above)
        val isClockStuck = PlaybackHealth.KIND_VIDEO_FROZEN == kind && health.isClockStuck()

        if (isClockStuck) {
            failure.detail("frozenMs", health.getClockStillMs())
            failure.detail("clockStill", true)
        }

        // Paused on a picture standing still: it didn't end by itself, the pause ended it (see PlaybackHealth#getPauseFrozenMs)
        val pauseFrozenMs = health.getPauseFrozenMs()

        if (pauseFrozenMs >= 0 && (PlaybackHealth.KIND_START_FROZEN == kind || PlaybackHealth.KIND_VIDEO_FROZEN == kind)) {
            failure.detail("frozenMs", pauseFrozenMs)
            failure.detail("endedByPause", true)
        }

        // A frozen picture whose clock moved on has them too: 7 freezes of a tunneled decoder had none, nothing told whether the frames
        // after a seek or a codec change were ever shown (CGHFJ3BZ, 18CK8PQ0, 0YX6EKC1). A crawling clock's tell where it went, and what
        // its audio clock did.
        if (PlaybackHealth.KIND_START_FROZEN == kind || PlaybackHealth.KIND_FRAME_DROPS == kind ||
            PlaybackHealth.KIND_VIDEO_FROZEN == kind || PlaybackHealth.KIND_CLOCK_CRAWL == kind
        ) {
            val trail = toJson(health.getStartTrail())

            if (trail.length() > 0) {
                failure.detail("startTrail", trail)
            }

            // Past the start too: the audio clock starts over after a seek, a pause or buffering
            val resumeTrail = toJson(health.getResumeTrail())

            if (resumeTrail.length() > 0) {
                failure.detail("resumeTrail", resumeTrail)
                failure.detail("resumedBy", health.getResumedBy())
            }
        }

        if (PlaybackHealth.KIND_FRAME_DROPS == kind) {
            // The drops' window, and whether they're one skip to a keyframe rather than ones that go on (PQTQ5DCK: 1.8% of the frames,
            // all of them one skip)
            failure.detail("oneSkip", health.isDropsOneSkip())
            failure.detail("dropsWindow", toJson(health.getDropsWindow(sample.nowMs)))
            // Counted from where a start's or a resume's decoder caught up to its position: drops that went on past it, not of it
            // (MD8RQZM2 #1: a catch-up ended too soon, its drops were counted)
            failure.detail("afterCatchUp", health.isDropsAfterCatchUp())
            // The clock stood still in the drops' window: the device held, and the drops are its catch-up (CQ4YADYT #1)
            failure.detail("afterStillClock", health.isDropsAfterStillClock(sample.nowMs))
            // The device held in the drops' window, its main thread or all of it: the drops are its catch-up, not the codec's (see
            // ErrorFixerController#onHealthFailure, FrameDropCodecs). A82ZMX0Z #9-#12 and #15, MGVXCBXR #2-#3 and the Proeletronic
            // box's starts counted such bursts against their codec.
            val isDropsAtHold = isDropsAtHold(failure, sample.nowMs)
            failure.detail("dropsAtHold", isDropsAtHold)

            // Let go as the hold's: counted again from now, reported again if they go on (see PlaybackHealth#onDropsAtHold)
            if (isDropsAtHold) {
                health.onDropsAtHold(sample.nowMs)
            }

            // Reported once more after a report that got no fix: they went on in the same play (see PlaybackHealth#onDropsUnfixed)
            failure.detail("dropsAgain", if (health.isDropsReportedAgain()) true else null)
        }

        // A tunneled decoder shows the frames itself: where it's at against the position (see TunneledFrames)
        VideoDecoderState.addTunnelingDetails(failure)

        // The stream that didn't work: frame drops and stalls play, worse. A clock that stands still isn't the video stream's.
        if (PlaybackHealth.KIND_NO_VIDEO == kind && hasSurface ||
            PlaybackHealth.KIND_VIDEO_FROZEN == kind && !isClockStuck
        ) {
            FormatAttempts.onStreamFailed(true)
        }

        try {
            // A fix, with its actions recorded (see ErrorFixerController#onHealthFailure)
            eventListener.onHealthFailure(kind, failure)

            // Drops that went on past any hold, and nothing was done about them: counted again, and lowered if they go on. One skip to
            // a keyframe too: a jump in the picture is let go, but drops that go on after it are reported again (0PH4WF62 #1: read as
            // one skip, AV1 1440p60 at 2x went on to drop 28,007 frames in 6 min with nothing more said or done).
            if (PlaybackHealth.KIND_FRAME_DROPS == kind && failure.getActions().isEmpty()) {
                health.onDropsUnfixed()
            }
        } finally {
            // Recorded as before whatever the fix did
            failure.record()
        }
    }

    /**
     * Where the picture was shown, and how late the samples ran: a gap in a failure's rows is a surface gone, or the main thread held up
     * (a late sample), not a player that stopped. MGVXCBXR #1's 16 s, #2's 6.6 s and #3's 4 s without a drops row couldn't be told apart.
     */
    private fun addSamplingDetails(failure: PlayerFailure, sample: PlaybackHealth.Sample) {
        // No surface: since it went (none told when it never had one since the player was set)
        if (!hasSurface) {
            failure.detail("hasSurface", false)

            if (surfaceLostAtMs >= 0) {
                failure.detail("noSurfaceForMs", max(0, sample.nowMs - surfaceLostAtMs))
            }
        }

        // Lost since the source was prepared, whether it's back or not (onSurfaceSizeChanged 0x0)
        if (surfaceLosses > 0) {
            failure.detail("surfaceLosses", surfaceLosses)
            failure.detail("surfaceLostAgoMs", max(0, sample.nowMs - lastSurfaceLossMs))
        }

        failure.detail("sampleLateMs", if (sample.tickLateMs >= 0) sample.tickLateMs else null)
        val longestLateMs = health.getLongestLateMs(sample.nowMs)
        failure.detail("longestSampleLateMs", if (longestLateMs >= 0) longestLateMs else null)
    }

    /**
     * The frame drops reported came with the device held in their window (see PlaybackHealth#getDropsWindow): a main-thread hold of
     * DROPS_HOLD_MS or more (see MainThreadHolds#addDetails, added to the failure before), a sample late by a second or more, or the
     * picture standing still (see PlaybackHealth#isDropsAtStillOrLate).
     */
    private fun isDropsAtHold(failure: PlayerFailure, nowMs: Long): Boolean {
        if (health.isDropsAtStillOrLate(nowMs)) {
            return true
        }

        // The start's drops: a hold just before it began to play counts too, its frames late from the first. 3JX6THBE #1 and 7ZBXTZ05 #1:
        // a 577 ms Choreographer frame ended 0.2 s before playing, and the start's burst of 36 of 106 frames was taken for the codec's.
        // The window's first sample ran late too when the main thread held just before it: the hold ended in that gap. M9VD87Y0 #2: a
        // 527 ms hold (layout 483 ms) ended 18 ms before the window, its first sample 710 ms late, and the 40 frames of its catch-up at
        // 1.5x were taken for AV1's: the codec was switched and counted against for 30 days.
        val lookBackMs = health.getDropsWindowMs(nowMs) +
            (if (health.isDropsOfStart(nowMs)) START_HOLD_LOOKBACK_MS else 0) +
            health.getDropsWindowLateMs()

        // Any hold that ended in the window (or goes on): the longest since the prepare, below, misses a shorter one in the window when
        // a longer one came before it
        if (MainThreadHolds.getLongestHoldSince(nowMs - lookBackMs) >= DROPS_HOLD_MS) {
            return true
        }

        // The longest hold since the source was prepared, and how long ago it ended (0 for one going on)
        val holdMs = failure.getDetail("mainThreadHoldMs")
        val holdAgoMs = failure.getDetail("mainThreadHoldAgoMs")

        if (holdMs !is Number || holdMs.toLong() < DROPS_HOLD_MS || holdAgoMs !is Number ||
            holdAgoMs.toLong() > lookBackMs
        ) {
            return false
        }

        // Not when the window dropped enough before the hold began: drops that went on, not its catch-up (see
        // PlaybackHealth#isDropsBefore)
        val holdStartMs = nowMs - holdAgoMs.toLong() - holdMs.toLong()

        return !health.isDropsBefore(holdStartMs)
    }

    /**
     * The first play since the source was prepared is the start. Past it, a play is after a seek, a pause or buffering: its audio
     * clock started over, the seconds from here are sampled closely as the start's are.
     */
    private fun onHealthPlaying() {
        if (!hasPlayedSource) {
            hasPlayedSource = true

            // Prepared again past the start of the format, its seconds from here are a resume's (see PlaybackHealth#onStarted)
            if (!health.onStarted(SystemClock.elapsedRealtime())) {
                return
            }
        } else {
            health.onResumed(SystemClock.elapsedRealtime())
        }

        if (player != null) {
            // Where it is as it plays again: the trail's first sample
            Utils.removeCallbacks(healthCheck)
            postHealthCheck(0)
        }
    }

    private fun onStartFrames(frames: PlaybackHealth.StartFrames?) {
        if (frames != null) {
            VideoStarts.onFrames(frames)
            maybeAddSpeedDrops(frames)
        }
    }

    /**
     * Faster than 1x, a start's first 10 s dropped START_SPEED_DROPS_RATIO of its frames or more, the device not held: the kind playing
     * drops at that rate (see FrameDropCodecs), though under what a frame_drops report takes. M9VD87Y0 at 1.5x: AV1 1080p50 was
     * reported and swapped for AVC, which dropped 81 of 802 frames in its first 10 s and 858 over 15 min, never reported, so AVC was
     * never counted, and #applySpeedCodec (ErrorFixerController) never went to the next size down. Not a start that held: a hold of the
     * audio clock (ZDE2XT95's SHIELD dropped 9-44 frames after each 496 ms one), of the main thread or a late sample (M9VD87Y0 #2's 40
     * frames after a 527 ms hold), a still picture, or a skip to a keyframe. Not a card's preview, nor tunneled (its frames aren't all
     * counted). Of a whole 10 s only: one ended sooner by a format switch was of the format before.
     */
    private fun maybeAddSpeedDrops(frames: PlaybackHealth.StartFrames) {
        val speed = PlaybackSpeed.get()
        val total = frames.renderedFrames + frames.droppedFrames
        val audioClock = frames.audioClock
        val player = player

        if (isEmbed || player == null || speed <= 1 || frames.videoId == null || !frames.isWhole() ||
            VideoDecoderState.isTunneling() || total <= 0 || frames.droppedFrames < START_SPEED_DROPS_MIN ||
            frames.droppedFrames < START_SPEED_DROPS_RATIO * total || frames.droppedToKeyframes > 0 ||
            frames.longestFrozenMs >= DROPS_HOLD_MS || (audioClock != null && audioClock.holdReleases > 0)
        ) {
            return
        }

        val nowMs = SystemClock.elapsedRealtime()

        // Its 10 s and the lookback before them, as #isDropsAtHold's
        if (MainThreadHolds.getLongestHoldSince(nowMs - frames.playedMs - START_HOLD_LOOKBACK_MS) >= DROPS_HOLD_MS ||
            health.getLongestLateMs(nowMs) >= DROPS_HOLD_MS
        ) {
            return
        }

        val format = player.videoFormat ?: return
        val codec = if (format.codecs != null) TrackSelectorUtil.codecNameShort(format.codecs) else null
        val size = min(format.width, format.height)

        if (codec == null || size <= 0 || format.frameRate <= 0) {
            return
        }

        val kind = FrameDropCodecs.kindOf(codec, size, format.frameRate, speed)
        val videos = FrameDropCodecs.add(context, kind, frames.videoId)
        Log.d(
            TAG,
            String.format(
                "The start dropped %s of %s frames at %sx: %s, on %s videos",
                frames.droppedFrames, total, speed, kind, videos
            )
        )
    }

    private fun toJson(rows: List<LongArray>): JSONArray {
        val result = JSONArray()

        for (row in rows) {
            val item = JSONArray()

            for (value in row) {
                item.put(value)
            }

            result.put(item)
        }

        return result
    }

    private fun applyShield720pFix() {
        val playerData = PlayerData.instance(context)
        // No saved video format: the policy ranking unless the video is off (audio only)
        if (playerData.isVideoOff()) {
            trackSelectorManager.selectTrack(FormatItem.toMediaTrack(FormatItem.NO_VIDEO))
        } else {
            trackSelectorManager.selectVideoByPolicy()
        }
        // No saved audio format either: the policy ranking unless the sound is off
        if (playerData.isSoundOff()) {
            trackSelectorManager.selectTrack(FormatItem.toMediaTrack(FormatItem.NO_AUDIO))
        } else {
            trackSelectorManager.selectAudioByPolicy()
        }
        trackSelectorManager.selectTrack(FormatItem.toMediaTrack(playerData.getFormat(FormatItem.TYPE_SUBTITLE)))
    }

    /**
     * The video's metadata, on the MediaItem of the source opened next (see PlaybackFragment#updateMediaSessionMetadata)
     */
    fun setMediaMetadata(mediaMetadata: MediaMetadata?) {
        mediaSourceFactory.setMediaMetadata(mediaMetadata)
    }

    fun openSabr(formatInfo: MediaItemFormatInfo) {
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
        val mediaSource = buildSource { mediaSourceFactory.fromDashFormatInfo(formatInfo) }
        openMediaSource(mediaSource)
    }

    fun openDash(dashManifest: InputStream) {
        val mediaSource = buildSource { mediaSourceFactory.fromDashManifest(dashManifest) }
        openMediaSource(mediaSource)
    }

    fun openDashUrl(dashManifestUrl: String) {
        val mediaSource = buildSource { mediaSourceFactory.fromDashManifestUrl(dashManifestUrl) }
        openMediaSource(mediaSource)
    }

    fun openHlsUrl(hlsPlaylistUrl: String) {
        val mediaSource = buildSource { mediaSourceFactory.fromHlsPlaylist(hlsPlaylistUrl) }
        openMediaSource(mediaSource)
    }

    fun openUrlList(urlList: List<String>) {
        val mediaSource = buildSource { mediaSourceFactory.fromUrlList(urlList) }
        openMediaSource(mediaSource)
    }

    fun openMerged(formatInfo: MediaItemFormatInfo, hlsPlaylistUrl: String) {
        val dashMediaSource = buildSource { mediaSourceFactory.fromDashFormatInfo(formatInfo) }
        val hlsMediaSource = buildSource { mediaSourceFactory.fromHlsPlaylist(hlsPlaylistUrl) }
        openMediaSource(MergingMediaSource(dashMediaSource, hlsMediaSource))
    }

    fun openMerged(dashManifest: InputStream, hlsPlaylistUrl: String) {
        val dashMediaSource = buildSource { mediaSourceFactory.fromDashManifest(dashManifest) }
        val hlsMediaSource = buildSource { mediaSourceFactory.fromHlsPlaylist(hlsPlaylistUrl) }
        openMediaSource(MergingMediaSource(dashMediaSource, hlsMediaSource))
    }

    /**
     * Its time, a step of the start's open stage (see VideoStarts#timeOpenValue)
     */
    private fun buildSource(build: VideoStarts.Step<MediaSource>): MediaSource =
        VideoStarts.timeOpenValue(VideoStarts.STAGE_MEDIA_SOURCE, null, build)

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
        setQualityInfo("")

        trackSelectorManager.setMergedSource(mediaSource is MergingMediaSource)
        trackSelectorManager.invalidate()
        onSourceChanged = true
        val video = getVideo()
        // Each controller's part, of those that take long (see PlaybackPresenter#onSourceChanged)
        VideoStarts.timeOpenStep(VideoStarts.STAGE_SOURCE_CHANGED, null) { eventListener.onSourceChanged(video) }
        // The engine its factory was built with: the settings may give another by now (see PlayerMediaSourceFactory#getBuiltEngine)
        VideoStarts.onPrepare(mediaSourceFactory.getBuiltEngine())
        FormatAttempts.onPrepare()
        // The same video again (a reload) goes on with the loads that failed before it
        LoadErrors.onPrepare(video?.videoId)
        RendererWaits.onPrepare()
        Connections.onPrepare()
        health.onPrepare()
        // What holds the main thread while it starts (see MainThreadHolds#addDetails)
        MainThreadHolds.onPrepare()
        // Of this source: one gone now is still told (see #addSamplingDetails)
        surfaceLosses = 0
        lastSurfaceLossMs = -1
        hasPlayedSource = false
        sabrManifest = (mediaSource as? SabrMediaSource)?.getManifest()
        player.prepare(mediaSource)
        // Where its seeks are from till one is told (see AnalyticsListener#onSeekStarted): one of the source before may not be done
        seekFromMs = player.currentPosition
        // Its first seconds are looked at closely: the check may be 2 s away, past its first frame
        Utils.removeCallbacks(healthCheck)
        postHealthCheck(PlaybackHealth.START_TICK_MS)
    }

    fun getPositionMs(): Long {
        val player = player ?: return -1

        val framePositionMs = frameStepper.getPositionMs()

        return if (framePositionMs != -1L) framePositionMs else player.currentPosition
    }

    /**
     * NOTE: Pos gathered from content block data may slightly exceed video duration
     * (e.g. 302200 when duration is 302000).
     */
    fun setPositionMs(positionMs: Long) {
        // Not made: the resume going on and its keyframe stay as they are
        if (isRewindRefused(positionMs)) {
            PlayerCommands.onSeekRefused(PlayerCommands.SOURCE_APP, positionMs)
            return
        }

        resumePositionMs = -1 // another seek: the resume's is done with
        pendingKeyframeMs = -1
        cancelKeyframeRecheck()

        // Url list videos at load stage has undefined (-1) length. So, we need to remove length check.
        if (canSeekTo(positionMs)) {
            PlayerCommands.onSeek(PlayerCommands.SOURCE_APP, positionMs)
            // A live one's says where it was and the live end, which a jump to the end went by (2M1DY5CD -BwLZBMKW4g): the end as the
            // player's screen gives it (see PlaybackFragment#getDurationMs), the video's live duration for a SABR window longer than a
            // day, not the window's 48 h
            val video = getVideo()
            val isLive = video != null && video.isLive
            var liveEndMs = -1L

            if (isLive && video != null) {
                val durationMs = getDurationMs()
                val liveDurationMs = video.getLiveDurationMs()
                liveEndMs = if (durationMs > Video.MAX_LIVE_DURATION_MS && liveDurationMs != 0L) liveDurationMs else durationMs
            }

            player?.let {
                VideoStarts.onSeek(
                    positionMs,
                    if (isLive) it.currentPosition else -1,
                    liveEndMs,
                    if (isLive) getLiveWindowEndAgoMs() else C.TIME_UNSET
                )
                it.seekTo(positionMs)
            }
        }
    }

    /**
     * A seek back on a live stream its server plays at one position only (see LiveEdge#isRewindRefused): not made, by this controller
     * or by the player's controls and the media session, which seek without it (see PlaybackFragment). A SABR source's only: the same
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
    private fun getLiveWindowEndAgoMs(): Long {
        val player = player ?: return C.TIME_UNSET

        val timeline = player.currentTimeline
        val windowIndex = player.currentWindowIndex

        if (timeline.isEmpty || windowIndex >= timeline.windowCount) {
            return C.TIME_UNSET
        }

        val window = timeline.getWindow(windowIndex, Timeline.Window())

        if (!window.isDynamic || window.windowStartTimeMs == C.TIME_UNSET || window.durationUs == C.TIME_UNSET) {
            return C.TIME_UNSET
        }

        return System.currentTimeMillis() - (window.windowStartTimeMs + C.usToMs(window.durationUs))
    }

    /**
     * A resume (see VideoStateController): played from the keyframe before the position, once it's known (see #onDecodedFromKeyframe).
     * Before, every frame from that keyframe to the position was decoded unseen first (AWHPECZK zTkEMVxv6F8: 1661 ms for 210 frames
     * of a 4K stream on a Shield). Its keyframes aren't known before the seek (SABR has no segment index, DASH loads it later), so
     * SeekParameters.PREVIOUS_SYNC can't do it, and a global one would make SponsorBlock skip again and again. Only when the decoder
     * would take longer to get to the position than going back costs (see #maybeResumeFromKeyframe).
     */
    fun setResumePositionMs(positionMs: Long) {
        // Not made (see #setPositionMs, which says so): no resume begins
        if (isRewindRefused(positionMs)) {
            setPositionMs(positionMs)
            return
        }

        isAudioLoadedSinceResume = false
        setPositionMs(positionMs)
        resumePositionMs = if (canSeekTo(positionMs)) positionMs else -1
        keyframeRechecks = 0
        keyframeDecision = null
    }

    private fun canSeekTo(positionMs: Long): Boolean =
        player != null && positionMs >= 0 && positionMs <= getDurationMs()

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
            VideoStarts.onKeyframeResume(VideoStarts.KEYFRAME_OTHER_POSITION)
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
            tellKeyframeDecision(VideoStarts.KEYFRAME_AUDIO_LOADING, false)
            pendingKeyframeMs = keyframeMs
            pendingKeyframeResumeMs = resumeMs
            return
        }

        Log.d(TAG, String.format("Resume from the keyframe at %s ms, not %s ms", keyframeMs, resumeMs))
        PlayerCommands.onSeek(PlayerCommands.SOURCE_APP, keyframeMs)
        VideoStarts.onSeek(keyframeMs)
        player.seekTo(keyframeMs)
        // After its seek, which ends the decision before
        tellKeyframeDecision(VideoStarts.KEYFRAME_GONE_BACK, false)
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
            tellKeyframeDecision(VideoStarts.KEYFRAME_AUDIO_LOADING, true)
            pendingKeyframeMs = keyframeMs
            pendingKeyframeResumeMs = resumeMs
            return
        }

        Log.d(TAG, String.format("Resume from the keyframe at %s ms, not %s ms, on its re-check", keyframeMs, resumeMs))
        val before = keyframeDecision
        PlayerCommands.onSeek(PlayerCommands.SOURCE_APP, keyframeMs)
        VideoStarts.onSeek(keyframeMs)
        player.seekTo(keyframeMs)
        keyframeDecision = before
        tellKeyframeDecision(VideoStarts.KEYFRAME_GONE_BACK, true)
    }

    /**
     * To the start (see VideoStarts#onKeyframeResume): a re-check's after the decision before it
     *
     * @param isRecheck made again once the time told left was up (see #recheckKeyframe)
     */
    private fun tellKeyframeDecision(decision: String, isRecheck: Boolean) {
        val told = if (isRecheck) VideoStarts.describeKeyframeRecheck(keyframeDecision, decision) else decision
        keyframeDecision = told
        VideoStarts.onKeyframeResume(told)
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
        val before = keyframeDecision
        PlayerCommands.onSeek(PlayerCommands.SOURCE_APP, keyframeMs)
        VideoStarts.onSeek(keyframeMs)
        player.seekTo(keyframeMs)
        keyframeDecision = before
        tellKeyframeDecision(VideoStarts.describeKeyframeDecision(VideoStarts.KEYFRAME_GONE_BACK, true), isRecheck)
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
            tellKeyframeDecision(VideoStarts.describeKeyframeDecision(VideoStarts.KEYFRAME_DECODER_THERE, isAfterAudio), isRecheck)
            return false
        }

        val player = player ?: return false
        val format = player.videoFormat
        val skipStartMs = renderer?.getSkipStartMs() ?: -1
        val gapMs = resumeMs - keyframeMs
        val frameRate = format?.frameRate ?: Format.NO_VALUE.toFloat()
        val height = format?.height ?: Format.NO_VALUE
        val decodedFrames = renderer?.getSkippedToPosition() ?: 0
        val decodingMs = if (skipStartMs >= 0) SystemClock.elapsedRealtime() - skipStartMs else 0

        // A keyframe the decoder gets to the position from sooner than going back costs isn't gone back to (see KeyframeResume). Asked
        // again once that time is up.
        if (!KeyframeResume.isWorthIt(gapMs, frameRate, height, decodedFrames, decodingMs)) {
            val remainingMs = KeyframeResume.getRemainingMs(gapMs, frameRate, height, decodedFrames, decodingMs)
            Log.d(TAG, String.format("Resume at %s ms, not from the keyframe at %s ms: the decoder gets there sooner", resumeMs, keyframeMs))
            tellKeyframeDecision(VideoStarts.describeKeyframeNotWorthIt(remainingMs, isAfterAudio), isRecheck)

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

    fun getBufferedPositionMs(): Long = player?.bufferedPosition ?: -1

    fun getDurationMs(): Long {
        val player = player ?: return -1

        val duration = player.duration
        return if (duration != C.TIME_UNSET) duration else -1
    }

    fun setPlayWhenReady(play: Boolean) {
        val player = player ?: return

        if (player.playWhenReady != play) {
            PlayerCommands.onPlayWhenReady(play, PlayerCommands.SOURCE_APP, player.currentPosition)
        }

        player.playWhenReady = play
    }

    fun getPlayWhenReady(): Boolean = player?.playWhenReady ?: false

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
        //eventListener = null;
    }

    fun setPlayer(player: ExoPlayer) {
        this.player = player
        // A new player starts at its default speed
        requestedSpeed = -1f
        player.addListener(this)
        // Set by the view after this (see onSurfaceSizeChanged)
        hasSurface = false
        surfaceLostAtMs = -1
        // Told by this player's decoder (see AnalyticsListener#onDecoderEnabled)
        dropCounters = null
        toldDrops = 0
        player.addAnalyticsListener(diagnosticsListener)
        postHealthCheck(health.getTickMs())
        rangeMuter.setPlayer(player)
        // Its playback thread's holds, for frame drops (see PlaybackThreadHolds). Not a card's preview's: the player screen's is watched.
        if (!isEmbed) {
            PlaybackThreadHolds.start(player.playbackLooper)
        }
    }

    /**
     * Enables [nextFrame]. Pass the video renderer of the player set with [setPlayer].
     */
    fun setVideoRenderer(renderer: DebugInfoMediaCodecVideoRenderer?) {
        frameStepper.setPlayer(player, renderer)
        videoRenderer = renderer

        if (renderer != null) {
            renderer.setKeyframeListener { keyframeUs: Long, positionUs: Long -> onDecodedFromKeyframe(keyframeUs, positionUs) }
        }

        sendFrameRateHint()
    }

    /**
     * Of the player set (see setVideoRenderer), null when none
     */
    fun getVideoRenderer(): DebugInfoMediaCodecVideoRenderer? = videoRenderer

    /**
     * The frame rate the video surface tells the display it plays at (see VideoFrameRateHint), null for none: given to the video renderer
     * of the player set, and of one set after, till the player is released
     */
    fun setVideoFrameRateHint(hint: VideoFrameRateHint?) {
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
        val surfaceView = playerView?.getVideoSurfaceView()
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
     * Where the video starts (e.g. a resume's position) and what with, and the frames decoded first to get there
     */
    private fun getFirstFrame(): VideoStarts.FirstFrame {
        val renderer = videoRenderer
        val player = player

        return VideoStarts.FirstFrame.of(
            player?.currentPosition ?: -1,
            player?.videoFormat,
            renderer?.getSkippedToPosition() ?: 0,
            renderer?.getSkipStartMs() ?: -1
        )
    }

    /**
     * The decoders of the text renderer of the player set with [setPlayer] (see TvRenderersFactory#getSentenceSubtitles): they show
     * the second subtitles (see #setSecondSubtitles)
     */
    fun setSentenceSubtitles(sentenceSubtitles: SentenceSubtitles?) {
        this.sentenceSubtitles = sentenceSubtitles

        if (sentenceSubtitles != null && secondSubtitles != null) {
            sentenceSubtitles.setSecond(secondSubtitles)
        }
    }

    /**
     * A second subtitle file shown under the first subtitles, at once (see SecondSubtitles), null for none. Kept for the players
     * created after.
     */
    fun setSecondSubtitles(subtitle: Subtitle?) {
        secondSubtitles = subtitle

        sentenceSubtitles?.setSecond(subtitle)
    }

    /**
     * Pauses (if playing) and shows the next frame. Live streams aren't stepped.
     */
    fun nextFrame() {
        val video = getVideo()
        if (video != null && video.isLive) {
            return
        }

        frameStepper.stepForward()
    }

    fun setPlayerView(playerView: PlayerView?) {
        this.playerView = playerView
    }

    fun setTrackSelector(trackSelector: DefaultTrackSelector) {
        trackSelectorManager.setTrackSelector(trackSelector)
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
    private fun isTunnelingAllowed(): Boolean =
        trackSelector != null && PlayerTweaksData.instance(context).isTunneledPlaybackEnabled() &&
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

    fun setVideo(video: Video?) {
        videoRef = WeakReference(video)
        // A dialog pick of another video is gone (nothing persists across videos)
        trackSelectorManager.setCurrentVideoId(video?.videoId)
    }

    fun getVideo(): Video? = videoRef.get()

    fun getVideoFormats(): List<FormatItem> = ExoFormatItem.from(trackSelectorManager.getVideoTracks()) ?: emptyList()

    fun hasHiddenHdrFormats(): Boolean = trackSelectorManager.hasHiddenHdrFormats()

    fun getAudioFormats(): List<FormatItem> = ExoFormatItem.from(trackSelectorManager.getAudioTracks()) ?: emptyList()

    fun getSubtitleFormats(): List<FormatItem> = ExoFormatItem.from(trackSelectorManager.getSubtitleTracks()) ?: emptyList()

    fun selectVideoByPolicy() {
        trackSelectorManager.selectVideoByPolicy()
        health.onFormatSwitched(true)
    }

    fun selectAudioByPolicy() {
        trackSelectorManager.selectAudioByPolicy()
        health.onFormatSwitched(false)
    }

    fun selectFormat(formatItem: FormatItem?) {
        if (formatItem != null) {
            val track = formatItem.track ?: return
            val selectedFormatItem = getSelectedFormat(track.rendererIndex)
            if (formatItem != selectedFormatItem) {
                trackSelectorManager.selectTrack(track)
                eventListener.onTrackSelected(formatItem)

                // Its new decoder catches up to the position: not frame drops; its audio clock starts over (see
                // PlaybackHealth#onFormatSwitched)
                val rendererIndex = track.rendererIndex

                if (rendererIndex == TrackSelectorManager.RENDERER_INDEX_VIDEO || rendererIndex == TrackSelectorManager.RENDERER_INDEX_AUDIO) {
                    health.onFormatSwitched(rendererIndex == TrackSelectorManager.RENDERER_INDEX_VIDEO)
                }
            }
        }
    }

    fun getVideoFormat(): FormatItem? {
        val format = getSelectedFormat(TrackSelectorManager.RENDERER_INDEX_VIDEO)
        val meter = FrameRateMeter.of(videoRenderer)

        if (meter != null && format is ExoFormatItem) {
            format.setMeasuredFrameRate(meter.getFrameRate(format.formatId, getFormatFrameRate(format)))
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

    fun getAudioFormat(): FormatItem? = getSelectedFormat(TrackSelectorManager.RENDERER_INDEX_AUDIO)

    fun getSubtitleFormat(): FormatItem? = getSelectedFormat(TrackSelectorManager.RENDERER_INDEX_SUBTITLE)

    private fun getSelectedFormat(rendererIndex: Int): FormatItem? =
        ExoFormatItem.from(trackSelectorManager.getSelectedTrack(rendererIndex))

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

                    trackFormatter.setFormat(format)

                    if (group.type == C.TRACK_TYPE_VIDEO) {
                        videoFormat = format
                    }
                }
            }
        }

        playerView?.onVideoFormatChanged(videoFormat?.let { ExoFormatItem.from(it) })

        setQualityInfo(trackFormatter.getQualityLabel())

        // Manage audio focus. E.g. use Spotify when audio is disabled. (NOT NEEDED!!!)
        //MediaTrack audioTrack = mTrackSelectorManager.getAudioTrack();
        //PlayerFactory.enableAudioFocus(mPlayer, audioTrack != null && !audioTrack.isEmpty());
    }

    private fun notifyOnVideoLoad() {
        if (onSourceChanged) {
            onSourceChanged = false

            eventListener.onVideoLoaded(getVideo())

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

    override fun onPlayerStateChanged(playWhenReady: Boolean, playbackState: Int) {
        if (BuildConfig.DEBUG) {
            Log.d(TAG, "onPlayerStateChanged: " + TrackSelectorUtil.stateToString(playbackState))
        }

        PlayerCommands.onState(playbackState, getPositionMs())
        // Before the start may finish below (see VideoStarts#onPlaying)
        VideoStarts.onPlayerState(Player.STATE_READY == playbackState, playWhenReady)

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
            val isAudioOnly = !isEmbed && PlayerData.instance(context).isVideoOff()
            VideoStarts.onPlaying(hasSurface && !isAudioOnly, getPositionMs())
            onHealthPlaying()
            eventListener.onPlay()
        } else if (isPausePressed) {
            health.onInterrupted(PlaybackHealth.RESUMED_BY_PAUSE)
            eventListener.onPause()
        } else if (isPlaybackEnded) {
            eventListener.onPlayEnd()
            isEnded = true
        } else if (isBuffering) {
            health.onInterrupted(PlaybackHealth.RESUMED_BY_BUFFERING)
            eventListener.onBuffering()
        } else if (Player.STATE_BUFFERING == playbackState) {
            // Paused while it buffers: no pause is told the controllers (see ErrorFixerController#onLongBuffering), the stall going on
            // ends for the formats tried (RFH1606Q #100: its third stall counted on through a pause, 3 stalls of 209 s against 10.5 s)
            FormatAttempts.onPausedInBuffering()
            // Its resume is a catch-up, as a seek's
            health.onBufferingInPause()
        } else if (Player.STATE_IDLE == playbackState && playWhenReady) {
            // Played with no media (e.g. a live stream that ended, stopped at its end, see VideoLoaderController#stopEndedLive): the
            // UI's play, the media keys', a remote's and a media session's all come here, none of them through the UI's listener
            eventListener.onPlayClicked()
        }

        if (getPositionMs() < getDurationMs()) {
            isEnded = false
        }
    }

    override fun onPositionDiscontinuity(reason: Int) {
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
            FormatAttempts.onSeek()
            // Where it's sent, as the player tells it till the seek is done
            if (player != null) {
                health.onSeek(SystemClock.elapsedRealtime(), seekFromMs, player.currentPosition)
            }
        }

        rangeMuter.onSeek()

        // Fix video loop on 480p with legacy codes enabled
        if (reason == Player.DISCONTINUITY_REASON_AUTO_TRANSITION && player != null) {
            player.stop()
            eventListener.onPlayEnd()
        }
    }

    // Media3 has no seek-processed callback: a seek's end is told when the player is ready again after it (see #onPlayerStateChanged)
    private fun onSeekProcessed() {
        isSeekPending = false
        eventListener.onSeekEnd()
    }

    /**
     * Its speed changed (see #setSpeed): the diagnostics' time played goes on at it, and its frame drops are reported again
     */
    override fun onPlaybackParametersChanged(playbackParameters: PlaybackParameters) {
        PlaybackSpeed.onChanged(playbackParameters.speed)
        if (health.onSpeedChanged(playbackParameters.speed)) {
            MainThreadHolds.onSpeedChanged()
        }
    }

    fun getSpeed(): Float = player?.playbackParameters?.speed ?: -1f

    /**
     * Keeps the user's pitch effect (see PlayerData#getPitch): the speed is set again after every seek (see
     * VideoStateController#onBuffering), and without time stretching that put the pitch back to the speed's.
     */
    fun setSpeed(speed: Float) {
        val player = player
        if (player != null && speed > 0) {
            requestedSpeed = speed
            applyTunnelingForSpeed(speed)
            player.playbackParameters =
                PlaybackParameters(speed, toPlayerPitch(speed, getPitchEffect(), isTimeStretching()))

            trackFormatter.setSpeed(speed)
            setQualityInfo(trackFormatter.getQualityLabel())
            eventListener.onSpeedChanged(speed)
        }
    }

    /**
     * The pitch effect, without the speed's part when the pitch follows the speed (see #toPlayerPitch)
     */
    fun getPitch(): Float {
        val player = player ?: return -1f
        val parameters = player.playbackParameters
        return toPitchEffect(parameters.speed, parameters.pitch, isTimeStretching())
    }

    fun setPitch(pitch: Float) {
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
    private fun getPitchEffect(): Float {
        val pitch = PlayerData.instance(context).getPitch()
        return if (pitch > 0) pitch else 1.0f
    }

    private fun isTimeStretching(): Boolean = PlayerTweaksData.instance(context).isAudioTimeStretchingEnabled()

    fun setVolume(volume: Float) {
        val player = player
        if (player != null && volume >= 0) {
            this.volume = min(volume, 1f)
            player.volume = if (isMuted) 0f else this.volume
        }
    }

    fun getVolume(): Float = player?.let { if (isMuted) volume else it.volume } ?: 1f

    /**
     * Mutes the sound during the ranges of the video that's open (see CensoredWords). Opening another video drops them.
     */
    fun setMuteRanges(ranges: List<Range>?) {
        rangeMuter.setRanges(ranges)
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
                // Its decoders go with the stop: the next attempt's are made anew, and told (see FormatAttempts#onDecoder)
                FormatAttempts.onDecodersReleased()
            } else {
                // Before the stop, which the playback thread takes after it
                player.setForegroundMode(true)
            }

            player.stop()
        }
    }

    fun setOnVideoLoaded(onVideoLoaded: Runnable?) {
        this.onVideoLoaded = onVideoLoaded
    }

    private fun onFramePositionChanged(positionMs: Long) {
        playerView?.setFramePositionMs(positionMs)
    }

    private fun setQualityInfo(qualityInfoStr: String?) {
        if (qualityInfoStr != null) {
            playerView?.setQualityInfo(qualityInfoStr)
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
        if (volume > 1f && !contains51Audio() && Build.VERSION.SDK_INT >= 19) {
            val newBooster = VolumeBooster(true, volume, null)
            volumeBooster = newBooster
            player.addListener(newBooster)
        }
    }

    private fun contains51Audio(): Boolean {
        val audioTracks = trackSelectorManager.getAudioTracks() ?: return false

        for (track in audioTracks) {
            if (TrackSelectorUtil.is51Audio(track.format)) {
                return true
            }
        }

        return false
    }

    private fun releasePlayer() {
        Utils.removeCallbacks(healthCheck)
        cancelKeyframeRecheck()
        sabrManifest = null
        // Left before its start played: what it played of it
        onStartFrames(health.endStart())
        LastState.onPlayer(context, false, false)
        frameStepper.setPlayer(null, null)
        videoRenderer = null
        sentenceSubtitles = null
        // The next video's is given once it's known: till then the surface keeps the one it has, not switched back and forth
        hasFrameRateHint = false
        frameRateHint = null
        VideoDecoderState.reset()
        rangeMuter.setPlayer(null)
        // The release resets the renderers, whatever the foreground mode (see #resetPlayerState)
        FormatAttempts.onDecodersReleased()

        val player = player ?: return

        // Before its listener goes: the stop tells the rest after it's gone
        flushDroppedFrames()

        try {
            if (!isEmbed) {
                PlaybackThreadHolds.stop()
            }

            player.removeListener(this)
            player.removeAnalyticsListener(diagnosticsListener)
            player.stop() // Cause input lags due to high cpu load?
            player.clearVideoSurface()
            player.release()
            HeapContents.onPlayerReleased(player)
        } catch (e: ArrayIndexOutOfBoundsException) { // thrown on stop()
            e.printStackTrace()
        } finally {
            this.player = null
        }
    }

    /**
     * The frames the video decoder dropped and hasn't told yet, to the format tried: it tells them every 50 (see
     * #onDroppedVideoFrames) or as it stops, and the stop of a release (an engine restart's too) comes after the listener is gone.
     * A82ZMX0Z #9 and #10 had 40 and 36 frames dropped in their failures, 0 in their attempts.
     */
    private fun flushDroppedFrames() {
        val counters = dropCounters ?: return

        counters.ensureUpdated()
        val untoldDrops = counters.droppedBufferCount - toldDrops

        if (untoldDrops > 0) {
            toldDrops += untoldDrops
            FormatAttempts.onDroppedFrames(untoldDrops.toInt())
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
        @JvmStatic
        fun toPlayerPitch(speed: Float, pitchEffect: Float, isTimeStretching: Boolean): Float =
            if (isTimeStretching) pitchEffect else speed * pitchEffect

        /**
         * The pitch effect of the player's pitch (see #toPlayerPitch)
         */
        @JvmStatic
        fun toPitchEffect(speed: Float, playerPitch: Float, isTimeStretching: Boolean): Float =
            if (isTimeStretching || speed <= 0) playerPitch else playerPitch / speed

        /**
         * Too many requests, or the server's error: it answers the same when asked again soon (see #onHttpError)
         */
        private fun isServerRefusal(responseCode: Int): Boolean =
            responseCode == 429 || responseCode == 500 || responseCode == 502 || responseCode == 503 || responseCode == 504
    }
}

