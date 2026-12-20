package com.campsite1191.cove.smartyoutubetv2.common.app.models.playback.controllers

import android.annotation.SuppressLint
import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.os.SystemClock
import android.text.TextUtils
import android.util.Log
import androidx.annotation.Nullable
import androidx.annotation.VisibleForTesting
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import androidx.media3.common.ParserException
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.HttpDataSource
import androidx.media3.datasource.HttpDataSource.HttpDataSourceException
import androidx.media3.datasource.HttpDataSource.InvalidResponseCodeException
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.mediacodec.MediaCodecDecoderException
import androidx.media3.exoplayer.mediacodec.MediaCodecRenderer.DecoderInitializationException
import com.campsite1191.cove.googlecommon.common.helpers.ConnectionErrors
import com.campsite1191.cove.mediaserviceinterfaces.MediaItemService
import com.campsite1191.cove.mediaserviceinterfaces.data.MediaItemMetadata
import com.campsite1191.cove.sharedutils.helpers.Helpers
import com.campsite1191.cove.sharedutils.helpers.MessageHelpers
import com.campsite1191.cove.sharedutils.rx.RxHelper
import com.campsite1191.cove.smartyoutubetv2.common.R
import com.campsite1191.cove.smartyoutubetv2.common.app.models.data.Video
import com.campsite1191.cove.smartyoutubetv2.common.app.models.playback.BasePlayerController
import com.campsite1191.cove.smartyoutubetv2.common.app.models.playback.listener.PlayerEngineEventListener
import com.campsite1191.cove.smartyoutubetv2.common.app.models.playback.manager.PlayerConstants
import com.campsite1191.cove.smartyoutubetv2.common.app.models.playback.listener.PlayerEventListener
import com.campsite1191.cove.smartyoutubetv2.common.app.views.PlaybackView
import com.campsite1191.cove.smartyoutubetv2.common.app.views.ViewManager
import com.campsite1191.cove.smartyoutubetv2.common.diagnostics.AudioOutputProbe
import com.campsite1191.cove.smartyoutubetv2.common.diagnostics.AudioTrackCounts
import com.campsite1191.cove.smartyoutubetv2.common.diagnostics.AudioTracksSinceBoot
import com.campsite1191.cove.smartyoutubetv2.common.diagnostics.Connections
import com.campsite1191.cove.smartyoutubetv2.common.diagnostics.DeviceCapabilities
import com.campsite1191.cove.smartyoutubetv2.common.diagnostics.FormatAttempts
import com.campsite1191.cove.smartyoutubetv2.common.diagnostics.LiveHeadWaits
import com.campsite1191.cove.smartyoutubetv2.common.diagnostics.LoadErrors
import com.campsite1191.cove.smartyoutubetv2.common.diagnostics.LoadHolds
import com.campsite1191.cove.smartyoutubetv2.common.diagnostics.LoadsInFlight
import com.campsite1191.cove.smartyoutubetv2.common.diagnostics.MainThreadHolds
import com.campsite1191.cove.smartyoutubetv2.common.diagnostics.PlayerCommands
import com.campsite1191.cove.smartyoutubetv2.common.diagnostics.PlayerFailure
import com.campsite1191.cove.smartyoutubetv2.common.diagnostics.PlayerFailureLog
import com.campsite1191.cove.smartyoutubetv2.common.diagnostics.Plays
import com.campsite1191.cove.smartyoutubetv2.common.diagnostics.PlaybackHealth
import com.campsite1191.cove.smartyoutubetv2.common.diagnostics.PlaybackSpeed
import com.campsite1191.cove.smartyoutubetv2.common.diagnostics.ProtectionStatuses
import com.campsite1191.cove.smartyoutubetv2.common.diagnostics.RendererWaits
import com.campsite1191.cove.smartyoutubetv2.common.diagnostics.SilenceDetector
import com.campsite1191.cove.smartyoutubetv2.common.diagnostics.VideoDecoderState
import com.campsite1191.cove.smartyoutubetv2.common.diagnostics.VideoStarts
import com.campsite1191.cove.smartyoutubetv2.common.exoplayer.errors.DecoderErrorFallback
import com.campsite1191.cove.smartyoutubetv2.common.exoplayer.errors.SabrDefaultLoadErrorHandlingPolicy
import com.campsite1191.cove.smartyoutubetv2.common.exoplayer.other.DisplaySizeDrops
import com.campsite1191.cove.smartyoutubetv2.common.exoplayer.renderer.DebugInfoMediaCodecVideoRenderer
import com.campsite1191.cove.smartyoutubetv2.common.exoplayer.other.FrameDropCodecs
import com.campsite1191.cove.smartyoutubetv2.common.exoplayer.other.LineCaps
import com.campsite1191.cove.smartyoutubetv2.common.exoplayer.other.SoundCodecs
import com.campsite1191.cove.smartyoutubetv2.common.exoplayer.other.TunnelingFallback
import com.campsite1191.cove.smartyoutubetv2.common.exoplayer.selector.ExoFormatItem
import com.campsite1191.cove.smartyoutubetv2.common.exoplayer.selector.FormatItem
import com.campsite1191.cove.smartyoutubetv2.common.exoplayer.selector.TrackSelectorUtil
import com.campsite1191.cove.smartyoutubetv2.common.exoplayer.selector.track.SubtitleTrack
import com.campsite1191.cove.smartyoutubetv2.common.misc.BufferingDetector
import com.campsite1191.cove.smartyoutubetv2.common.misc.BufferingDetector.OnLongBuffering
import com.campsite1191.cove.smartyoutubetv2.common.misc.MediaServiceManager
import com.campsite1191.cove.smartyoutubetv2.common.misc.MembersVideos
import com.campsite1191.cove.smartyoutubetv2.common.prefs.PlayerData
import com.campsite1191.cove.smartyoutubetv2.common.prefs.PlayerTweaksData
import com.campsite1191.cove.smartyoutubetv2.common.utils.ErrorMessages
import com.campsite1191.cove.smartyoutubetv2.common.utils.NetworkEngineFallback
import com.campsite1191.cove.smartyoutubetv2.common.utils.NetworkReturn
import com.campsite1191.cove.smartyoutubetv2.common.utils.Utils
import com.campsite1191.cove.smartyoutubetv2.sabr.SabrRefusedRequest
import com.campsite1191.cove.smartyoutubetv2.sabr.parser.exceptions.BrokenResponseError
import com.campsite1191.cove.smartyoutubetv2.sabr.parser.exceptions.PoTokenError
import com.campsite1191.cove.smartyoutubetv2.sabr.parser.exceptions.SabrBackoffError
import com.campsite1191.cove.smartyoutubetv2.sabr.parser.exceptions.SabrProtocolError
import com.campsite1191.cove.smartyoutubetv2.sabr.parser.exceptions.SabrReloadPlayerError
import com.campsite1191.cove.smartyoutubetv2.sabr.parser.parts.PoTokenStatusSabrPart.PoTokenStatus
import com.campsite1191.cove.youtubeapi.service.YouTubeServiceManager
import com.campsite1191.cove.youtubeapi.service.YouTubeSignInService
import com.campsite1191.cove.youtubeapi.service.internal.MediaServiceData
import com.campsite1191.cove.youtubeapi.videoinfo.V2.ClientAttempts
import io.reactivex.Observable
import io.reactivex.disposables.Disposable
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.io.EOFException
import java.io.IOException
import java.util.Iterator
import java.util.Locale
import java.util.regex.Matcher
import java.util.regex.Pattern

open class ErrorFixerController : BasePlayerController(), OnLongBuffering {
    private val mBufferingDetector = BufferingDetector(this)
    private var mVideoLoaderController: VideoLoaderController? = null

    /**
     * The video whose live stream's metadata was read again last, and when (elapsed realtime): see checkLiveEnd
     */
    private var mLiveEndCheckVideoId: String? = null
    private var mLiveEndCheckTimeMs = 0L

    /**
     * The last check of the live end was made as it buffered (see checkLiveHeadEnd), not for a stall
     */
    private var mIsLiveEndCheckEarly = false

    /**
     * The metadata load of the live end's check (see loadMetadata)
     */
    @Nullable
    private var mLiveEndMetadataAction: Disposable? = null
    private var mDecoderErrorCount = 0

    /**
     * The video the decoder error count and fallbacks are for (see applyDecoderErrorFallback)
     */
    private var mDecoderErrorVideoId: String? = null
    private var mVideoFallback: FormatItem? = null

    /**
     * The video whose codec was picked for the playback speed (see applySpeedCodec): once a video, the user's pick after it stays
     */
    @Nullable
    private var mSpeedCodecVideoId: String? = null

    /**
     * The video format the tracks last told (see onTrackChanged): the one left when they change
     */
    @Nullable
    private var mTrackedVideoFormat: FormatItem? = null
    private var mAudioFallback: FormatItem? = null

    /**
     * Refused AudioTracks on the video in mDecoderErrorVideoId, since its sound last played
     */
    private var mAudioInitErrorCount = 0

    /**
     * Of the video, the engine restarts for refused AudioTracks past MAX_AUDIO_INIT_RESTARTS: the device refused each track for 20
     * minutes (FARAJV5R #16–#41), restarted 40 times a minute
     */
    private val mAudioInitRetries = RetryBackoff(2 * RETRY_MS, MAX_RETRY_MS)

    /**
     * The device refuses every AudioTrack, not the app's (see applyDeviceAudioRefusal), till a video's sound plays: whatever video
     */
    private var mIsAudioRefusedByDevice = false

    /**
     * The engine restarts while the device refuses every AudioTrack: one wait growing across the videos, not each video's own
     */
    private val mDeviceAudioRetries = RetryBackoff(2 * RETRY_MS, MAX_RETRY_MS)

    /**
     * Of the video, the fetches of its formats that failed, till its formats come (see onSourceChanged): 55 fetches a minute for 15
     * minutes while the network was down (FARAJV5R #47–#99)
     */
    private val mFetchRetries = RetryBackoff(RETRY_MS, MAX_RETRY_MS)

    /**
     * Of the video, the reloads of a start that hangs on a connection that fails (see runLongBufferingAction), or of a request that
     * failed on a network that's down (see applyNetworkDownWait), till it plays
     */
    private val mStallRetries = RetryBackoff(RETRY_MS, MAX_RETRY_MS)
    private var mSabrErrorFixVideoId: String? = null
    private var mSabrErrorFixAttempts = 0

    /**
     * The live stream the user was told its head stands still (see runLongBufferingAction): once a video
     */
    private var mLiveHeadWaitVideoId: String? = null

    /**
     * The first stall of a live head stand (see holdLiveHeadStand), recorded once the stand ends with how many checks found it standing
     * after it, its video and when it was told (elapsed realtime): null for none
     */
    @Nullable
    private var mLiveHeadStand: PlayerFailure? = null

    @Nullable
    private var mLiveHeadStandVideoId: String? = null
    private var mLiveHeadStandMs = 0L
    private var mLiveHeadStandRepeats = 0

    /**
     * When the player last began to buffer (elapsed realtime), -1 when it isn't: its position has stood since (see getLiveStandGapMs)
     */
    private var mBufferingSinceMs = -1L

    /**
     * The live stream sent to the end of its window for a head far behind it (see applyLiveEndSeek), and when
     */
    @Nullable
    private var mLiveEndSeekVideoId: String? = null
    private var mLiveEndSeekMs = 0L

    /**
     * The live stream sent to the end of its window, then fetched again and reloaded, that stood far behind all the same (see
     * applyLiveEndSeek): it waits in place from then on (see isLiveHeadStill)
     */
    @Nullable
    private var mLiveEndSeekSpentVideoId: String? = null

    /**
     * A live stream buffering near its end with its server telling of waits for the head: its end is checked at once (see
     * checkLiveHeadEnd)
     */
    private val mCheckLiveHeadEnd = Runnable { checkLiveHeadEnd() }
    private val mCheckEndStall = Runnable { checkEndStall() }

    /**
     * The video reloaded for a video decoder that took input and showed nothing while the player held its loading (see
     * runLongBufferingAction): stuck again, its other codec plays (see applyStuckDecoderCodec)
     */
    @Nullable
    private var mStuckDecoderVideoId: String? = null

    /**
     * The video whose subtitles the user was told were turned off (see tellSubtitlesOff): once a video
     */
    @Nullable
    private var mSubtitlesOffToldVideoId: String? = null

    /**
     * The video the reloads on a broken connection are counted for (see applyNetworkErrorReload)
     */
    private var mNetworkErrorVideoId: String? = null
    private var mNetworkErrorReloads = 0
    private var mNetworkErrorReloadMs = 0L

    /**
     * The video whose loads last failed on their connection or broke (see #applyNetworkErrorReload), and when (elapsed realtime, 0 for
     * never): whether or not a reload was made for it
     */
    private var mConnectionErrorVideoId: String? = null
    private var mConnectionErrorMs = 0L

    /**
     * The video moved from client to client for its connection failing on each before it played, and how many times (see
     * applyConnectionLapEnd); the video the user was told its servers can't be reached
     */
    @Nullable
    private var mConnectionPickVideoId: String? = null
    private var mConnectionPicks = 0

    @Nullable
    private var mUnreachableToldVideoId: String? = null

    /**
     * The last SabrError fixed, and when (see applySabrProtocolErrorAction)
     */
    private var mSabrProtocolErrorVideoId: String? = null
    private var mSabrProtocolErrorTimeMs = 0L

    /**
     * The video and the client it played on since the last SabrError fixed, and when it began to (see applySabrProtocolErrorAction),
     * null for none
     */
    private var mSabrPlayedVideoId: String? = null
    private var mSabrPlayedClient: String? = null

    /**
     * The video whose player response a SABR refusal fetched again (refetch_player), and how many segments had brought media then (see
     * FormatAttempts#getMediaLoads): played since without one more, the fresh session loaded nothing
     */
    @Nullable
    private var mProtocolRefetchVideoId: String? = null
    private var mProtocolRefetchLoads = 0L
    private var mSabrPlayedMs = 0L

    /**
     * The video that played last, its client, and when it began to (see getPlayedClient)
     */
    @Nullable
    private var mPlayedVideoId: String? = null

    @Nullable
    private var mPlayedClient: String? = null
    private var mPlayedMs = 0L

    /**
     * The video reloaded once for a first segment that never came (see runLongBufferingAction)
     */
    private var mStuckLoadVideoId: String? = null

    /**
     * The video last reloaded for its loads crawling (see #isCrawlAfterFastPlay), and when (elapsed realtime): lowered when it crawls
     * again within CRAWL_RELOAD_AGAIN_MS
     */
    private var mCrawlReloadVideoId: String? = null
    private var mCrawlReloadMs = 0L

    /**
     * A network wait's reload is to come: it runs as soon as a network comes back (see #waitForNetwork)
     */
    private var mIsNetworkWaiting = false
    private val mNetworkReturnListener = NetworkReturn.Listener { onNetworkReturned() }

    /**
     * Held here: MainThreadHolds keeps it weakly
     */
    private val mUiDescriber = MainThreadHolds.UiDescriber { describeUi() }

    /**
     * The client whose stream last refused a video that never played (403), the video, when, and how many clients that video was moved
     * to (see applyForbiddenClientPick)
     */
    @Nullable
    private var mForbiddenClient: String? = null

    @Nullable
    private var mForbiddenVideoId: String? = null
    private var mForbiddenMs = 0L
    private var mForbiddenPicks = 0

    /**
     * The video a stall switched the client for, as a client that hangs at start (see runLongBufferingAction): undone if its next
     * failure is the network's (see undoStallClientSwitch)
     */
    private var mStallSwitchVideoId: String? = null

    /**
     * The video whose video format the user picked in the player (see onVideoFormatPicked): a stall it's too slow for isn't lowered
     */
    @Nullable
    private var mFormatPickedVideoId: String? = null

    @Nullable
    private var mTooSlowToldVideoId: String? = null

    /**
     * The video whose frame drops at a speed the user's minimum leaves no fix for were told (see tellDropsAtMinimum): once a video
     */
    @Nullable
    private var mDropsAtMinimumToldVideoId: String? = null

    /**
     * The format a lowering for the line's speed went down from, of mRaiseVideoId, to go back up to as the line keeps up again (see
     * #checkRaise): null for none
     */
    @Nullable
    private var mRaiseTo: FormatItem? = null

    @Nullable
    private var mRaiseVideoId: String? = null

    /**
     * The limit the lowering for the line's speed set (see #lowerVideoFormat), let go when a raise goes back to mRaiseTo
     */
    @Nullable
    private var mLineLimit: FormatItem? = null

    /**
     * Elapsed realtime from which a raise may be tried: RAISE_WAIT_MS after a lowering, a stall or a raise
     */
    private var mRaiseAfterMs = 0L

    /**
     * Elapsed realtime of the last raise, -1 for none of mRaiseVideoId
     */
    private var mRaisedAtMs = -1L
    private var mIsRaiseBlocked = false

    /**
     * The video whose format the user picked a frame-drop fix went over, once (see #allowDropsFixOverPick)
     */
    @Nullable
    private var mDropsPickOverVideoId: String? = null

    /**
     * The format last lowered to for the line's speed, and when (elapsed realtime): the next videos start no higher for LINE_CAP_MS
     * (see applyLineCap)
     */
    @Nullable
    private var mLineCap: FormatItem? = null
    private var mLineCapMs = 0L

    /**
     * How long mLineCap holds from mLineCapMs: LINE_CAP_MS, or LINE_CAP_LONG_MS on a line far below the format
     */
    private var mLineCapKeepMs = LINE_CAP_MS

    /**
     * The cap kept by a run before was read (see restoreLineCap): once a run
     */
    private var mIsLineCapRestored = false

    /**
     * Of a format bigger than the display that dropped frames this run (see applyDisplaySizeLowering): its codec, size (the shorter
     * side) and frame rate, null codec for none. The next videos of the kind start at the display's size (see applyDisplaySizeAtStart).
     */
    @Nullable
    private var mDisplayDropCodec: String? = null
    private var mDisplayDropSize = 0
    private var mDisplayDropFps = 0f

    /**
     * The video started at the display's size (see applyDisplaySizeAtStart): once a video
     */
    @Nullable
    private var mDisplaySizeVideoId: String? = null

    /**
     * The one kept by the runs before was read (see DisplaySizeDrops, applyDisplaySizeAtStart): once a run
     */
    private var mIsDisplayDropRead = false

    /**
     * The video reloaded once for loads that slowed below its bitrate after a long play (see onHealthFailure)
     */
    @Nullable
    private var mSessionReloadVideoId: String? = null

    /**
     * The video whose decoders were released once for one that couldn't be made for want of memory (see applyEngineErrorAction)
     */
    @Nullable
    private var mDecoderMemoryVideoId: String? = null

    /**
     * The video whose AVC decoder couldn't be made or started, the decoders released for it (see isDecoderUnavailable): once a video
     */
    private var mDecoderAvcVideoId: String? = null

    /**
     * A start that never played buffers with its loading held back and its video decoder showing nothing: its stall is called now
     * (see checkHeldLoad)
     */
    private val mCheckHeldLoad = Runnable { checkHeldLoad() }
    private val mCheckLoadsAfterPause = Runnable { checkLoadsAfterPause() }

    /**
     * Played again after a pause of PAUSE_LOADS_CHECK_MS or more (see #checkLoadsAfterPause): when (elapsed realtime), how long it was
     * paused, and the video
     */
    private var mPlayAfterPauseMs = -1L
    private var mPauseLengthMs = 0L

    @Nullable
    private var mPlayAfterPauseVideoId: String? = null

    /**
     * Since when the video is paused (elapsed realtime), -1 when it isn't; when a pause of LONG_PAUSE_MS or more ended, -1 for none; the
     * video refreshed for a poToken error after one (see applySabrPoTokenAction)
     */
    private var mPausedSinceMs = -1L
    private var mLongPauseEndMs = -1L

    @Nullable
    private var mResumeRefreshVideoId: String? = null

    /**
     * The video the decoders' input size was raised for (see applyInputSizeRaise)
     */
    @Nullable
    private var mInputSizeVideoId: String? = null

    /**
     * A stop's message is held as the player's title (see holdStopTitle)
     */
    private var mIsStopTitleHeld = false

    /**
     * The video reloaded with the same client at the end of an outage (see runLongBufferingAction): once, its next stall is the client's
     */
    @Nullable
    private var mOutageEndVideoId: String? = null

    /**
     * The video that waited for the network (see waitForNetwork) and hasn't played since
     */
    @Nullable
    private var mNetworkWaitVideoId: String? = null

    /**
     * The last long stall (see isRepeatedStall)
     */
    private var mStallVideoId: String? = null
    private var mStallTimeMs = 0L

    /**
     * The live stream whose formats were last fetched again for its segments gone, and when (see onLiveSegmentsGone)
     */
    private var mLiveRefetchVideoId: String? = null
    private var mLiveRefetchMs = 0L

    /**
     * Where the playback started (see onPlay)
     */
    private var mPlayStartPositionMs = 0L

    /**
     * When the player's source last opened (see onSourceChanged), before its streams' first request: a protection status told
     * before is of a stream before (see isAttestationPending)
     */
    private var mSourceChangedMs = 0L

    /**
     * The video stopped at the attestation wall (see countWallSwitch), where it stopped, and the clients its formats came from at the
     * switches made for it since: null for none
     */
    private var mWallVideoId: String? = null
    private var mWallPositionMs = 0L
    private val mWallClients = ArrayList<String>()
    private var mWallSwitches = 0
    private var mWallSwitchMs = 0L

    /**
     * A tunneled freeze the user paused, of this video: turned off, its player restarted once it plays again (see onPlay)
     */
    private var mTunnelingRestartVideoId: String? = null

    /**
     * A client of the wall's lap asked for a sign-in, not for the viewer's age: a bot check (see isSignInAsked)
     */
    private var mIsWallSignInAsked = false

    /**
     * The video whose SABR request was refused after it played, and when its player response was fetched again for it (see
     * applySabrRefusedRefetch)
     */
    private var mSabrRefetchVideoId: String? = null
    private var mSabrRefetchMs = 0L

    /**
     * The video SABR refused before it played (see applySabrProtocolErrorAction), and the clients whose fresh session or repeated request
     * was refused for it since it last played: one of them come round again, every client had its try (see countSabrRefusal)
     */
    @Nullable
    private var mSabrRefusedVideoId: String? = null
    private val mSabrRefusedClients = ArrayList<String>()

    /**
     * The video whose own client was dropped for failing it (see applyClientPickDrop): once a video
     */
    @Nullable
    private var mPickDropVideoId: String? = null

    /**
     * The decoded buffers with sound in them when it last played (see SilenceDetector#getSoundBuffers): more by the check, its codec was
     * heard (see SoundCodecs)
     */
    private var mSoundBuffersAtPlay = 0L
    private val mCheckAudioPlayed = Runnable {
        val player = getPlayer()
        if (player != null && player.isPlaying() && player.getPositionMs() - mPlayStartPositionMs >= AUDIO_PLAYED_MS) {
            // Heard: the codec plays with sound on the device, a stream of it silent from its start is the video's (see
            // applySilentAudioFallback)
            if (SilenceDetector.getSoundBuffers() > mSoundBuffersAtPlay) {
                SoundCodecs.onSound(getContext(), getMimeType(player.getAudioFormat()))
            }

            FormatAttempts.onAudioPlayed()
            // A track refused after this is another time's
            mAudioInitErrorCount = 0
            mAudioInitRetries.reset()
            mIsAudioRefusedByDevice = false
            mDeviceAudioRetries.reset()
        }
    }

    override fun onInit() {
        mVideoLoaderController = getController(VideoLoaderController::class.java)
        MainThreadHolds.setUiDescriber(mUiDescriber)
    }

    /**
     * What the screen shows over the video, for a hold of the main thread and the playback's health failures (see MainThreadHolds): e.g.
     * "overlay,controls", "card preview", "video" for nothing over it. Another screen on top of the player is named first (e.g.
     * "SettingsView"). The Allwinner box's drops came with a 0.4-1.0 s Choreographer frame each time (FBHSKBXY #1, #12, #13; S1AVSRBN's
     * 18), and what it drew wasn't known.
     */
    @Nullable
    fun describeUi(): String? {
        val shown = ArrayList<String>()
        val context = getContext()
        val top: Class<*>? = if (context != null) ViewManager.instance(context).getTopView() else null

        if (top != null && top != PlaybackView::class.java) {
            shown.add(top.simpleName)
        }

        val player = getPlayer()

        if (player == null) {
            shown.add("no player")
        } else {
            if (isEmbedPlayer()) {
                shown.add("card preview")
            }

            if (player.isOverlayShown()) {
                shown.add("overlay")
            }

            if (player.isControlsShown()) {
                shown.add("controls")
            }

            if (player.isSuggestionsShown()) {
                shown.add("suggestions")
            }

            if (player.isInfoCardShown()) {
                shown.add("info card")
            }
        }

        return if (shown.isEmpty()) "video" else TextUtils.join(",", shown)
    }

    override fun onEngineError(type: Int, rendererIndex: Int, error: Throwable?) {
        Log.e(TAG, String.format("Player error occurred: %s. Trying to fix…", type))

        val failure = newFailure(PlayerFailure.KIND_ENGINE_ERROR).engineError(type, rendererIndex, error)

        if (type == PlayerEngineEventListener.ERROR_TYPE_SOURCE) {
            addSourceErrorDetails(failure, error)
        }

        // A card's preview refused: how old its formats were, whether cached, and its fetch's answers (3FE9JHPQ #7)
        if (isEmbedPlayer() && isRefused(error)) {
            FormatAttempts.addRefusedPreviewDetails(failure, if (getVideo() != null) getVideo()!!.videoId else FormatAttempts.getVideoId())
        }

        mBufferingDetector.reset()
        stopBufferingChecks()
        // Before this one's: the stand it may end was told first
        endLiveHeadStand("error")
        Utils.removeCallbacks(mCheckAudioPlayed)
        FormatAttempts.onPlaying(false)
        Plays.onPlaying(false, getPositionMs())
        markFailedStream(type, rendererIndex, error)

        if (type != PlayerEngineEventListener.ERROR_TYPE_SOURCE) {
            // A renderer's error, or an unexpected one, resets the renderers whatever the foreground mode (see
            // ExoPlayerImplInternal#stopInternal): the decoders went with it, the one just told failed too. The next attempt's are new.
            FormatAttempts.onDecodersReleased()
        }

        try {
            runEngineErrorAction(type, rendererIndex, error, failure)
        } finally {
            failure.record()
        }
    }

    /**
     * What the source failed on, as a stall tells it (see onLongBuffering): where its tracks' last loads end and how fast they came, what's
     * buffered, the loads that failed since it last played with each try's time and error (see LoadErrors#describeSincePlay), and the
     * number of the server the failed request went to (see FormatAttempts#getHostNumber). R71TW3F4 #1-#13: a read that timed out every
     * 40 s, 13 times, and nothing told which load hung, how its tries went, nor on which server. A SABR request refused with HTTP 401 or
     * 403 says what it asked for and how old its session was, as a SabrProtocolError does (see applySabrProtocolErrorAction): WVE7ZKDD #2,
     * a 403 on a rewind, couldn't tell whether the seek or a server change drew it. Diagnostics only: the fix goes on without them.
     */
    private fun addSourceErrorDetails(failure: PlayerFailure, @Nullable error: Throwable?) {
        try {
            failure.clientAttempts(getSkippedClientAttempts())

            val player = getPlayer()
            if (player != null) {
                val positionMs = player.getPositionMs()
                val bufferedPositionMs = player.getBufferedPositionMs()
                FormatAttempts.addStallDetails(failure, positionMs)
                failure.detail("bufferedMs", if (bufferedPositionMs >= 0) bufferedPositionMs - positionMs else null)
            }

            failure.detail("loadErrors", LoadErrors.describeSincePlay())
            val hostNumber = FormatAttempts.getHostNumber(getFailedHost(error))
            failure.detail("hostNumber", if (hostNumber > 0) hostNumber else null)
            val refused = SabrRefusedRequest.of(error)

            if (refused != null) {
                failure.detail("sabrRequest", refused.request)
                failure.detail("sabrSessionAgeMs", if (refused.sessionAgeMs >= 0) refused.sessionAgeMs else null)
            }
        } catch (e: RuntimeException) {
            Log.e(TAG, String.format("Can't read what the source failed on: %s", e.message))
        }
    }

    /**
     * Of the video's last fetch (the one the stream's formats came from, or a prefetch's, see FormatInfoWrapper#selectPlaybackFormatInfo),
     * when a client before the one that gave them failed: why they're that client's. Signed out, autoplay went
     * on WEB after ten videos on TV, and the 217 errors of the attestation wall that followed didn't say what TV had answered (EENAQFZF
     * #1-#65). Null when the first client tried gave them: the player's client says as much.
     */
    @Nullable
    private fun getSkippedClientAttempts(): List<ClientAttempts.Attempt>? {
        val video = getVideo()
        val attempts = if (video != null) ClientAttempts.get(video.videoId) else null

        if (attempts == null) {
            return null
        }

        for (attempt in attempts) {
            if (ClientAttempts.RESULT_OK != attempt.result) {
                return attempts
            }
        }

        return null
    }

    /**
     * The server's name of the request the error is of (see HttpDataSourceException#dataSpec), null when not known
     */
    @Nullable
    private fun getFailedHost(@Nullable error: Throwable?): String? {
        var cause: Throwable? = error
        while (cause != null) {
            if (cause is HttpDataSourceException) {
                val dataSpec: DataSpec? = cause.dataSpec
                return if (dataSpec != null && dataSpec.uri != null) dataSpec.uri?.host else null
            }

            if (cause.cause === cause) {
                break
            }
            cause = cause.cause
        }

        return null
    }

    override fun onLongBuffering() {
        val player = getPlayer() ?: return

        // Paused while it buffered (e.g. by the remote's media key): ExoPlayer tells no pause in its buffering state, so the timer ran
        // on. The user's wait, not a stall, and a reload would play it again (QYZPW0FN #2: 19 s after a pause, its reload unpaused
        // the video). Played again, its buffering is timed anew (see onBuffering).
        if (!player.getPlayWhenReady()) {
            Log.d(TAG, "Long buffering while paused: not a stall")
            return
        }

        // It plays: the timer outlived the buffering it was started for, with no play told after it to stop it (a seek that ended with
        // the player already playing, see onSeekEnd). ZEWM787N #3, #5, #6, #8-#10: six videos, each "stalled" 20 s after the user went
        // back to 0:00, playing with 30-40 s buffered, and each was reloaded for it.
        if (player.isPlaying()) {
            Log.d(TAG, "Long buffering while playing: not a stall")
            return
        }

        // A raise waits for the line to play without one (see #checkRaise)
        mRaiseAfterMs = SystemClock.elapsedRealtime() + RAISE_WAIT_MS
        val failure = newFailure(PlayerFailure.KIND_STALL)
        // Not reported again as a long stall once it plays (see FormatAttempts#onStallFailure)
        FormatAttempts.onStallFailure()
        // A start found hung before its 20 s (see #isStartHung): how long it had loaded
        val hungStartMs = mBufferingDetector.takeHungStartMs()

        if (hungStartMs >= 0) {
            failure.detail("hungStartMs", hungStartMs)
        }

        // A stall whose loads were found too slow for it before its 20 s (see #isStallHopeless): how long it had gone on
        val hopelessStallMs = mBufferingDetector.takeHopelessStallMs()

        if (hopelessStallMs >= 0) {
            failure.detail("hopelessStallMs", hopelessStallMs)
        }
        val positionMs = player.getPositionMs()
        val bufferedPositionMs = player.getBufferedPositionMs()
        FormatAttempts.addStallDetails(failure, positionMs)
        // What the player has past the position, the least of its tracks: where the last segments loaded end (see
        // FormatAttempts#addStallDetails) isn't, a stall with "33 s" of video loaded ahead didn't tell why it waited (J9T6DZWN #2)
        failure.detail("bufferedMs", if (bufferedPositionMs >= 0) bufferedPositionMs - positionMs else null)
        // Why nothing loads, and what the video decoder was given and showed: a stall with 30-35 s buffered and nothing loaded for 20 s
        // didn't tell whether the player held its loading back or a decoder had taken it all (96YV3AK4)
        LoadHolds.addDetails(failure)
        VideoDecoderState.addDetails(failure)
        RendererWaits.addDetails(failure)
        var isHeld = false

        try {
            isHeld = runLongBufferingAction(failure)
        } finally {
            // Held as a live head stand's, or counted on its first (see holdLiveHeadStand): recorded when the stand ends
            if (!isHeld) {
                // Another fix than the head's wait: the stand it was in is over, and told first
                endLiveHeadStand("other_fix")
                failure.record()
            }
        }
    }

    /**
     * The start hangs where a wait doesn't help: acted on before its long buffering's 20 s (see BufferingDetector#HUNG_START_MS), as one
     * of its full time is. One track's first segment came and the other's request hangs, the first time for the video (its one reload,
     * see #isFirstStuckLoad: DMSTNYZ2 #1, WJC1078J #1, the reload after 20 s played in 0.8 s), or, with neither come, a connection
     * still connects HUNG_CONNECT_MS on (a network wait's reload on new connections: XJHG3WD3 #1-#3, TLS handshakes that hung 12 s). Not
     * a lookup that hangs: the DNS fix goes by the 20 s as before.
     */
    override fun isStartHung(): Boolean {
        val video = getVideo()
        val player = getPlayer()

        if (!isOfflineVideo() || video == null || player == null || !player.getPlayWhenReady() || player.isPlaying()
            || mVideoLoaderController?.isFixPending() == true
        ) {
            return false
        }

        if (VideoStarts.isOneTrackStuck()) {
            return !Helpers.equals(video.videoId, mStuckLoadVideoId)
        }

        val stuckConnection = Connections.getStuckConnection(HUNG_CONNECT_MS)

        return stuckConnection != null && stuckConnection.startsWith(Connections.STUCK_CONNECT)
    }

    /**
     * A stall of a video that played, not a live stream's: its loads come slower than its format plays (see FormatAttempts#isTooSlow),
     * and aren't failing on their connection nor stuck in one (see #isConnectionTooSlow; 7GQ6ESED #2 was a stall of TLS handshakes), so
     * a wait doesn't catch up. Acted on before its long buffering's 20 s (see BufferingDetector#HOPELESS_STALL_MS), as one of its full
     * time is (see runLongBufferingAction: a lowering, a crawl's reload). 0A4V80D1 #1: 21.7 s frozen on a 4K60 load that came at a
     * quarter of real time, then lowered at 20 s to 1440p, which played with no stall.
     */
    override fun isStallHopeless(): Boolean {
        val player = getPlayer() ?: return false

        return isOfflineVideo() && getVideo() != null && player.getPlayWhenReady() && !player.isPlaying()
                && mVideoLoaderController?.isFixPending() != true && !LoadErrors.hasConnectionErrorWithin(CONNECTION_ERROR_WINDOW_MS)
                && Connections.getStuckConnection(STUCK_CONNECTION_MS) == null && FormatAttempts.isTooSlow()
    }

    /**
     * The playback goes wrong without an error (see PlaybackHealth), before its failure is recorded: it stalls again and again on a
     * connection slower than the format plays (J9T6DZWN #3, #4, #6: 4K60, 3 stalls in a minute each time, with no fix), or drops frames
     * at a frame rate no decoder declares for its size (J7VJY9TH #1: 4K60 on a decoder that declares 2160p30, 215 frames dropped).
     * A lower quality, for this video only, as a repeated long stall gets (see runLongBufferingAction), in the player that plays (see
     * setLowerFormat). A connection that stops answering isn't one too slow (see FormatAttempts#isTooSlow, #isLoadStopped): a lower
     * quality stalls the same way. A picture that freezes through a tunneled decoder plays on without tunneling (see TunnelingFallback).
     */
    override fun onHealthFailure(kind: String, failure: PlayerFailure) {
        val player = getPlayer()

        if (kind == PlaybackHealth.KIND_STALLS) {
            // A raise waits for the line to play without them (see #checkRaise)
            mRaiseAfterMs = SystemClock.elapsedRealtime() + RAISE_WAIT_MS
        }

        // What its loads did, whatever's done: lowered for stalls, it didn't tell whether a server was slow or the format too big for the
        // connection (93HXRTB5 #1: 3 stalls of a 4K VP9 at 8.3 Mbps, lowered to 1440p, which played 48 min). As a long stall's.
        if (kind == PlaybackHealth.KIND_STALLS && player != null) {
            FormatAttempts.addStallDetails(failure, player.getPositionMs())
        }

        // What the screen showed as the frames dropped: the main thread's hold tells what it showed then (see MainThreadHolds)
        if (kind == PlaybackHealth.KIND_FRAME_DROPS) {
            failure.detail("uiShown", describeUi())
        }

        // Not over a fix already asked for (e.g. a long stall's reload)
        if (mVideoLoaderController?.isFixPending() == true) {
            return
        }

        // Nothing to show it on (see PlaybackHealth#onSample): not the format's, no format fixes it
        if (kind == PlaybackHealth.KIND_NO_VIDEO && failure.getDetail("hasSurface") == false) {
            return
        }

        // A picture that stands still at the video's end, or past it, is the end: its decoder never told it (a tunneled one shows the
        // frames itself). ZN893J9B #117: the clock ran on to 3:54.8 of a 3:49.7 video, the audio done at 3:32.5, and the engine was
        // restarted without tunneling for a freeze, at the end of the video. Not one the user paused (see PlaybackHealth): ended, the
        // next video would play over the pause.
        if ((kind == PlaybackHealth.KIND_VIDEO_FROZEN || kind == PlaybackHealth.KIND_NO_VIDEO) && isOfflineVideo()
            && failure.getDetail("endedByPause") != true && isAtVideoEnd(VIDEO_END_THRESHOLD_MS)
        ) {
            failure.action("play_end")
            getMainController()?.onPlayEnd()
            return
        }

        // One skip to a keyframe: the renderer was late once by more than half a second (the device or its main thread held up), a jump
        // in the picture rather than drops that go on (see PlaybackHealth#isDropsOneSkip). No fix of the format: ZEWM787N #7, one
        // 113-frame jump after 16 min, was counted as the codec's drops and restarted the engine on another; 671PQG5E #3 restarted a live
        // stream to 720p for one 40-frame jump. Not drops reported again after a report with no fix (dropsAgain): they went on, and a
        // decoder too slow for the rate skips to a keyframe every few seconds. E2S887JN #2: VP9 4K60 at 2x, 676 of 735 dropped in its
        // re-report, read as one skip and let go.
        if (kind == PlaybackHealth.KIND_FRAME_DROPS && failure.getDetail("oneSkip") == true
            && failure.getDetail("dropsAgain") != true
        ) {
            return
        }

        // Dropped while the device held: its main thread held 500 ms or more, a health sample came 1 s late or more, or the picture
        // stood still (see ExoPlayerController#recordHealthFailure). The device's, not the decoder's: not counted as the codec's drops
        // (see FrameDropCodecs), and no fix of the codec, the frame rate or the quality. Each start's burst on the Proeletronic box came
        // with a 0.5-1.1 s Choreographer frame, and so did A82ZMX0Z #9-#12 and #15 (each a 1.6-4.6 s reload); MGVXCBXR #2, #3 came after
        // a still picture. Counted, they put VP9 and AVC 720p60 in FrameDropCodecs for 30 days, and every 720p60 video there would have
        // restarted at 30 fps.
        if (kind == PlaybackHealth.KIND_FRAME_DROPS && failure.getDetail("dropsAtHold") == true) {
            failure.action("drops_at_hold")
            return
        }

        // A live stream's too: C2TJMVW6's was one
        if (applyDisplaySizeLowering(kind, failure)) {
            return
        }

        // A live stream played well behind its head (its DVR window): its segments are there already, so loads slower than it plays are
        // the connection's, as a video's are. QPQQ7BYA #1: 3.4 h behind, 1.66 Mbps for a 2.9 Mbps stream, 8 stalls in 36 min and no
        // fix. Not at its head: its loads come as fast as the stream is made (61AE6ETQ #1: 367 kbps of a 373 kbps stream). Lowered in
        // the player that plays, as #applyDisplaySizeLowering does.
        if (!isOfflineVideo() && kind == PlaybackHealth.KIND_STALLS && isLiveBehindHead() && isTooSlowToKeepUp()) {
            val lower = lowerVideoFormatToThroughput()

            if (lower != null) {
                failure.action("lower_quality")
                setLowerFormat(lower)
                return
            }
        }

        // A live stream's clock stands still at a "head" its server tells far behind the end of its window: SQYN4WQX #3 stood at
        // 1:25:59.9 of a 2:33:09 timeline, ready with 1 frame, for 18m39s, with no fix (a live stream got none past this). Sent to the end
        // of the window (see applyLiveEndSeek). Not one the user paused.
        if (kind == PlaybackHealth.KIND_VIDEO_FROZEN && failure.getDetail("clockStill") == true
            && failure.getDetail("endedByPause") != true && isLiveHeadFarBehind(getLongDetail(failure, "frozenMs"))
            && !isLiveEndSeekSpent()
        ) {
            applyLiveEndSeek(failure)
            return
        }

        if (!isOfflineVideo()) {
            return
        }

        // The picture stands still while the sound plays on, through a tunneled decoder: the setting is the user's (off by default),
        // and a restart that kept it froze again 13 s later (18CK8PQ0 #2, #3). All 7 freezes of that device were of its tunneled VP9
        // decoder: after a resume's seek, a switch from AVC, or mid-play. A clock that stands still isn't the decoder's.
        val isClockStill = failure.getDetail("clockStill") == true
        // The user paused the frozen picture (see PlaybackHealth): the freeze is over, and a restart or a reload would play it again
        val isEndedByPause = failure.getDetail("endedByPause") == true

        // Whether this player tunnels, not whether the fallback was on: a start's freeze, or one the user paused, turned it off without
        // a restart, and this player tunnels still
        if (kind == PlaybackHealth.KIND_VIDEO_FROZEN && !isClockStill && VideoDecoderState.isTunneling()) {
            applyTunnelingOff(failure, !isEndedByPause, TunnelingFallback.turnOff(getContext()))
            // Paused, restarted once it plays again: the picture may stand still then too, and it's reported once for the format
            val video = getVideo()
            mTunnelingRestartVideoId = if (isEndedByPause && video != null) video.videoId else null
            return
        }

        // A tunneled decoder took input and showed no frame at all: the freeze's fix, as its picture never came. ZN893J9B #44, #50, #53,
        // #84, #97: 0 frames from 110 buffers in 6.4 s after a format pick, the keyframe 3 s behind, and nothing was done. Only of a
        // decoder whose frames are counted (see VideoDecoderState#isRenderedCountKnown): one that reports none of the frames it shows
        // has no first frame told either, on every play, and tunneling that works would be turned off for it.
        if (kind == PlaybackHealth.KIND_NO_VIDEO && VideoDecoderState.isTunneling() && VideoDecoderState.isRenderedCountKnown()) {
            applyTunnelingOff(failure, true, TunnelingFallback.turnOff(getContext()))
            return
        }

        // A start's picture stood still through a tunneled decoder, and it's over: no restart, the next player is made without it (see
        // ExoPlayerController#setTrackSelector), and it counts toward its suspension. Y1D66CNW #1: 3.5 s still after a restore seek, the
        // device's fourth such freeze, all of them a start's, and the fallback heard of none.
        if (kind == PlaybackHealth.KIND_START_FROZEN && !isClockStill && VideoDecoderState.isTunneling()) {
            // Off already, by a start's freeze before (the player is kept from video to video): this one tunnels still, restarted
            val isTurnedOff = TunnelingFallback.turnOff(getContext())
            applyTunnelingOff(failure, !isTurnedOff, isTurnedOff)

            return
        }

        // The picture and the clock stand still, with the poToken's attestation pending: the server holds back the media, as a stall of
        // it does (see runLongBufferingAction), and the player stays ready. 97Z1YWD3 #13: reloaded at 0:59.9, 3 frames in 8.5 s, and
        // 58 s more of it till the user left. Not one the user paused: the reload would play it.
        if (kind == PlaybackHealth.KIND_VIDEO_FROZEN && isClockStill && !isEndedByPause && isAtAttestationWall()) {
            applyAttestationWallSwitch(failure)
            return
        }

        // The picture stands still while the sound plays on, through a decoder that doesn't tunnel, after this video was reloaded for that
        // decoder taking input and showing nothing (see runLongBufferingAction): the same decoder fails it again, its other codec plays.
        // AX3FKJJ1 #1-#2: OMX.amlogic.vp9.decoder.awesome2 took 35 buffers and showed nothing in 20 s, and its reload showed 10 frames, then
        // none for 8.3 s, with no fix, while avc1 1080p30 was offered. 1 of 106 plays of vp9 1080p30 there failed: this video's.
        if (kind == PlaybackHealth.KIND_VIDEO_FROZEN && !isClockStill && !isEndedByPause && !VideoDecoderState.isTunneling()
            && isStuckDecoderAgain()
        ) {
            applyStuckDecoderCodec(failure)
            return
        }

        // Silent for all it played: the stream's. A sound that came and went is the video's.
        if (kind == PlaybackHealth.KIND_AUDIO_SILENT) {
            if (failure.getDetail("silentFromStart") == true) {
                applySilentAudioFallback(failure)
            }

            return
        }

        val videoFormat = player?.getVideoFormat()
        val format: Format? = videoFormat?.track?.format
        // Not a stall whose loads failed on their connection lately, or with one stuck (see isConnectionTooSlow): the time with nothing
        // that came counts as a slow line once the stall is over (the loads stopped is only seen while it buffers). 7GQ6ESED #2: a 19.5 s
        // stall of TLS handshakes that timed out, told 35 ms after it ended, read 391 kbps against 1.2 Mbps and was lowered to 720p,
        // with the new load at hand coming fast; raised back 2m10s later, 720p having loaded at 2.2 Mbps and the 1080p at 12 Mbps.
        val isTooSlow = kind == PlaybackHealth.KIND_STALLS && isConnectionTooSlow(failure)
        val isBeyondDecoder = kind == PlaybackHealth.KIND_FRAME_DROPS && TrackSelectorUtil.isFrameRateBeyondDecoder(format)
        val stalled = getVideo()

        // SABR's loads slowed below the format's bitrate after it had played long on loads several times faster (see
        // FormatAttempts#isSlowedAfterLongPlay): the stream's session, not the line. A new one first, once a video: AQ20EQG9 #1 and
        // QC3559PG #1-#2, one four-hour video, 1.4 Mbps at 44:54 and 3.8 Mbps at 3h14m of a 4.3 Mbps format on a line that had
        // averaged 21-25 Mbps; each reload loaded at 20 Mbps again and played on with no stall. Lowered, it would have stayed lowered.
        if (isTooSlow && stalled != null && PlayerFailure.PROTOCOL_SABR == mVideoLoaderController?.getFormatProtocol()
            && FormatAttempts.isSlowedAfterLongPlay() && !Helpers.equals(stalled.videoId, mSessionReloadVideoId)
        ) {
            mSessionReloadVideoId = stalled.videoId
            failure.action("session_reload").action("refetch_formats").action("reload_video")
            YouTubeServiceManager.instance().invalidateFormatCache()
            mVideoLoaderController?.reloadVideo(0, failure.kind)
            return
        }
        // One load crawls after a long play on fast ones (see FormatAttempts#isFastOverLongPlay): reloaded on new requests first, not
        // lowered to the crawl's speed (8PPXEJY1 #2: 1080p lowered to 360p, which loaded at 14.8 Mbps). Lowered if it crawls again.
        if (isTooSlow && isCrawlAfterFastPlay()) {
            failure.action("crawl_reload").action("reload_video")
            mVideoLoaderController?.reloadVideo(0, failure.kind)
            return
        }

        // The user picked the format in the player for this video: not lowered for the line's speed, told why it stalls, as a start too
        // slow for it is (see runLongBufferingAction)
        if (isTooSlow && isFormatPickedForVideo()) {
            failure.action("too_slow_for_pick")
            tellTooSlowForPick()
            return
        }

        if (isBeyondDecoder && !allowDropsFixOverPick(failure, videoFormat)) {
            return
        }

        // Lowered in the player that plays, as #applyDisplaySizeLowering does, not by an engine restart: AX3FKJJ1 #5's restart for a
        // 5 s stall took a 2322 ms start of its own and dropped 17 s of buffered audio, and the user left 1.3 s into it
        val lower = if (isTooSlow) lowerVideoFormatToThroughput() else if (isBeyondDecoder) lowerVideoFormat(Integer.MAX_VALUE) else null

        if (lower != null) {
            failure.action("lower_quality")
            setLowerFormat(lower)
            return
        }

        // A codec the decoder declares for this frame rate, dropping frames on video after video at the rate it's decoded at (the video's
        // times the speed, see FrameDropCodecs): another one of the same size, for this video only (0HCC641V #2: AVC 1080p50 at 1.5x
        // dropped 80 of 120 frames, the second such video; VP9 at 1.5x then dropped 9 of 808 in its first 10 s, 150 in 13m44s). The rate
        // isn't the decoder's declared one: VP9 kept up with 75 frames a second where every decoder there declares 1080p60, and the quality
        // lowered to 720p (see isBeyondDecoder) would have been the worse fix. A first video's drops may be its own (436Q6MET: a 4K60 start
        // dropped 151 frames in its first 10 s, then none in 32 min). The drops of a decoder catching up to where a seek or a resume sent
        // it are left out by PlaybackHealth, only the ones that went on past its catch-up are reported (see
        // PlaybackHealth#isDropsAfterCatchUp): MD8RQZM2 #1's start resumed at 0:02 dropped 75 of 83 frames 1.1-1.6 s in, on a device whose
        // AV1 2160p60 had played 69 times with no failure, and two such would have sent its 4K60 to VP9. A start from where the player was
        // has nothing to catch up on: its drops are the codec's (EY23XNK9: VP9 60fps starts dropped 48-57 frames in their first 10 s,
        // AV1 0-1).
        // Not a card's preview: its drops on a small surface over the UI say nothing of the codec in the player.
        // The kinds of FrameDropCodecs that decided, told with the fix (see addFrameDropKind): H39TZ5YD #1 and EQ82C19S #2, #3 went to AVC
        // 720p30 over the VP9 720p30 offered, which the user put back by hand (14 dropped in 15 min), and nothing told what FrameDropCodecs
        // held for VP9.
        val dropKinds = ArrayList<String>()
        val isCodecDropping = kind == PlaybackHealth.KIND_FRAME_DROPS && !isBeyondDecoder && !isEmbedPlayer()
                && isDroppingOnVideoAfterVideo(videoFormat, dropKinds)

        // Reported again after a report with no fix (see PlaybackHealth#onDropsUnfixed): the drops went on in the same play. Not waited
        // for a second video: the next size down, or the same size at a lower frame rate, in the player that plays. VW3JXSR4 #1:
        // 4K60 dropped 160 more frames in 7.7 s after its first report, and the user left; 0MN3HFCF #1: VP9 1080p50 at 1.5x, the
        // start's own pick for AV1 and AVC dropping at that rate, dropped a quarter of its frames till the user changed it by hand;
        // 28DKREDG #1: 4K60 at 2x, 3067 dropped in 48 s.
        val isDropsAgain = !isCodecDropping && kind == PlaybackHealth.KIND_FRAME_DROPS && !isBeyondDecoder && !isEmbedPlayer()
                && failure.getDetail("dropsAgain") == true

        if (!isCodecDropping && !isDropsAgain) {
            return
        }

        if (!allowDropsFixOverPick(failure, videoFormat)) {
            return
        }

        try {
            if (isDropsAgain) {
                applyDropsLowering(videoFormat, failure, dropKinds)
            } else {
                applyCodecDropsFix(videoFormat, failure, dropKinds)
            }
        } finally {
            if (dropKinds.isNotEmpty()) {
                failure.detail("frameDropKinds", TextUtils.join(", ", dropKinds))
            }
        }
    }

    /**
     * The codec playing drops frames at its rate on video after video (see onHealthFailure): another codec of the same size, or with every
     * other one of the size dropping at its rate too (or none), the next size down, else the same size at a lower frame rate. For this
     * video only.
     *
     * @param dropKinds the kinds of FrameDropCodecs that blocked an option or were chosen are added to it (see addFrameDropKind)
     */
    private fun applyCodecDropsFix(@Nullable video: FormatItem?, failure: PlayerFailure, dropKinds: MutableList<String>) {
        val speed = getPlayer()?.getSpeed() ?: 1f
        val other = findOtherVideoCodec(video, speed, dropKinds)
        val otherKind = if (other != null) getFrameDropKind(other, getCodecName(other), speed) else null

        // Every other codec of the size dropped at its rate too: another one drops as well, the next size down (BQJTQQ6T #3: AVC 1080p50
        // at 1.6x went to VP9, which dropped 130 of 807 frames, as AV1 had). In the player that plays, as #applyDisplaySizeLowering does.
        val isEveryCodecDropping = other == null || FrameDropCodecs.hasDropped(getContext(), otherKind)

        if (isEveryCodecDropping) {
            applyDropsLowering(video, failure, dropKinds)
            return
        }

        if (applyVideoCodecLimit(other)) {
            addFrameDropKind(dropKinds, otherKind, "chosen")
            failure.action("other_codec:" + getCodecName(other)).action("restart_engine")
            mVideoLoaderController?.restartEngine(failure.kind)
        }
    }

    /**
     * No other codec to play the size on (see applyCodecDropsFix), or its drops went on with no fix (see onHealthFailure): the next size
     * down, in the player that plays, as #applyDisplaySizeLowering does; with nothing smaller allowed, the same size at a lower frame
     * rate. At a speed that makes the frame rate too many (see #isRateBeyondAtSpeed), a lower frame rate first. For this video only.
     */
    private fun applyDropsLowering(@Nullable video: FormatItem?, failure: PlayerFailure, dropKinds: MutableList<String>) {
        // The frame rate at the speed is the decoder's load, at any size: 60 fps at 2x is 120. A format of a rate that keeps under it,
        // the biggest, before any size down at 60 fps. E2S887JN #1-#6: 4K60 at 2x went 4K, 1440p, 1080p, 720p at 60 fps, each dropping
        // 25-45% of its frames, before 720p30, which dropped 10 in 10 s; 0PH4WF62 #4, #6, #8 the same at 720p.
        val keptRate = if (isRateFirst(video)) findKeptRateFormat(video, dropKinds) else null

        if (keptRate != null) {
            applyLowerFrameRateLimit(keptRate, dropKinds)
            failure.action("lower_fps:" + Math.round(keptRate.frameRate))
            setLowerFormat(keptRate)
            return
        }

        val lower = lowerVideoFormat(Integer.MAX_VALUE)

        if (lower != null) {
            failure.action("lower_quality")
            setLowerFormat(lower)
            return
        }

        // Nothing smaller allowed (720p or the user's minimum, see lowerVideoFormat): the same size at a lower frame rate the video
        // offers, else no fix. Another codec that dropped too went back and forth: S1AVSRBN's 720p60 videos went VP9 to AVC and back on
        // the same video 8-10 s apart, 13 engine restarts in 4.5 h, while VP9 720p30 (offered for them) dropped 1 of 327 frames. In the
        // player that plays, as the size down is: an engine restart reloads from the network, and 0PH4WF62's two restarts for 720p30
        // never played, their connects hanging.
        val slower = applyLowerFrameRate(video, dropKinds)

        if (slower != null) {
            failure.action("lower_fps:" + Math.round(slower.frameRate))
            setLowerFormat(slower)
        } else if (tellDropsAtMinimum(video)) {
            failure.action("drops_at_minimum")
        }
    }

    /**
     * Frame drops at a speed that nothing the user's minimum allows fixes (see applyDropsLowering, applySpeedCodec), and a format below it
     * would keep up (see #findKeptRateFormatBelowMinimum): told once a video, not lowered past it. The user set it: P48M563T set 1080 after
     * 18 lowerings at 2x of videos that offer 1080p at 60 fps only, where 1080p60 at 2x dropped 50-90 % of its frames and 720p30 almost
     * none.
     *
     * @return whether it was told
     */
    private fun tellDropsAtMinimum(@Nullable playing: FormatItem?): Boolean {
        val video = getVideo()
        val context = getContext()

        if (playing == null || video == null || context == null || isEmbedPlayer() || !isRateBeyondAtSpeed(playing)
            || Helpers.equals(video.videoId, mDropsAtMinimumToldVideoId)
        ) {
            return false
        }

        val below = findKeptRateFormatBelowMinimum(playing) ?: return false

        mDropsAtMinimumToldVideoId = video.videoId
        MessageHelpers.showLongMessage(
            context, context.getString(
                R.string.msg_drops_at_minimum, describeQuality(playing),
                describeSpeed(getPlayer()!!.getSpeed()), describeQuality(below), getPlayerData().minVideoHeight.toString() + "p"
            )
        )

        return true
    }

    /**
     * As findKeptRateFormat, of the formats below the user's minimum: the biggest whose frame rate at the speed keeps within
     * MAX_KEPT_FRAME_RATE and that hasn't dropped frames on the device at its rate. Null for none.
     */
    @Nullable
    private fun findKeptRateFormatBelowMinimum(playing: FormatItem): FormatItem? {
        val videoFormats = getPlayer()?.getVideoFormats() ?: return null

        val speed = getPlayer()!!.getSpeed()
        val minHeight = getMinLoweredHeight(playing)
        var kept: FormatItem? = null
        var keptSize = -1

        for (format in videoFormats) {
            val codec = getCodecName(format)
            val formatSize = Math.max(format.width, format.height)

            if (codec == null || formatSize <= keptSize || format.frameRate <= 0
                || format.frameRate * speed > MAX_KEPT_FRAME_RATE + 1 || getQualityHeight(format) >= minHeight
                || FrameDropCodecs.count(getContext(), getFrameDropKind(format, codec, speed)) > 0
            ) {
                continue
            }

            kept = format
            keptSize = formatSize
        }

        return kept
    }

    /**
     * E.g. "1080p60" for a message
     */
    private fun describeQuality(format: FormatItem): String =
        getQualityHeight(format).toString() + "p" + Math.round(format.frameRate)

    /**
     * E.g. "2x", "1.5x" for a message
     */
    private fun describeSpeed(speed: Float): String {
        val rounded = Math.round(speed * 100) / 100f

        return (if (rounded == rounded.toInt().toFloat()) rounded.toInt().toString() else rounded.toString()) + "x"
    }

    /**
     * At the speed, a lower frame rate before a smaller size (see findKeptRateFormat): past RATE_FIRST_FRAME_RATE frames a second, or past
     * MAX_KEPT_FRAME_RATE when the next size down of the codec at the same rate dropped frames on the device at it (its FrameDropCodecs
     * kind), or there's none. NNF0PYTN #1, #4, FZC0NPQA #1: at 1.5x on a 913 MB TV every 1080p50 (75 frames/s) dropped 30-40 %, and AVC
     * 720p50 played 15 min twice with 0.2 % dropped, where the rate first gives 720p25. At 2x (120 frames/s) 720p60 dropped 13-40 % too
     * (P48M563T), and VP9 720p30 kept up (QSWZQWT2 #2: 9 dropped in 19 s).
     */
    private fun isRateFirst(@Nullable video: FormatItem?): Boolean {
        if (!isRateBeyondAtSpeed(video)) {
            return false
        }

        val speed = getPlayer()!!.getSpeed()

        if (video!!.frameRate * speed > RATE_FIRST_FRAME_RATE) {
            return true
        }

        val smaller = findNextSizeDownAtRate(video)
        val kind = if (smaller != null) getFrameDropKind(smaller, getCodecName(smaller), speed) else null

        return kind == null || FrameDropCodecs.count(getContext(), kind) > 0
    }

    /**
     * Of the stream's formats of the codec and frame rate playing, the biggest smaller than it, not below the user's minimum: null for none
     */
    @Nullable
    private fun findNextSizeDownAtRate(playing: FormatItem): FormatItem? {
        val videoFormats = getPlayer()?.getVideoFormats() ?: return null
        val codec = getCodecName(playing) ?: return null

        val size = Math.max(playing.width, playing.height)
        val minHeight = getMinLoweredHeight(playing)
        var result: FormatItem? = null
        var resultSize = -1

        for (format in videoFormats) {
            val formatSize = Math.max(format.width, format.height)

            if (codec == getCodecName(format) && formatSize > resultSize && formatSize < size
                && Math.abs(format.frameRate - playing.frameRate) <= 1 && getQualityHeight(format) >= minHeight
            ) {
                result = format
                resultSize = formatSize
            }
        }

        return result
    }

    /**
     * The format playing is past MAX_KEPT_FRAME_RATE frames a second at the playback's speed (e.g. 60 fps at 1.5x)
     */
    private fun isRateBeyondAtSpeed(@Nullable video: FormatItem?): Boolean {
        val speed = getPlayer()?.getSpeed() ?: 1f

        return video != null && speed > 1.01f && video.frameRate > 0 && video.frameRate * speed > MAX_KEPT_FRAME_RATE + 1
    }

    /**
     * Of the stream's formats no bigger than the one playing and not below the user's minimum, the biggest whose frame rate at the speed
     * keeps within MAX_KEPT_FRAME_RATE and that hasn't dropped frames on the device at its rate (see FrameDropCodecs): of the codec
     * playing first. Null for none.
     *
     * @param dropKinds the kinds that blocked an option are added to it
     */
    @Nullable
    private fun findKeptRateFormat(@Nullable playing: FormatItem?, dropKinds: MutableList<String>): FormatItem? {
        val videoFormats = getPlayer()?.getVideoFormats() ?: return null

        if (playing == null) {
            return null
        }

        val speed = getPlayer()!!.getSpeed()
        val size = Math.max(playing.width, playing.height)
        val minHeight = getMinLoweredHeight(playing)
        val playingCodec = getCodecName(playing)
        var kept: FormatItem? = null
        var keptSize = -1

        for (format in videoFormats) {
            val codec = getCodecName(format)
            val formatSize = Math.max(format.width, format.height)

            if (codec == null || formatSize <= 0 || formatSize > size || format.frameRate <= 0
                || format.frameRate * speed > MAX_KEPT_FRAME_RATE + 1 || getQualityHeight(format) < minHeight
            ) {
                continue
            }

            val kind = getFrameDropKind(format, codec, speed)
            val dropped = FrameDropCodecs.count(getContext(), kind)

            if (dropped > 0) {
                if (!dropKinds.contains(kind.toString() + " dropped " + dropped)) {
                    addFrameDropKind(dropKinds, kind, "dropped $dropped")
                }

                continue
            }

            if (formatSize > keptSize || formatSize == keptSize && codec == playingCodec && codec != getCodecName(kept)) {
                kept = format
                keptSize = formatSize
            }
        }

        return kept
    }

    /**
     * For the failure's frameDropKinds: a kind of FrameDropCodecs consulted for a fix of frame drops, e.g. "vp9 720p30 dropped 2" for one
     * that blocked an option (on 2 videos), "avc 720p30 chosen"
     */
    private fun addFrameDropKind(@Nullable dropKinds: MutableList<String>?, @Nullable kind: String?, state: String) {
        if (dropKinds != null && kind != null) {
            dropKinds.add("$kind $state")
        }
    }

    /**
     * Bigger than the display can show, dropping frames: its size there looks the same and is less to decode, for this video, the first
     * one too, and the run's next videos of its kind from their start (see applyDisplaySizeAtStart). C2TJMVW6 #1, #2: a live stream's
     * VP9 1080p60 on a 720p TV dropped 102 of 182 frames, then 137 of 214, on a decoder that declares 1080p60, and the user left
     * after 35 s and 8 s; 3TKGJY3Z #1: VP9 1080p25 on a 720p TV, 31 of 91. Not a card's preview: its surface is small whatever the
     * display.
     *
     * Switched in the player that plays (as #applySpeedCodec does), not by an engine restart: CQ4YADYT #1's restart took 5.2 s, the reload
     * was still buffering at 9.1 s, and the user left. Not for drops after the clock stood still (see PlaybackHealth#isDropsAfterStillClock):
     * the device held, not the decoder (CQ4YADYT #1 too).
     *
     * @return whether it was lowered
     */
    private fun applyDisplaySizeLowering(kind: String, failure: PlayerFailure): Boolean {
        val player = getPlayer()
        val videoItem = getVideo()

        if (kind != PlaybackHealth.KIND_FRAME_DROPS || player == null || videoItem == null || isEmbedPlayer()
            || failure.getDetail("afterStillClock") == true
        ) {
            return false
        }

        val video = player.getVideoFormat() ?: return false
        val displaySize = getDisplaySize()
        val lower = if (displaySize > 0 && Math.max(video.width, video.height) > displaySize)
            lowerVideoFormat(displaySize) else null

        if (lower == null) {
            return false
        }

        failure.action("lower_to_display")
        FormatAttempts.onSelected(FormatAttempts.REASON_DISPLAY_SIZE)
        PlayerCommands.onFormat(PlayerCommands.SOURCE_APP, FormatAttempts.REASON_DISPLAY_SIZE, lower, player.getPositionMs())
        player.setFormat(lower)
        // The next videos of the kind start at the display's size (see applyDisplaySizeAtStart), in the runs after this one too (see
        // DisplaySizeDrops)
        mDisplayDropCodec = getCodecName(video)
        mDisplayDropSize = Math.min(video.width, video.height)
        mDisplayDropFps = video.frameRate
        mDisplaySizeVideoId = videoItem.videoId
        mIsDisplayDropRead = true
        DisplaySizeDrops.remember(getContext(), mDisplayDropCodec, mDisplayDropSize, mDisplayDropFps, displaySize)

        return true
    }

    /**
     * A format bigger than the display dropped frames on it this run (see applyDisplaySizeLowering): the next videos of its codec and
     * size, at its frame rate or above, start at the display's size before they drop. HQ5FT4V7 #1: the user's pick, AVC 1080p60, dropped
     * 109 of 422 frames in 7 s on a 720p TV before it was lowered, and each 1080p60 video after would have done the same. Not at a lower
     * frame rate: AVC 1080p30 played there with none dropped. Not over the user's pick in the player for the video, nor a card's preview.
     */
    private fun applyDisplaySizeAtStart() {
        // What the runs before learnt of this display, once (see DisplaySizeDrops): MR5Y9GWG #1's TV dropped a quarter of the first
        // ten seconds of two 1080p60 starts, five hours and three runs after the lowering before it
        if (!mIsDisplayDropRead) {
            mIsDisplayDropRead = true
            val kept = DisplaySizeDrops.get(getContext(), getDisplaySize())

            if (kept != null && mDisplayDropCodec == null) {
                mDisplayDropCodec = kept.codec
                mDisplayDropSize = kept.size
                mDisplayDropFps = kept.frameRate
            }
        }

        val codec = mDisplayDropCodec
        val video = getVideo()
        val player = getPlayer()

        if (codec == null || player == null || video == null || video.videoId == null || isEmbedPlayer()
            || video.videoId == mDisplaySizeVideoId || video.videoId == mFormatPickedVideoId
        ) {
            return
        }

        val playing = player.getVideoFormat()
        val displaySize = getDisplaySize()

        if (playing == null || displaySize <= 0 || Math.max(playing.width, playing.height) <= displaySize
            || codec != getCodecName(playing) || Math.min(playing.width, playing.height) != mDisplayDropSize
            || playing.frameRate < mDisplayDropFps - 1
        ) {
            return
        }

        val lower = lowerVideoFormat(displaySize) ?: return

        mDisplaySizeVideoId = video.videoId
        Log.d(TAG, String.format("%s dropped frames on the display before: %s instead", playing, lower))
        FormatAttempts.onSelected(FormatAttempts.REASON_DISPLAY_SIZE)
        PlayerCommands.onFormat(PlayerCommands.SOURCE_APP, FormatAttempts.REASON_DISPLAY_SIZE, lower, player.getPositionMs())
        player.setFormat(lower)
    }

    /**
     * Frames were dropped on the kind of the format playing (its codec, size and frame rate, see FrameDropCodecs) in another video
     * before, of this run or one before
     *
     * @param dropKinds the kind playing is added to it, with the videos it dropped on (see addFrameDropKind)
     */
    private fun isDroppingOnVideoAfterVideo(@Nullable format: FormatItem?, dropKinds: MutableList<String>): Boolean {
        val kind = getFrameDropKind(format, getCodecName(format))
        val video = getVideo()

        if (kind == null || video == null || video.videoId == null) {
            return false
        }

        val videos = FrameDropCodecs.add(getContext(), kind, video.videoId)
        addFrameDropKind(dropKinds, kind, "playing, dropped $videos")

        return videos >= FRAME_DROP_VIDEOS
    }

    /**
     * Of a video format with the codec, at the rate it's decoded at: e.g. "av1 1080p75" for 1080p50 at 1.5x (see FrameDropCodecs), null
     * when its codec or size isn't known
     */
    @Nullable
    private fun getFrameDropKind(@Nullable format: FormatItem?, @Nullable codec: String?): String? =
        getFrameDropKind(format, codec, getPlayer()?.getSpeed() ?: 1f)

    /**
     * @param speed the playback's: the player's own reads the speed before the last set till its playback thread takes it (see
     *              #onSpeedChanged)
     */
    @Nullable
    private fun getFrameDropKind(@Nullable format: FormatItem?, @Nullable codec: String?, speed: Float): String? {
        val size = if (format != null) Math.min(format.width, format.height) else -1

        return if (codec != null && size > 0) FrameDropCodecs.kindOf(codec, size, format!!.frameRate, speed) else null
    }

    /**
     * Faster than 1x, the codec playing dropped frames at the rate it's decoded at on FRAME_DROP_VIDEOS other videos (see
     * FrameDropCodecs): another one of the same size that hasn't, from the start, as onHealthFailure picks after the drops and an engine
     * restart. 0HCC641V: each 1080p50 video at 1.5x played AV1 for 13-20 s of drops (6-14 % of its frames) till the user picked AVC in
     * the menu, which dropped too; VP9 kept up at that rate (9 of 808 frames in its first 10 s). At 1x the same codecs dropped none
     * (27XPFNZC), so not at 1x. Once a video (see #mSpeedCodecVideoId): the user's pick after it stays. Not a card's preview.
     */
    private fun applySpeedCodec(speed: Float) {
        val video = getVideo()
        val player = getPlayer()

        if (player == null || video == null || video.videoId == null || isEmbedPlayer() || speed <= 1
            || video.videoId == mSpeedCodecVideoId
        ) {
            return
        }

        val playing = player.getVideoFormat()
        val kind = getFrameDropKind(playing, getCodecName(playing), speed)

        // On FRAME_DROP_VIDEOS videos, or on this one before: its own drops at the rate aren't another video's quirk. QERERR7C: a new
        // process re-opened A0pu-h9qjDc at 2x on AV1 1440p60 after the one before had lowered it three times for its drops, and it dropped
        // 45,214 frames.
        if (kind == null || FrameDropCodecs.count(getContext(), kind) < FRAME_DROP_VIDEOS
            && !FrameDropCodecs.hasVideo(getContext(), kind, video.videoId)
        ) {
            return
        }

        // Too many frames a second at the speed at any size (see #isRateBeyondAtSpeed): the biggest format whose rate keeps up, before
        // another codec at the same rate
        val keptRate = if (isRateFirst(playing)) findKeptRateFormat(playing, ArrayList()) else null

        if (keptRate != null && applyLowerFrameRateLimit(keptRate, ArrayList())) {
            mSpeedCodecVideoId = video.videoId
            Log.d(TAG, String.format("%s drops frames at %sx: %s instead", kind, speed, keptRate))
            FormatAttempts.onSelected(FormatAttempts.REASON_SPEED_QUALITY)
            PlayerCommands.onFormat(PlayerCommands.SOURCE_APP, FormatAttempts.REASON_SPEED_QUALITY, keptRate, player.getPositionMs())
            player.setFormat(keptRate)
            return
        }

        val other = findOtherVideoCodec(playing, speed, null)

        // Every other one of the size dropped frames at its rate too, or there's none: the next size down, for this video only. BQJTQQ6T:
        // at 1.6x AV1, AVC and VP9 1080p50 all dropped (VP9 130 of 807 frames in its first 10 s).
        if (other == null || FrameDropCodecs.hasDropped(getContext(), getFrameDropKind(other, getCodecName(other), speed))) {
            val lower = lowerVideoFormat(Integer.MAX_VALUE)

            if (lower != null) {
                mSpeedCodecVideoId = video.videoId
                Log.d(TAG, String.format("%s drops frames at %sx, as every codec of its size: %s instead", kind, speed, lower))
                FormatAttempts.onSelected(FormatAttempts.REASON_SPEED_QUALITY)
                PlayerCommands.onFormat(PlayerCommands.SOURCE_APP, FormatAttempts.REASON_SPEED_QUALITY, lower, player.getPositionMs())
                player.setFormat(lower)
            } else {
                // Nothing smaller the user's minimum allows: told what would keep up below it
                tellDropsAtMinimum(playing)
            }

            return
        }

        mSpeedCodecVideoId = video.videoId

        if (applyVideoCodecLimit(other)) {
            Log.d(TAG, String.format("%s drops frames at %sx: %s instead", kind, speed, getCodecName(other)))
            FormatAttempts.onSelected(FormatAttempts.REASON_SPEED_CODEC)
            PlayerCommands.onFormat(PlayerCommands.SOURCE_APP, FormatAttempts.REASON_SPEED_CODEC, other, player.getPositionMs())
            player.setFormat(other)
        }
    }

    /**
     * The size playing at a lower frame rate the video offers (e.g. 720p30 of a 720p60 video), for this video only: one that hasn't
     * dropped frames on the device at its rate (see FrameDropCodecs), of the codec playing first, else the list's first. A limit, as the
     * quality lowered is. H39TZ5YD #1 and EQ82C19S #2, #3 went from VP9 720p60 to AVC 720p30, not to the VP9 720p30 offered: so a VP9 720p
     * kind of 30 fps or less was in FrameDropCodecs (it counts the lower rates of a codec and size too, see FrameDropCodecs#count), most
     * likely a start's burst at a main thread's hold, which aren't counted anymore (see onHealthFailure). What blocked each option is
     * told now (see addFrameDropKind).
     *
     * @param dropKinds the kinds that blocked an option, and the one chosen, are added to it
     * @return the format, of the stream's list, null for none
     */
    @Nullable
    private fun applyLowerFrameRate(@Nullable playing: FormatItem?, dropKinds: MutableList<String>): FormatItem? {
        if (getPlayer() == null || playing == null || playing.frameRate <= 0) {
            return null
        }

        val videoFormats = getPlayer()!!.getVideoFormats()
        val size = Math.max(playing.width, playing.height)

        if (size <= 0) {
            return null
        }

        val speed = getPlayer()!!.getSpeed()
        val playingCodec = getCodecName(playing)
        val playingRate = Math.round(playing.frameRate)
        var lower: FormatItem? = null

        for (format in videoFormats) {
            val codec = getCodecName(format)

            if (codec == null || Math.max(format.width, format.height) != size || format.frameRate <= 0
                || Math.round(format.frameRate) >= playingRate
            ) {
                continue
            }

            val kind = getFrameDropKind(format, codec, speed)
            val dropped = FrameDropCodecs.count(getContext(), kind)

            if (dropped > 0) {
                // Told once: the list has a format of a kind for each of its bitrates
                if (!dropKinds.contains(kind.toString() + " dropped " + dropped)) {
                    addFrameDropKind(dropKinds, kind, "dropped $dropped")
                }

                continue
            }

            if (lower == null || codec == playingCodec && codec != getCodecName(lower)) {
                lower = format
            }
        }

        if (lower == null || !applyLowerFrameRateLimit(lower, dropKinds)) {
            return null
        }

        return lower
    }

    /**
     * The format, of a lower frame rate, as the video's limit (see #applyLowerFrameRate): kept through its reloads, as a lowered
     * quality is
     *
     * @param dropKinds the one chosen is added to it
     * @return false when no limit could be made of it
     */
    private fun applyLowerFrameRateLimit(lower: FormatItem, dropKinds: MutableList<String>): Boolean {
        val speed = getPlayer()?.getSpeed() ?: 1f
        val frameRate = Math.round(lower.frameRate)
        val limit = ExoFormatItem.fromVideoSpec(
            String.format(Locale.US, "%d,%d,%d,%s", lower.width, lower.height, frameRate, getCodecName(lower)), false
        ) ?: return false

        addFrameDropKind(dropKinds, getFrameDropKind(lower, getCodecName(lower), speed), "chosen")
        getPlayerData().setTempVideoFormat(limit)
        mVideoFallback = limit

        return true
    }

    /**
     * The format of another codec than the one playing, of the same size and frame rate (see #applyCodecDropsFix), the first of the list,
     * as it prefers, that hasn't dropped frames on the device at its size and the rate it's decoded at (see FrameDropCodecs), else the
     * list's first of them: null for none. Never one that has: S1AVSRBN went VP9 to AVC and back, both dropping at 720p60 (see
     * #applyLowerFrameRate). 0HCC641V #2: with AVC preferred over VP9, AV1's other codec at 1.5x was AVC, which dropped frames too; once it
     * had on two videos, AVC's was VP9.
     *
     * Not one of a lower frame rate: its drops aren't the ones of the rate the limit plays (see #applyVideoCodecLimit). S1AVSRBN: AVC 720p30
     * hadn't dropped, so VP9 720p60 went to AVC, which played 720p60 and dropped, and back. Nor of a higher one: twice the frames to decode
     * on a decoder that dropped. D5ZZKPFW #2: the user played VP9 720p30, set 1.5x, and the speed's swap (see #applySpeedCodec) went to
     * AVC 720p60, listed before AVC 720p30, which dropped 43 of 49 frames. A frame rate that isn't known (e.g. a live stream's) is any.
     *
     * @param speed the playback's, of the rates the drops are of (see FrameDropCodecs)
     * @param dropKinds the kinds that blocked an option are added to it, null for none (see addFrameDropKind)
     */
    @Nullable
    private fun findOtherVideoCodec(@Nullable playing: FormatItem?, speed: Float, @Nullable dropKinds: MutableList<String>?): FormatItem? {
        val codec = getCodecName(playing)

        if (getPlayer() == null || codec == null || playing == null) {
            return null
        }

        val videoFormats = getPlayer()!!.getVideoFormats()
        val size = Math.max(playing.width, playing.height)

        if (size <= 0) {
            return null
        }

        var other: FormatItem? = null
        val playingRate = Math.round(playing.frameRate)

        for (format in videoFormats) {
            val otherCodec = getCodecName(format)

            if (otherCodec == null || otherCodec == codec || Math.max(format.width, format.height) != size
                || playingRate > 0 && format.frameRate > 0 && Math.round(format.frameRate) != playingRate
            ) {
                continue
            }

            if (other == null) {
                other = format
            }

            val kind = getFrameDropKind(format, otherCodec, speed)
            val dropped = FrameDropCodecs.count(getContext(), kind)

            if (kind == null || dropped == 0) {
                other = format
                break
            }

            // Told once: the list has a format of a kind for each of its bitrates
            if (dropKinds != null && !dropKinds.contains(kind + " dropped " + dropped)) {
                addFrameDropKind(dropKinds, kind, "dropped $dropped")
            }
        }

        return other
    }

    /**
     * The video plays at most the format's size and frame rate, of its codec, for this video only: kept through its reloads (see
     * #reapplyDecoderErrorFallback). Its frame rate, not 60 fps: the codec's highest up to 60 fps played a frame rate the one left didn't
     * (D5ZZKPFW #2: VP9 720p30 at 1.5x went to AVC 720p60, see #findOtherVideoCodec). 60 when it isn't known.
     *
     * @return false when the limit couldn't be made
     */
    private fun applyVideoCodecLimit(other: FormatItem): Boolean {
        val frameRate = if (other.frameRate > 0) Math.round(other.frameRate) else 60
        val limit = ExoFormatItem.fromVideoSpec(
            String.format(Locale.US, "%d,%d,%d,%s", other.width, other.height, frameRate, getCodecName(other)), false
        ) ?: return false

        getPlayerData().setTempVideoFormat(limit)
        mVideoFallback = limit

        return true
    }

    /**
     * Of a long stall (see onLongBuffering): the video renderer wasn't ready, its decoder had taken input, and the audio one was ready
     * (or not told): the video decoder took what it was given and showed nothing
     */
    private fun isVideoDecoderStuck(failure: PlayerFailure): Boolean =
        failure.getDetail("videoRendererReady") == false
                && failure.getDetail("audioRendererReady") != false
                && getLongDetail(failure, "videoInputBuffers") > 0

    /**
     * This video was reloaded for its video decoder taking input and showing nothing (see runLongBufferingAction), not in a card's
     * preview
     */
    private fun isStuckDecoderAgain(): Boolean {
        val video = getVideo()

        return video != null && video.videoId != null && video.videoId == mStuckDecoderVideoId && !isEmbedPlayer()
    }

    /**
     * The video decoder took input and showed nothing again after the video's reload (see isStuckDecoderAgain), not tunneled: another
     * codec of the size and frame rate plays, for this video only (AX3FKJJ1 #1-#2: VP9 1080p30, avc1 1080p30 offered), even one that
     * dropped frames on the device (see FrameDropCodecs): its drops beat a picture that stands. Once for the video.
     *
     * @return whether its other codec plays, false for none
     */
    private fun applyStuckDecoderCodec(failure: PlayerFailure): Boolean {
        val player = getPlayer() ?: return false

        val other = findOtherVideoCodec(player.getVideoFormat(), player.getSpeed(), null) ?: return false

        if (!applyVideoCodecLimit(other)) {
            return false
        }

        mStuckDecoderVideoId = null
        failure.action("other_codec:" + getCodecName(other)).action("restart_engine")
        mVideoLoaderController?.restartEngine(failure.kind)

        return true
    }

    /**
     * The sound played silent from the start, for 15 s: AAC in the language of the track for this video, as for an audio decoder's
     * error, unless it's AAC already. The format is marked failed already (see ExoPlayerController#recordHealthFailure), and the
     * restart plays the video from here. Not for a track too small to carry a sound (RF6HBNNH #5 and #7: Opus at 3 and 4 kbps, which
     * is a video with no sound): its silence is the video's, and another format of it is as silent. Nor for a codec the device played with
     * sound lately (see SoundCodecs): its decoding and output work, the silence is the video's, e.g. a silent intro (CQHM6BGP #1: 2
     * minutes of it, reported at 15 s; it played AAC already, but on Opus, which had played 74 times there, it would have swapped to AAC
     * and restarted the engine for nothing). Not checking the sound again later instead: that intro was still silent at 30 s, and a
     * stream that's silent on the device would wait longer for its fix. The trade-off: a codec heard before whose stream of this video
     * alone is silent (none seen so far) stays silent.
     */
    private fun applySilentAudioFallback(failure: PlayerFailure) {
        val player = getPlayer() ?: return

        val audio = player.getAudioFormat()
        val format: Format? = audio?.track?.format

        if (format != null && PlaybackHealth.isSoundlessBitrate(format.bitrate)) {
            return
        }

        val heardAgoMs = SoundCodecs.getHeardAgoMs(getContext(), format?.sampleMimeType)

        if (heardAgoMs >= 0) {
            failure.detail("codecHeardAgoMs", heardAgoMs)
            return
        }

        val fallback = applyAudioFallback(format)

        // None: AAC is played already, or its format isn't known. Nothing else to go on with.
        if (fallback == null) {
            return
        }

        failure.action("audio_fallback:" + getFallbackName(fallback)).action("restart_engine")
        mVideoLoaderController?.restartEngine(failure.kind)
    }

    /**
     * A live stream's segments answer 404 on both tracks, and none came since, for a while (see LiveSegmentsGone): the stream ended,
     * or its URLs aren't served anymore. A reload asks for the same URLs, it takes the formats cached (FVNAAYZD: a stream that stopped
     * at 1:00:01 answered 404 for two minutes, through three stall reloads). Its formats are fetched again instead: of a stream still
     * live, they have new URLs; of one that ended, they aren't live anymore (see Video#sync(MediaItemFormatInfo)), it plays to its end,
     * and its metadata then says it ended (see SuggestionsController#onVideoLoaded); of one taken down, its reason shows. Not again for
     * the video within LIVE_REFETCH_MS.
     */
    override fun onLiveSegmentsGone(failure: PlayerFailure) {
        val video = getVideo()

        // Not over a fix already asked for (e.g. a stall's reload): its 404s come again after it, and are told again
        if (video == null || !video.isLive || mVideoLoaderController?.isFixPending() == true) {
            return
        }

        val nowMs = SystemClock.elapsedRealtime()

        if (Helpers.equals(video.videoId, mLiveRefetchVideoId) && nowMs - mLiveRefetchMs < LIVE_REFETCH_MS) {
            return
        }

        mLiveRefetchVideoId = video.videoId
        mLiveRefetchMs = nowMs

        failure.action("refetch_formats").action("reload_video")
        YouTubeServiceManager.instance().invalidateFormatCache()
        mVideoLoaderController?.reloadVideo(failure.kind)
    }

    /**
     * @return the failure is held as a live head stand's, or counted on the stand's first (see holdLiveHeadStand): not recorded now
     */
    private fun runLongBufferingAction(failure: PlayerFailure): Boolean {
        var isHeld = false
        // The fixes below go on: a live stream that goes on is reloaded as before
        checkLiveEnd(failure)

        if (isStreamEnded() || isAtVideoEnd(VIDEO_END_THRESHOLD_MS)) {
            failure.action("play_end")
            getMainController()?.onPlayEnd()
        } else if (isOfflineVideo() && isAttestationPending()) {
            // Past its grace period, the server withholds the media while the poToken's attestation is pending: stalled at 0:59,
            // the same client's reload froze there (51AQC7FS). The SABR stream tells it as a PoTokenError (see
            // applySabrPoTokenAction): this is a stall it didn't tell.
            applyAttestationWallSwitch(failure)
        } else if (isOfflineVideo() && isSubtitlesEnabled() && LoadsInFlight.isLoading(Connections.TRACK_SUBTITLE)) {
            // Long loading subtitles cause hangs: their file or chunk still loading holds the start (see Connections#LOAD_SUBTITLE). Only then, and
            // off for the video only: with any subtitles on, every stall turned them off in the settings for good, whatever it waited
            // for (MZX5291X #108-#109, 2M97DBJ5 x8: a video chunk that never opened, and the user's subtitles are off since).
            failure.action("disable_subtitles_for_video").action("reload_video")
            disableSubtitlesForVideo()
            tellSubtitlesOff(getVideo())
            mVideoLoaderController?.reloadVideo(failure.kind)
        } else if (isOfflineVideo() && LoadHolds.getHeldMs() >= LOAD_HELD_STALL_MS) {
            // The player holds its loading back, its buffer full, and waits all the same: what's buffered is past what a renderer has
            // to play. Not the connection, a wait doesn't help (96YV3AK4: 30-35 s buffered and nothing loaded for 20 s, a network wait
            // and a reload played 2 s more each time, six times), likely a tunneled decoder given all of it. It's given no more than
            // 2 s ahead now (see DebugInfoMediaCodecVideoRenderer#shouldFeedInput); should it happen anyway, the engine plays without
            // tunneling from now on.
            val isDecoderStuck = isVideoDecoderStuck(failure)

            if (VideoDecoderState.isTunneling()) {
                applyTunnelingOff(failure, true, TunnelingFallback.turnOff(getContext()))
            } else if (isDecoderStuck && isStuckDecoderAgain() && applyStuckDecoderCodec(failure)) {
                Log.d(TAG, "The video decoder took input and showed nothing again after a reload: its other codec")
            } else {
                // The video decoder took input and showed nothing (AX3FKJJ1 #1: 35 buffers, no frame in 20 s): reloaded once, then its
                // other codec (see applyStuckDecoderCodec)
                val video = getVideo()
                if (isDecoderStuck && video != null) {
                    mStuckDecoderVideoId = video.videoId
                }

                if (isDecoderStuck && !isEmbedPlayer()) {
                    // A reload keeps the decoders (see ExoPlayerController#resetPlayerState): only flushed, the stuck codec would play
                    // again. The engine's restart releases it, as a reload did before. Not a card's preview: its reload releases them
                    // (its player isn't in foreground mode), and it has no engine restart (see EmbedPlayerView).
                    failure.action("restart_engine")
                    mVideoLoaderController?.restartEngine(failure.kind)
                } else {
                    failure.action("reload_video")
                    mVideoLoaderController?.reloadVideo(failure.kind)
                }
            }
        } else if (isOfflineVideo() && !mBufferingDetector.isPlayable() && isFirstStuckLoad()) {
            // One track's first segment came and the other's request hangs: the name resolved and the client's formats load, so
            // neither the DNS nor the client is to blame. Reloaded once for the video, then the fixes below. Not when the connection is
            // far too slow for the format: its request crawls rather than hangs, and the reload loads the same way (RK5CCPXB #1: 4K60
            // at 1.1 Mbps of 26.5 Mbps, the reload's first video chunk still loading 14.7 s in, the user left at 37 s). A load that
            // stopped (see FormatAttempts#isLoadStopped) hangs, it doesn't crawl.
            if (FormatAttempts.isFarTooSlow() && !FormatAttempts.isLoadStopped() && lowerVideoQualityToThroughput()) {
                failure.action("lower_quality").action("restart_engine")
                mVideoLoaderController?.restartEngine(failure.kind)
            } else {
                failure.action("stuck_load_reload").action("reload_video")
                mVideoLoaderController?.reloadVideo(failure.kind)
            }
        } else if (isOfflineVideo() && !mBufferingDetector.isPlayable()) {
            // What the player's new connections say of their lookup: only OkHttp's are told, so another engine's hang has nothing to go
            // by
            val lookup = Connections.getLookup()
            failure.detail("lookup", lookup.name.lowercase(Locale.US))

            var delayMs = RETRY_MS
            // Its connections still in their lookup or connecting: no load error yet, the network all the same (QYZPW0FN #3: the
            // lookups hung 20 s, and the client was switched on a network that was down)
            val stuckConnection = Connections.getStuckConnection(STUCK_CONNECTION_MS)
            failure.detail("stuckConnection", stuckConnection)

            // One track's first segment came in this player and the other's never did (see VideoStarts#isOneTrackStuck): the
            // network is there, whatever its other connections did. V6Q9HA5D #3-#5, #7: the video loaded 2.2 MB at 100 Mbps each
            // time, the audio's init got nothing from its server, and the resets of the fallback host it was sent to next read as
            // an outage: four network waits (reloads after 0, 4, 8 and 16 s) in 2m33s, and no other client was ever asked.
            val isOneTrackLoaded = VideoStarts.isOneTrackStuck()
            failure.detail("oneTrackLoaded", if (isOneTrackLoaded) true else null)

            if (!isOneTrackLoaded && (lookup == Connections.Lookup.FAILING
                        || LoadErrors.hasConnectionErrorWithin(CONNECTION_ERROR_WINDOW_MS) || stuckConnection != null)
            ) {
                // A load's connection failed (it didn't connect, or no answer came): every client streams from the same servers,
                // another one wouldn't help (FARAJV5R #46, S4PGCB6X #10, #11, #15). Tried again later each time. Lookups that
                // fail are the connection's too, before a load has failed on them: a reload's were still going 9.7 s in, and
                // the stall after the next reload had no load error to go by while the network was down (QYZPW0FN #3: the
                // client was switched, and the videos opened half an hour later still came from it).
                failure.action("network_wait")
                undoStallClientSwitch(failure)
                waitForNetwork()
                tellServerUnreachable(failure, lookup)
                delayMs = mStallRetries.next(getVideo()?.videoId)
            } else if (Helpers.equals(getVideo()?.videoId, mNetworkWaitVideoId)
                && !Helpers.equals(getVideo()?.videoId, mOutageEndVideoId)
            ) {
                // The video waited for the network (network_wait) and hasn't played since: the lookups work again and its loads
                // still crawl, the outage's end, not a client that hangs. Reloaded once more with the same client. V5MZD2W1 #10:
                // after six network waits of one video, the stall as the network came back switched the client, and the next 27
                // starts, over 6 hours, went to TV_SAMSUNG.
                failure.action("outage_end_reload")
                mOutageEndVideoId = getVideo()?.videoId
                undoStallClientSwitch(failure)
            } else if (isTooSlowToKeepUp() && Helpers.equals(getVideo()?.videoId, mFormatPickedVideoId)) {
                // Its loads crawl, slower than the format plays (a load in flight counts, see FormatAttempts#isTooSlow): not a
                // client that hangs, another streams from the same line. The user picked the format in the player for this video,
                // so it isn't lowered: told why it doesn't play, and tried again later. KWF356ZZ #4-#6: the user put 4K back on a
                // 3 Mbps line, and three client switches went round TV, TV_SAMSUNG, VISIONOS and TV_DOWNGRADED at 4K.
                failure.action("too_slow_for_pick")
                tellTooSlowForPick()
                delayMs = mStallRetries.next(getVideo()?.videoId)
            } else if (isTooSlowToKeepUp() && lowerVideoQualityToThroughput()) {
                // Its loads crawl: the size the line keeps up with, for this video, rather than another client at the same size
                failure.action("lower_quality").action("restart_engine")
                mVideoLoaderController?.restartEngine(failure.kind)
                return false
            } else if (isTooSlowToKeepUp() && isBelowMinimumOffered()) {
                // Its loads crawl, and only sizes below the user's minimum are lower (see PlayerData#getMinVideoHeight): the line,
                // not a client that hangs. Told why it doesn't play, and tried again later, as a format the user picked is.
                failure.action("too_slow_for_minimum")
                tellTooSlowForMinimum()
                delayMs = mStallRetries.next(getVideo()?.videoId)
            } else if (lookup == Connections.Lookup.UNKNOWN && getNetworkErrorAgoMs() >= 0) {
                // Nothing tells of its connections (the default and Cronet engines tell nothing, see Connections#getLookup), and
                // the video's loads failed on their connection a short while ago: a hang of the network's, not the client's.
                // PEXG2QKG #10: on the default engine, 42 s after the video's network reload for a connect timeout, minutes after
                // five network waits, the stall moved it to VISIONOS, which stalled again 19 s later. The waits alone don't count:
                // a stall after an outage's end is the client's (see outage_end_reload).
                failure.action("network_wait")
                failure.detail("networkErrorAgoMs", getNetworkErrorAgoMs())
                undoStallClientSwitch(failure)
                waitForNetwork()
                delayMs = mStallRetries.next(getVideo()?.videoId)
            } else if (isOneTrackLoaded && Connections.hasConnectTimeout(STUCK_CONNECTION_MS)) {
                // One track loaded, and the player's connects time out (their TLS handshakes too): a network that lets them
                // through to some servers only, whichever client asks. V621CS34 #2, KZT4NKF7 #14-#17: TLS to googlevideo timed out,
                // the stall moved the video to another client, and the DASH clients after it failed worse (HTTP 403 on both
                // tracks, the redirector refused). Waited for, reloaded on new connections, the user told which server.
                failure.action("network_wait")
                failure.detail("connectTimedOut", true)
                undoStallClientSwitch(failure)
                waitForNetwork()
                tellServerUnreachable(failure, lookup)
                delayMs = mStallRetries.next(getVideo()?.videoId)
            } else {
                // Also, some clients like ANDROID_REEL may just hang at start. The next client for this video only, as a SABR
                // refusal's (see applySabrProtocolErrorAction): N888ND4C #4 switched the whole run off TV's SABR for a start that
                // hung on a slow network, and the next 12 starts went to TV_SAMSUNG, whose DASH refused two of them (#9-#15). The
                // next client for all of them, as before, with no other one to pick (e.g. the order has one client).
                MessageHelpers.showLongMessage(getContext(), "Fixing stalled client...")
                val picked = mVideoLoaderController?.pickNextClientForVideo()

                if (picked != null) {
                    failure.action("client_for_video:$picked")
                } else {
                    failure.action("switch_next_client_now")
                    YouTubeServiceManager.instance().switchNextClientNow()
                    mStallSwitchVideoId = getVideo()?.videoId
                }
            }

            failure.action(delayed("reload_video", delayMs))
            mVideoLoaderController?.reloadVideo(delayMs.toInt(), failure.kind)
        } else if (isOfflineVideo() && isRepeatedStall()) {
            // A reload didn't help. Its loads failed on their connection (they didn't connect, or no answer came), or they came faster
            // than the format plays: the connection stops answering, it isn't too slow for the format, and a lower one stalls the same
            // way (KKSJMSQX #2: neither track loaded for 20 s at 30.7 Mbps of a 20.3 Mbps format; 1440p was lowered for the video, and
            // the read timed out again at 1080p, #4). Tried again later each time instead. So are loads that stopped (see
            // FormatAttempts#isLoadStopped): no byte for seconds isn't a connection too slow for the format (6BX0H5B1 #7: no segment
            // for 18 s, and the same 4K's reload played 12m55s at 27 Mbps).
            val hasConnectionError = LoadErrors.hasConnectionErrorWithin(CONNECTION_ERROR_WINDOW_MS)
            failure.detail("loadConnectionError", hasConnectionError)
            val stuckConnection = Connections.getStuckConnection(STUCK_CONNECTION_MS)
            failure.detail("stuckConnection", stuckConnection)
            // Whether the loads stopped is a stall's detail already (see FormatAttempts#addStallDetails)
            val isLoadStopped = FormatAttempts.isLoadStopped()

            if (hasConnectionError || stuckConnection != null || isLoadStopped || FormatAttempts.isFastEnough()) {
                failure.action("network_wait")
                undoStallClientSwitch(failure)
                waitForNetwork()
                tellServerUnreachable(failure, Connections.getLookup())
                reloadLater(failure, mStallRetries.next(getVideo()?.videoId))
            } else if (isFormatPickedForVideo()) {
                // The user picked the format in the player for this video: not lowered, told why, as a start too slow for it is
                failure.action("too_slow_for_pick").action("reload_video")
                tellTooSlowForPick()
                mVideoLoaderController?.reloadVideo(failure.kind)
            } else if (lowerVideoQualityToThroughput()) {
                // The connection can't keep up with this format right now. For this video only.
                failure.action("lower_quality").action("restart_engine")
                mVideoLoaderController?.restartEngine(failure.kind)
            } else {
                failure.action("reload_video")
                mVideoLoaderController?.reloadVideo(failure.kind)
            }
        } else if (isOfflineVideo() && isConnectionTooSlow(failure) && isCrawlAfterFastPlay()) {
            // The first stall, and one load crawls after a long play on fast ones (see FormatAttempts#isFastOverLongPlay): the
            // connection's, reloaded on new requests. P7RH14PQ #1: 13m28s at 43.6 Mbps of an 18.6 Mbps 4K, then one load at 240 kbps,
            // lowered to 360p; the user put 4K back and it played at 17 Mbps. Lowered below if it crawls again.
            failure.action("crawl_reload").action("reload_video")
            mVideoLoaderController?.reloadVideo(0, failure.kind)
        } else if (isOfflineVideo() && isFormatPickedForVideo() && isConnectionTooSlow(failure)) {
            // The user picked the format in the player for this video: not lowered, told why, reloaded, as a start too slow for it is.
            // APEQH09X #15: the user put 1080p60 back after a lowering to 360p, and this stall lowered it again 15 s later; put back
            // again, it played 42 min at 14.1 Mbps.
            failure.action("too_slow_for_pick").action("reload_video")
            tellTooSlowForPick()
            mVideoLoaderController?.reloadVideo(failure.kind)
        } else if (isOfflineVideo() && isConnectionTooSlow(failure) && lowerVideoQualityToThroughput()) {
            // The first stall, and its loads came slower than the format plays: a reload loads the same format as slowly (7QAT714C
            // #1: 4K at 9.9 Mbps of a 15.3 Mbps format, its reload didn't play in 5 s and the user left; #3: 4K at 15.4 of 26.0, the
            // reload stalled again, and two lowerings later it played at 1080p, three minutes on). For this video only.
            failure.action("lower_quality").action("restart_engine")
            mVideoLoaderController?.restartEngine(failure.kind)
        } else if (isLiveHeadFarBehind(getBufferingMs()) && !isLiveEndSeekSpent()) {
            // The server's "head" is far behind the end of the window: waited there, it stood 18 min (SQYN4WQX #1-#3, reloaded to the
            // same place twice first). Sent to the end of the window instead (see applyLiveEndSeek).
            applyLiveEndSeek(failure)
        } else if (isLiveHeadStill()) {
            // The live stream's head stands still: its server answers the next segment isn't there yet, and goes on so. A reload seeks to
            // where the head would be by now and waits the same, from a black screen (GWS5HG2H #1-#3: 10 min at the head of a 24 h
            // stream, then a reload every 21 s, each with only the server's 5 s waits for the head, till the user left a minute later).
            // Waited in place: the picture stays, the player asks for the head as the server says (see DefaultSabrChunkSource), and
            // plays once it moves. Checked again a stall later (the detector is reset before this), the user told once, and one record
            // for the stand (see holdLiveHeadStand).
            failure.action("live_head_wait")
            val video = getVideo()

            if (video != null && !Helpers.equals(video.videoId, mLiveHeadWaitVideoId)) {
                mLiveHeadWaitVideoId = video.videoId
                MessageHelpers.showLongMessage(getContext(), R.string.msg_live_head_wait)
            }

            mBufferingDetector.onStartBuffering()
            isHeld = holdLiveHeadStand(failure)
        } else {
            // SABR may hang if the server issues a high backoffTime
            failure.action("reload_video")
            mVideoLoaderController?.reloadVideo(failure.kind)
        }

        return isHeld
    }

    /**
     * A live stream's stall at its head: its server told the player's requests in the last LIVE_HEAD_WAIT_WINDOW_MS that the next
     * segment isn't there yet, none of its loads failed on its connection, and it stood near the end of its window (see
     * LIVE_HEAD_NEAR_MS), or how near isn't known (see runLongBufferingAction). Far from it too once the seek to its end was spent
     * (see isLiveEndSeekSpent): the gap is the stream's own, and a reload would put it back there every stall.
     */
    private fun isLiveHeadStill(): Boolean {
        if (!isLiveHeadWaiting()) {
            return false
        }

        val gapMs = getLiveStandGapMs(getBufferingMs())

        return gapMs < 0 || gapMs <= LIVE_HEAD_NEAR_MS || isLiveEndSeekSpent()
    }

    /**
     * A live stream stands at a "head" its server tells (see isLiveHeadWaiting) farther than LIVE_HEAD_NEAR_MS behind the end of its
     * window, when it began to stand
     *
     * @param stoodMs how long its position has stood, -1 when not known: then it isn't
     */
    private fun isLiveHeadFarBehind(stoodMs: Long): Boolean =
        stoodMs >= 0 && isLiveHeadWaiting() && getLiveStandGapMs(stoodMs) > LIVE_HEAD_NEAR_MS

    /**
     * A live stream's server told the player's requests in the last LIVE_HEAD_WAIT_WINDOW_MS that the next segment isn't there yet, and
     * none of its loads failed on its connection
     */
    private fun isLiveHeadWaiting(): Boolean {
        val player = getPlayer() ?: return false
        val video = getVideo() ?: return false

        return video.isLive && !video.isLiveEnd
                && LiveHeadWaits.countWithin(LIVE_HEAD_WAIT_WINDOW_MS) > 0
                && !LoadErrors.hasConnectionErrorWithin(CONNECTION_ERROR_WINDOW_MS)
                && Connections.getStuckConnection(STUCK_CONNECTION_MS) == null
    }

    /**
     * How far behind the end of its window a live stream was when its position began to stand: the window's end runs on with the clock
     * while the position stands (T9ZRj_81DDk #122-#125: at 5:32.7 for 100 s while the end ran from 6:09 to 7:49), so a stand at the head
     * reads 35-40 s behind 20 s in (6BX0H5B1 #140: 37 s). -1 when not known.
     *
     * @param stoodMs how long the position has stood, -1 when not known
     */
    private fun getLiveStandGapMs(stoodMs: Long): Long {
        if (stoodMs < 0) {
            return -1
        }

        val player = getPlayer() ?: return -1

        val durationMs = player.getDurationMs()
        val positionMs = player.getPositionMs()

        if (durationMs <= 0 || positionMs < 0) {
            return -1
        }

        return Math.max(0, durationMs - positionMs - stoodMs)
    }

    /**
     * How long the player has buffered since it last began to (see onBuffering), -1 when it isn't buffering, or when it began isn't known
     */
    private fun getBufferingMs(): Long = if (mBufferingSinceMs >= 0) SystemClock.elapsedRealtime() - mBufferingSinceMs else -1

    /**
     * Of a failure's detail, e.g. frozenMs: -1 when it has none
     */
    private fun getLongDetail(failure: PlayerFailure, name: String): Long {
        val value = failure.getDetail(name)

        return if (value is Number) value.toLong() else -1
    }

    /**
     * A live stream stands at a "head" its server tells far behind the end of its window (see isLiveHeadFarBehind): sent to the end of the
     * window, where a stream still live has its media, and one that ended stands near its end, where its end is checked (see
     * checkLiveEnd). Sent there again within LIVE_REFETCH_MS, its formats are fetched again and it's reloaded, as segments that are gone
     * (see onLiveSegmentsGone); fetched again lately too, only reloaded.
     */
    private fun applyLiveEndSeek(failure: PlayerFailure) {
        val video = getVideo() ?: return
        val player = getPlayer() ?: return

        val nowMs = SystemClock.elapsedRealtime()
        val isSought = Helpers.equals(video.videoId, mLiveEndSeekVideoId) && nowMs - mLiveEndSeekMs < LIVE_REFETCH_MS

        if (!isSought) {
            mLiveEndSeekVideoId = video.videoId
            mLiveEndSeekMs = nowMs
            val endMs = player.getDurationMs() - LiveEdge.getBufferMs(getPlayerTweaksData().isBufferOnStreamsDisabled)
            failure.action("seek_live_end")
            player.setPositionMs(Math.max(0L, endMs))
            return
        }

        val isRefetched = Helpers.equals(video.videoId, mLiveRefetchVideoId) && nowMs - mLiveRefetchMs < LIVE_REFETCH_MS

        if (!isRefetched) {
            mLiveRefetchVideoId = video.videoId
            mLiveRefetchMs = nowMs
            failure.action("refetch_formats")
            YouTubeServiceManager.instance().invalidateFormatCache()
        }

        // Sought and reloaded: standing far behind after this, the gap is the stream's own (e.g. a head behind the clock's end, or a
        // reload put back where it stood), and a seek, a refetch and a reload every stall would go round as GWS5HG2H's reloads did
        mLiveEndSeekSpentVideoId = video.videoId
        failure.action("reload_video")
        mVideoLoaderController?.reloadVideo(failure.kind)
    }

    /**
     * The live stream went through a seek to its end and a reload for a head far behind (see applyLiveEndSeek): it waits in place now
     */
    private fun isLiveEndSeekSpent(): Boolean {
        val video = getVideo()

        return video != null && video.videoId != null && video.videoId == mLiveEndSeekSpentVideoId
    }

    /**
     * The first stall of a live head stand is held, not recorded, and the checks a stall later that find it standing still are counted
     * on it: the re-armed detector wrote a live_head_wait stall every 20 s, 6 records in 100 s for T9ZRj_81DDk #122-#125, and a 17 min
     * stand as kdzde6WEifE's would have written about 50. It's recorded when the stand ends (see endLiveHeadStand), at the time it was
     * told.
     *
     * @return it's held, or counted on the stand's first: not recorded now
     */
    private fun holdLiveHeadStand(failure: PlayerFailure): Boolean {
        val video = getVideo() ?: return false
        val videoId = video.videoId ?: return false

        if (mLiveHeadStand != null && videoId == mLiveHeadStandVideoId) {
            mLiveHeadStandRepeats++
            return true
        }

        endLiveHeadStand("other_video")
        mLiveHeadStand = failure.at(System.currentTimeMillis())
        mLiveHeadStandVideoId = videoId
        mLiveHeadStandMs = SystemClock.elapsedRealtime()
        mLiveHeadStandRepeats = 0

        return true
    }

    /**
     * The live head stand held (see holdLiveHeadStand) is over: recorded, with how many checks found it standing after it
     * (headStandRepeats), how long it stood since it was told (headStandMs), and how it ended (headStandEnd, e.g. "played")
     */
    private fun endLiveHeadStand(how: String) {
        val stand = mLiveHeadStand

        if (stand == null) {
            return
        }

        mLiveHeadStand = null
        mLiveHeadStandVideoId = null
        stand.detail("headStandRepeats", mLiveHeadStandRepeats)
            .detail("headStandMs", SystemClock.elapsedRealtime() - mLiveHeadStandMs)
            .detail("headStandEnd", how)
        stand.record()
    }

    override fun onBuffering() {
        mBufferingDetector.onStartBuffering()
        FormatAttempts.onBuffering()
        Plays.onPlaying(false, getPositionMs())
        startBufferingChecks()

        // At the video's end: its stall is the end, called sooner (see checkEndStall)
        if (isOfflineVideo() && isAtVideoEnd(VIDEO_END_THRESHOLD_MS)) {
            Utils.removeCallbacks(mCheckEndStall)
            Utils.postDelayed(mCheckEndStall, END_STALL_MS)
            return
        }

        applyStallStartCrawlReload()
    }

    /**
     * A stall begins while the video's loads crawl on a line that proved fast (see FormatAttempts#isCrawlOnFastLine): reloaded on new
     * requests now, as the stall's fixes would later (see #isCrawlAfterFastPlay), not after a stalls report's 5 s or a long buffering's
     * 20 s. KQTV8EAX #2: 4K60 at 48 Mbps for 3m32s, then responses at 5.5 Mbps, 1.85 Mbps and 280 kbps; the stall lasted 6.1 s, its fix
     * lowered the video to 720p in the player, whose load crawled at 185 kbps for 20 s more, and the reload after that played at once, on
     * other servers. #1: a 4K stalled 8.9 s at 1:30 after cuts at 5.3 and 1.9 Mbps on a line that had come at 36.4 Mbps.
     * Recorded as a stall, as it begins. Not a card's preview's, nor a start's or a seek's buffering (see FormatAttempts#isStalling).
     */
    private fun applyStallStartCrawlReload() {
        val player = getPlayer()
        val video = getVideo()

        if (player == null || video == null || !isOfflineVideo() || isEmbedPlayer() || !mBufferingDetector.isPlayable()
            || mVideoLoaderController?.isFixPending() == true || !FormatAttempts.isStalling() || !isCrawlReloadAllowed(video)
            || !FormatAttempts.isCrawlOnFastLine()
        ) {
            return
        }

        val failure = newFailure(PlayerFailure.KIND_STALL)
        val positionMs = player.getPositionMs()
        val bufferedPositionMs = player.getBufferedPositionMs()
        FormatAttempts.addStallDetails(failure, positionMs)
        failure.detail("bufferedMs", if (bufferedPositionMs >= 0) bufferedPositionMs - positionMs else null)
        failure.detail("atStallStart", true)
        onCrawlReload(video)
        failure.action("crawl_reload").action("reload_video")
        mVideoLoaderController?.reloadVideo(0, failure.kind)
        failure.record()
    }

    /**
     * It still buffers at the video's end END_STALL_MS after it began: the stream's end, its video track done short of the duration it
     * told, ended now rather than at the long stall's 20 s (see onLongBuffering, runLongBufferingAction's play_end). Z7MEBTAK #1: stalled
     * 0.2 s before the end, its video renderer never ready, the audio's ready and the loads done; the user sat 20 s on the last frame.
     */
    private fun checkEndStall() {
        val player = getPlayer() ?: return

        if (!player.getPlayWhenReady() || player.isPlaying() || mBufferingSinceMs < 0
            || !isOfflineVideo() || !isAtVideoEnd(VIDEO_END_THRESHOLD_MS) || mVideoLoaderController?.isFixPending() == true
        ) {
            return
        }

        mBufferingDetector.reset()
        onLongBuffering()
    }

    /**
     * It buffers: its position stands from now (see getLiveStandGapMs), told again while it buffers it's the same stand. A live stream's
     * end is checked as it buffers, not only once its stall is called 20 s on (see checkLiveHeadEnd).
     */
    private fun startBufferingChecks() {
        if (mBufferingSinceMs < 0) {
            mBufferingSinceMs = SystemClock.elapsedRealtime()
            Utils.removeCallbacks(mCheckHeldLoad)
            Utils.postDelayed(mCheckHeldLoad, HELD_LOAD_CHECK_MS)
        }

        val video = getVideo()

        if (video != null && video.isLive && !video.isLiveEnd) {
            Utils.removeCallbacks(mCheckLiveHeadEnd)
            Utils.postDelayed(mCheckLiveHeadEnd, LIVE_HEAD_END_CHECK_MS)
        }
    }

    /**
     * It doesn't buffer anymore, or its position moved (e.g. it played, a seek, another video): what's timed of the buffering stops
     */
    private fun stopBufferingChecks() {
        mBufferingSinceMs = -1
        Utils.removeCallbacks(mCheckLiveHeadEnd, mCheckEndStall, mCheckHeldLoad)
    }

    /**
     * A start that never played still buffers, the player holds its loading back with its buffer full (see LoadHolds), and its video
     * decoder was given input and shows nothing while the audio's is ready (see isVideoDecoderStuck): the long stall's fix now (see
     * runLongBufferingAction), not at its 20 s. Nothing it waits for comes later. D5K48RVN #2: an Allwinner VP9 decoder took 875
     * buffers and showed no frame, the loading held from 6.0 s with 35 s buffered; the engine's restart at 20 s played 0.9 s later.
     * Asked again while it buffers: the hold may begin later.
     */
    private fun checkHeldLoad() {
        val player = getPlayer() ?: return

        if (!player.getPlayWhenReady() || player.isPlaying() || mBufferingSinceMs < 0
            || !isOfflineVideo() || mBufferingDetector.isPlayable() || mVideoLoaderController?.isFixPending() == true
        ) {
            return
        }

        var isDecoderStuck = false

        // The decoder's state is read only once the loading is held: the failure it's read into reads the settings and the engine in
        // use as it's made, on the main thread, and this runs every HELD_LOAD_RECHECK_MS of a start that buffers
        if (LoadHolds.getHeldMs() >= LOAD_HELD_STALL_MS) {
            val probe = newFailure(PlayerFailure.KIND_STALL)
            VideoDecoderState.addDetails(probe)
            RendererWaits.addDetails(probe)
            isDecoderStuck = isVideoDecoderStuck(probe)
        }

        if (!isDecoderStuck) {
            Utils.postDelayed(mCheckHeldLoad, HELD_LOAD_RECHECK_MS)
            return
        }

        mBufferingDetector.reset()
        onLongBuffering()
    }

    /**
     * A live stream buffers near the end of its timeline, and its server tells of waits for the head (see LiveHeadWaits): it may have
     * ended, and its metadata is read at once (see checkLiveEnd). Each of RFH1606Q's 9 ends froze the picture 20 s first, till the
     * stall was called (#92, #94, #106, #109: on #109 the play ended 0.9 s after the check). Asked again while it buffers till its server
     * tells a wait: a stream that buffers far from its end isn't checked (see checkLiveEnd), nor one checked within LIVE_END_CHECK_MS.
     */
    private fun checkLiveHeadEnd() {
        val video = getVideo()
        val player = getPlayer()

        if (player == null || video == null || !video.isLive || video.isLiveEnd || player.isPlaying()
            || !player.getPlayWhenReady() || mVideoLoaderController?.isFixPending() == true
        ) {
            return
        }

        if (LiveHeadWaits.countWithin(LIVE_HEAD_WAIT_WINDOW_MS) > 0) {
            if (applyBehindHeadRefetch()) {
                return
            }

            checkLiveEnd(null)
            return
        }

        Utils.postDelayed(mCheckLiveHeadEnd, LIVE_HEAD_END_CHECK_MS)
    }

    /**
     * Its server waits "for the head" while the position is LIVE_BEHIND_HEAD_MS or more behind the end of its window, where the segments
     * exist: not the head's wait, but a stream that ended (or whose session did) answered with empty segments. Its formats are fetched
     * again, as when its segments are gone (see onLiveSegmentsGone): an ended stream's are a video's. KZQW70NM: a DVR resume 32 min
     * behind the end got 0 KB first chunks, then six "live head" waits, and the user left at 16.8 s, before any stall was called.
     *
     * @return whether its formats are fetched again
     */
    private fun applyBehindHeadRefetch(): Boolean {
        val video = getVideo() ?: return false
        val player = getPlayer() ?: return false

        if (!video.isLive || video.isLiveEnd) {
            return false
        }

        val durationMs = player.getDurationMs()
        val positionMs = player.getPositionMs()
        val nowMs = SystemClock.elapsedRealtime()
        val isRefetchedLately = Helpers.equals(video.videoId, mLiveRefetchVideoId) && nowMs - mLiveRefetchMs < LIVE_REFETCH_MS

        if (durationMs <= 0 || positionMs < 0 || durationMs - positionMs < LIVE_BEHIND_HEAD_MS || isRefetchedLately) {
            return false
        }

        mLiveRefetchVideoId = video.videoId
        mLiveRefetchMs = nowMs
        val failure = newFailure(PlayerFailure.KIND_STALL)
        failure.detail("behindLiveEndMs", durationMs - positionMs)
        failure.detail("liveHeadWaits", LiveHeadWaits.countWithin(LIVE_HEAD_WAIT_WINDOW_MS))
        failure.action("behind_head_refetch").action("refetch_formats").action("reload_video")
        YouTubeServiceManager.instance().invalidateFormatCache()
        mVideoLoaderController?.reloadVideo(failure.kind)
        failure.record()

        return true
    }

    override fun onSeekEnd() {
        // Not a start's that hasn't played yet: its loading is timed from where it began (see BufferingDetector#onStartBuffering), the
        // resume's seek and its keyframe's are part of it
        if (!mBufferingDetector.isStartBuffering()) {
            mBufferingDetector.reset()
        } else if (FormatAttempts.isVideoRendered()) {
            // It showed a frame, and seeks to its keyframe: some time is left for it (see BufferingDetector#AFTER_FIRST_FRAME_MS)
            mBufferingDetector.onStartSeekAfterFrame()
        }
        // At another position: a stand there is another one
        stopBufferingChecks()
        endLiveHeadStand("seek")
        // Needed to detect additional buffering (e.g. hanged clients).
        // Don't worry this event will be canceled by subsequent onPlay() or onPause() if everything is ok.
        // Only when it plays: paused where it never gets ready (e.g. past the media), neither comes, and the "stall" reloaded the
        // video from 0:00. Played from there, its buffering is checked (see onBuffering()). Not when it plays already: the seek ended
        // ready, no play is told after it, and nothing would stop the timer (ZEWM787N #3: a rewind to 0:00 "stalled" 20 s later).
        val player = getPlayer()
        if (player != null && player.getPlayWhenReady() && !player.isPlaying()) {
            mBufferingDetector.onStartBuffering()
            startBufferingChecks()
        }

        // The jump isn't the audio playing: measured from here
        if (player != null) {
            mPlayStartPositionMs = player.getPositionMs()
        }

        FormatAttempts.onSeek()
    }

    override fun onSeekPositionChanged(positionMs: Long) {
        // Its buffering isn't a stall
        FormatAttempts.onSeek()
    }

    override fun onPlay() {
        val nowMs = SystemClock.elapsedRealtime()
        val pausedMs = if (mPausedSinceMs >= 0) nowMs - mPausedSinceMs else -1L

        if (pausedMs >= LONG_PAUSE_MS) {
            mLongPauseEndMs = nowMs
            mPausedSinceMs = -1
            restartDecoderAfterPause()
        }

        if (pausedMs >= PAUSE_LOADS_CHECK_MS) {
            mPlayAfterPauseMs = nowMs
            mPauseLengthMs = pausedMs
            mPlayAfterPauseVideoId = getVideo()?.videoId
            Utils.removeCallbacks(mCheckLoadsAfterPause)
            Utils.postDelayed(mCheckLoadsAfterPause, LOADS_AFTER_PAUSE_CHECK_MS)
        }

        mPausedSinceMs = -1
        mNetworkWaitVideoId = null
        releaseStopTitle()
        mBufferingDetector.onStopBuffering()
        stopBufferingChecks()
        endLiveHeadStand("played")
        // It plays: no network to wait for, and no reload at the end of the wait (see reloadLater)
        stopNetworkWait()

        if (mVideoLoaderController?.cancelWaitReload() == true) {
            Log.d(TAG, "Plays again: the reload at the end of the wait is dropped")
        }
        // A source failure after this tells the loads that failed since (see addSourceErrorDetails)
        LoadErrors.onPlay()
        mSabrErrorFixAttempts = 0
        mStallRetries.reset()
        // A video played after it
        mStuckLoadVideoId = null
        // Of the player that plays: another (e.g. a card's preview) may have played at its own speed since
        getPlayer()?.let { PlaybackSpeed.onChanged(it.getSpeed()) }

        FormatAttempts.onPlaying(true)
        Plays.onPlaying(true, getPositionMs())
        val video = getVideo()
        val videoId = video?.videoId
        val client = mVideoLoaderController?.getFormatClient()

        // A tunneled freeze the user paused (see onHealthFailure): played again, the player is made without tunneling
        val tunnelingRestartVideoId = mTunnelingRestartVideoId
        if (tunnelingRestartVideoId != null) {
            val isSameVideo = tunnelingRestartVideoId == videoId
            mTunnelingRestartVideoId = null

            if (isSameVideo && VideoDecoderState.isTunneling()) {
                mVideoLoaderController?.restartEngine(PlaybackHealth.KIND_VIDEO_FROZEN)
            }
        }

        // Played again after a pause or a seek: from when it first played since the refusal
        if (!Helpers.equals(videoId, mSabrPlayedVideoId) || !Helpers.equals(client, mSabrPlayedClient)) {
            mSabrPlayedVideoId = videoId
            mSabrPlayedClient = client
            mSabrPlayedMs = SystemClock.elapsedRealtime()
        }

        if (client != null) {
            mPlayedVideoId = videoId
            mPlayedClient = client
            mPlayedMs = SystemClock.elapsedRealtime()
        }

        val player = getPlayer()
        if (player != null) {
            mPlayStartPositionMs = player.getPositionMs()
            mSoundBuffersAtPlay = SilenceDetector.getSoundBuffers()
            Utils.removeCallbacks(mCheckAudioPlayed)
            Utils.postDelayed(mCheckAudioPlayed, AUDIO_PLAYED_CHECK_MS)
        }
    }

    /**
     * It ended by itself: the end's stall check is over (see checkEndStall), else it would end it again
     */
    override fun onPlayEnd() {
        Utils.removeCallbacks(mCheckEndStall)
    }

    override fun onPause() {
        mPausedSinceMs = SystemClock.elapsedRealtime()
        mBufferingDetector.onStopBuffering()
        stopBufferingChecks()
        Utils.removeCallbacks(mCheckLoadsAfterPause)
        endLiveHeadStand("paused")
        Utils.removeCallbacks(mCheckAudioPlayed)
        FormatAttempts.onPaused()
        Plays.onPlaying(false, getPositionMs())
    }

    /**
     * The formats reached the player: a fetch that fails after this is another time's
     */
    override fun onSourceChanged(item: Video?) {
        mFetchRetries.reset()
        mSourceChangedMs = SystemClock.elapsedRealtime()
    }

    override fun onNewVideo(item: Video?) {
        mBufferingDetector.start()
        stopBufferingChecks()
        Utils.removeCallbacks(mCheckLoadsAfterPause)
        // Before the formats tried are another video's: the stand's record has the ones it stood with
        endLiveHeadStand(if (item != null && Helpers.equals(item.videoId, mLiveHeadStandVideoId)) "reload" else "other_video")
        // The format left is of the video before
        mTrackedVideoFormat = null
        FormatAttempts.onNewVideo(getContext(), item?.videoId)
        PlayerCommands.onNewVideo(item?.videoId)
        Plays.onNewVideo(item?.videoId)
        // OkHttp was for the video it was asked for: the chosen engine again for another one
        NetworkEngineFallback.onNewVideo(item?.videoId)

        val videoId = item?.videoId
        if (videoId != null && videoId == mDecoderErrorVideoId) {
            // The same video reloaded (e.g. on a SABR error). The reload cleared the temp formats, the fallback still applies.
            reapplyDecoderErrorFallback()
        } else {
            mDecoderErrorVideoId = videoId
            restoreStallClientSwitch(item)
            releaseStopTitle()
            mPausedSinceMs = -1
            mLongPauseEndMs = -1
            mOutageEndVideoId = null
            mNetworkWaitVideoId = null
            mDecoderErrorCount = 0
            mAudioInitErrorCount = 0
            mVideoFallback = null
            mAudioFallback = null
            mSpeedCodecVideoId = null
            mStuckDecoderVideoId = null
            mLiveEndSeekSpentVideoId = null
            mSabrRefusedVideoId = null
            mSabrRefusedClients.clear()
            mPickDropVideoId = null
            mSessionReloadVideoId = null
            mDecoderMemoryVideoId = null
            mDecoderAvcVideoId = null
            mCrawlReloadVideoId = null
            // After its fallbacks are cleared: the line's cap is the video's starting limit
            applyLineCap(item)
        }
    }

    /**
     * The user picked a video format in the quality menu (see HQDialogController): the error fixer's video fallback for this video (a
     * codec, frame rate or quality limit, or a decoder error's) is dropped, and its decoder errors are counted anew, so the next reload of
     * the video plays the user's pick. EQ82C19S: the user picked VP9 720p25 (0 drops), and #20's reload put back #5's other_codec limit
     * (see reapplyDecoderErrorFallback), which won over the pick (see VideoStateController#restoreVideoFormat): AVC 720p50, 135 frames
     * dropped in 15 min.
     */
    fun onVideoFormatPicked() {
        // The user's pick: the next videos start at what's asked for again, and no raise goes over it
        clearLineCap()
        mRaiseTo = null
        mDisplayDropCodec = null
        val picked = getVideo()
        mFormatPickedVideoId = picked?.videoId
        mVideoFallback = null
        mDecoderErrorCount = 0
        // Nor swapped for the playback speed when its tracks are told again (e.g. the reload's, see applySpeedCodec): the user's pick
        // stays, as it does after the speed's own swap
        val video = getVideo()
        mSpeedCodecVideoId = if (video != null) video.videoId else mSpeedCodecVideoId
    }

    override fun onFinish() {
        releaseStopTitle()
        mBufferingDetector.reset()
        stopBufferingChecks()
        // Before the formats tried are ended: the stand's record has the ones it stood with
        endLiveHeadStand("closed")
        stopNetworkWait()
        RxHelper.disposeActions(mLiveEndMetadataAction)
        // Opened again, the same live stream is another viewing: its end may be sought again, first (see applyLiveEndSeek)
        mLiveEndSeekVideoId = null
        mLiveEndSeekSpentVideoId = null
        Utils.removeCallbacks(mCheckAudioPlayed)
        FormatAttempts.end(getContext())
        Plays.onFinish(getPositionMs())
    }

    /**
     * The diagnostics kept in memory are written: in the background the app may be killed
     */
    override fun onViewPaused() {
        endLiveHeadStand("background")
        flushDiagnostics()
        Plays.onViewPaused(getPositionMs())
    }

    override fun onViewResumed() {
        Plays.onViewResumed()
    }

    /**
     * Where the video is, -1 when not known (e.g. the player is gone)
     */
    private fun getPositionMs(): Long = getPlayer()?.getPositionMs() ?: -1

    private fun flushDiagnostics() {
        val context = getContext() ?: return

        try {
            FormatAttempts.flush(context, false)
            PlayerFailureLog.instance(context).flush()
        } catch (e: RuntimeException) {
            Log.e(TAG, String.format("Can't write the diagnostics: %s", e.message))
        }
    }

    /**
     * The formats the player tries, for the failures of the video (see FormatAttempts)
     */
    override fun onTrackChanged(track: FormatItem?) {
        val player = getPlayer() ?: return

        try {
            // A card's preview's are told as such (see FormatAttempts#REASON_PREVIEW)
            FormatAttempts.onTracks(player.getVideoFormat(), player.getAudioFormat(), isEmbedPlayer())
            FormatAttempts.onOffered(player.getVideoFormats(), player.getAudioFormats())
        } catch (e: RuntimeException) {
            // Diagnostics only: the playback goes on without them
            Log.e(TAG, String.format("Can't read the formats tried: %s", e.message))
        }

        recordLeftCodecDrops(mTrackedVideoFormat)
        mTrackedVideoFormat = player.getVideoFormat()

        // The video's codec is known now: one that drops frames at this speed is swapped before it plays (the speed may be set before)
        applySpeedCodec(player.getSpeed())
        // A kind bigger than the display that dropped on it before starts at the display's size
        applyDisplaySizeAtStart()
    }

    /**
     * The user left the video format by the quality menu, faster than 1x, after it had dropped frames at its rate: its codec drops at
     * that rate (see FrameDropCodecs), as a failure of its drops would have told. BQJTQQ6T: each 1.6x video played AV1 1080p50 for
     * 10-13 s of drops (168 in 13 s), then the user picked AVC, and the failure was AVC's: AV1's drops were never counted, so no video
     * started on another codec (see #applySpeedCodec).
     *
     * @param left the video format playing before the tracks changed, null for none
     */
    private fun recordLeftCodecDrops(@Nullable left: FormatItem?) {
        val attempt = FormatAttempts.getLeft()
        val video = getVideo()
        val speed = getPlayer()?.getSpeed() ?: 1f

        if (attempt == null || left == null || video == null || video.videoId == null || isEmbedPlayer() || speed <= 1
            || FormatAttempts.REASON_USER_SELECTED != attempt.nextReason || left.frameRate <= 0
        ) {
            return
        }

        // The video format stayed (e.g. the user picked another audio format): its codec wasn't left
        val current = getPlayer()?.getVideoFormat()

        if (current != null && Helpers.equals(getCodecName(left), getCodecName(current))
            && Math.max(left.width, left.height) == Math.max(current.width, current.height)
        ) {
            return
        }

        // The frames it played: the time times the rate it was decoded at
        val frames = attempt.playedMs / 1_000.0 * left.frameRate * speed

        if (attempt.droppedFrames < LEFT_DROPS_MIN || attempt.droppedFrames < frames * LEFT_DROPS_RATIO) {
            return
        }

        val kind = getFrameDropKind(left, getCodecName(left), speed)

        if (kind != null) {
            Log.d(TAG, String.format("%s left by the user after %s dropped frames: counted", kind, attempt.droppedFrames))
            FrameDropCodecs.add(getContext(), kind, video.videoId)
        }
    }

    /**
     * Faster now, the codec playing may drop frames at the rate (see #applySpeedCodec): its tracks may be known before. The speed told,
     * not the player's: it reads the one before till its playback thread takes it (ExoPlayerImpl#getPlaybackParameters), and the
     * switch didn't come at 1.5x on the emulator.
     */
    override fun onSpeedChanged(speed: Float) {
        applySpeedCodec(speed)
    }

    override fun onEngineReleased() {
        mBufferingDetector.reset()
        stopBufferingChecks()
        endLiveHeadStand("released")
        Utils.removeCallbacks(mCheckAudioPlayed)
        FormatAttempts.onPlaying(false)
        // Still there: where the video was when its player went (see PlaybackFragment#releasePlayer)
        Plays.onPlaying(false, getPositionMs())
    }

    /**
     * The error is of the video or the audio of the formats tried (see FormatAttempts). Others (e.g. a 403 of the whole stream)
     * tell nothing of either. Nor does an AudioTrack the device refused (AudioSink.InitializationException): the device's, or the app's
     * tracks that fill it, not the stream's. GCGHXXNM #1-#6 and 5P95ZQRE: a Shield that refused every track marked the mp4a of each
     * video it refused failed, and vp9 720p30 + mp4a read 465 of 1186 audio failed after 179 h played. One the device refuses for its
     * config is marked when its fallback is played (see applyEngineErrorAction). Nor does a track whose output went away (see
     * #isAudioOutputGone): QNXHB8CA #1 marked Opus failed for a TV that dropped its HDMI sink.
     */
    private fun markFailedStream(type: Int, rendererIndex: Int, error: Throwable?) {
        if (error is AudioSink.InitializationException || isAudioOutputGone(error)) {
            return
        }

        var isVideo: Boolean? = null

        var decoderName: String? = null

        if (error is MediaCodecDecoderException) {
            val mimeType = error.codecInfo?.codecMimeType
            isVideo = if (MimeTypes.isVideo(mimeType)) true else if (MimeTypes.isAudio(mimeType)) false else null
            decoderName = error.codecInfo?.name
        } else if (error is DecoderInitializationException) {
            val mimeType = error.mimeType
            isVideo = if (MimeTypes.isVideo(mimeType)) true else if (MimeTypes.isAudio(mimeType)) false else null
            // Null: no decoder takes it
            val name = error.codecInfo?.name
            decoderName = name ?: "none"
        } else if (error is AudioSink.WriteException || error is AudioSink.ConfigurationException) {
            isVideo = false
        } else if (type == PlayerEngineEventListener.ERROR_TYPE_RENDERER || type == PlayerEngineEventListener.ERROR_TYPE_SOURCE) {
            isVideo = if (rendererIndex == PlayerEngineEventListener.RENDERER_INDEX_VIDEO) true
            else if (rendererIndex == PlayerEngineEventListener.RENDERER_INDEX_AUDIO) false else null
        }

        if (isVideo != null) {
            FormatAttempts.onDecoder(isVideo, decoderName)
            FormatAttempts.onStreamFailed(isVideo)
        }
    }

    /**
     * An AudioTrack write the platform refused because the track is dead (AudioTrack.ERROR_DEAD_OBJECT, -6; the native DEAD_OBJECT,
     * -32): its output went away under it, e.g. a TV that went off took its HDMI sink, or the audio server restarted. Not the stream's
     * nor the format's.
     */
    @VisibleForTesting
    fun isAudioOutputGone(@Nullable error: Throwable?): Boolean {
        if (error !is AudioSink.WriteException) {
            return false
        }

        val code = error.errorCode

        return code == AUDIO_TRACK_DEAD_OBJECT || code == NATIVE_DEAD_OBJECT
    }

    private fun runEngineErrorAction(type: Int, rendererIndex: Int, error: Throwable?, failure: PlayerFailure) {
        // Hide begin errors in embed mode (e.g. wrong date/time: unable to connect to...)
        val player = getPlayer()
        if (isEmbedPlayer() && player != null && player.getPositionMs() == 0L) {
            failure.action("finish_embed")
            player.finish()
            return
        }

        if (isStreamEnded() || isAtVideoEnd(VIDEO_END_ERROR_THRESHOLD_MS)) {
            // Url no longer works (e.g. live stream ended), or a video failed in its last seconds (e.g. draining its sound at the end
            // of the stream): it ended. A restart there plays nothing more, and its error message is about a video that played.
            failure.action("play_end")
            getMainController()?.onPlayEnd()
            return
        }

        checkLiveEnd(failure)

        if (applySabrReloadPlayerAction(error, failure)) {
            return
        }

        if (applySabrBackoffAction(error, failure)) {
            return
        }

        if (applySabrPoTokenAction(error, failure)) {
            return
        }

        if (applySabrRefusedAction(error, failure)) {
            return
        }

        if (applySabrProtocolErrorAction(error, failure)) {
            return
        }

        if (mVideoLoaderController?.isFixPending() == true) {
            // The player a reload or a restart replaces failed on its way out, e.g. its load that hung timed out (KKSJMSQX #3: 565 ms
            // after a stall's restart was asked for). The fix asked for covers it: another one put the restart off and showed the
            // error.
            failure.action("fix_pending")
            return
        }

        if (applySabrTimeoutAction(error, failure)) {
            return
        }

        applyEngineErrorAction(type, rendererIndex, error, failure)
    }

    /**
     * SABR server sent ReloadPlayerResponse. It won't send any media until the player response is re-fetched with the token.
     */
    private fun applySabrReloadPlayerAction(error: Throwable?, failure: PlayerFailure): Boolean {
        val video = getVideo()

        val cause = error?.cause
        val reloadError = cause as? SabrReloadPlayerError

        if (reloadError == null || video == null) {
            return false
        }

        if (!Helpers.equals(video.videoId, mSabrErrorFixVideoId)) {
            mSabrErrorFixVideoId = video.videoId
            mSabrErrorFixAttempts = 0
        }

        // Reload doesn't help. Fallback to the common error handling (switch the client).
        if (++mSabrErrorFixAttempts > MAX_SABR_ERROR_FIX_ATTEMPTS) {
            return false
        }

        // The first is the server's routine ask (e.g. its session expired in a long pause): reloaded, it plays on without a word
        if (mSabrErrorFixAttempts > 1) {
            // With the media server that asked (see ErrorMessages#describe)
            MessageHelpers.showLongMessage(getContext(), "%s. Attempt: %s", ErrorMessages.describe(reloadError), mSabrErrorFixAttempts)
        }

        failure.action("sabr_reload $mSabrErrorFixAttempts/$MAX_SABR_ERROR_FIX_ATTEMPTS").action("reload_video")
        YouTubeServiceManager.instance().reloadPlayerResponse(video.videoId, reloadError.reloadPlaybackToken)
        // At once: the error came when the buffer ran out, the picture stands still till the video plays again. A second's wait was
        // more than the reload took (FARAJV5R #100: 674 ms to its first frame).
        mVideoLoaderController?.reloadVideo(0, failure.kind)

        return true
    }

    /**
     * The server told us to back off, honor it instead of re-requesting
     * immediately - otherwise we burn exactly the waiting period the server asked for.
     */
    private fun applySabrBackoffAction(error: Throwable?, failure: PlayerFailure): Boolean {
        val video = getVideo()

        val cause = error?.cause
        val backoffError = cause as? SabrBackoffError

        if (backoffError == null || video == null) {
            return false
        }

        if (!Helpers.equals(video.videoId, mSabrErrorFixVideoId)) {
            mSabrErrorFixVideoId = video.videoId
            mSabrErrorFixAttempts = 0
        }

        // Reload doesn't help. Fallback to the common error handling (switch the client).
        if (++mSabrErrorFixAttempts > MAX_SABR_ERROR_FIX_ATTEMPTS) {
            return false
        }

        MessageHelpers.showLongMessage(getContext(), "%s. Attempt: %s", ErrorMessages.describe(backoffError), mSabrErrorFixAttempts)

        failure.action("sabr_backoff $mSabrErrorFixAttempts/$MAX_SABR_ERROR_FIX_ATTEMPTS").action("reload_video")
        // SABR may hang if the server issues a high backoffTime
        mVideoLoaderController?.reloadVideo(failure.kind)

        return true
    }

    /**
     * SABR server requires attestation, or it's still pending: it won't send media past its grace period (about a minute) with this
     * poToken, at the same position after every reload. A TV token it rejects goes (e.g. the WebView's BotGuard makes bad ones): the
     * client streams without one, like before it had any. Otherwise another client: a pending TV token was a fresh one (51AQC7FS,
     * 0KPV79TF: the app had run under a minute), and without one the server required one (5V8J002W #11). Counted toward the wall's lap
     * (see countWallSwitch).
     */
    private fun applySabrPoTokenAction(error: Throwable?, failure: PlayerFailure): Boolean {
        val cause = error?.cause
        val video = getVideo()

        if (cause !is PoTokenError || video == null) {
            return false
        }

        val status: PoTokenStatus? = cause.status
        // What the server made of it, as the error says: the protection statuses told may be of another stream (97Z1YWD3: PENDING on
        // the web clients, PENDING_MISSING on IOS, which sends none)
        failure.detail("poTokenStatus", status?.name)
        // The TV make can't connect (BotGuard's server refused, its TLS failed): made again now it fails the same way, and the client
        // with no token is the wall's (see applyAttestationWallSwitch). 7R8WXK5J #1: potoken_refresh 4-5 s after the warm-up's BotGuard
        // request to www.google.com was refused, then #2 switched to VISIONOS 1.8 s later, which played.
        val isMakeUnreachable = status == PoTokenStatus.PENDING_MISSING && YouTubeServiceManager.instance().isPoTokenMakeUnreachable()
        failure.detail("poTokenMakeUnreachable", if (isMakeUnreachable) true else null)

        val client = mVideoLoaderController?.getFormatClient()

        if (status == PoTokenStatus.INVALID && YouTubeServiceManager.instance().rejectPoToken(client)) {
            failure.action("reject_potoken").action("reload_video")
            mVideoLoaderController?.reloadVideo(failure.kind)
        } else if (isAfterLongPause() && !Helpers.equals(video.videoId, mResumeRefreshVideoId)) {
            // Resumed after hours: the session and poToken the video began with are hours old, not the client's. Once a video, the same
            // client with its poToken made again and the formats fetched anew, a new session (one same-client reload fixed every session
            // expiry seen), before the wall's switches. 20TP218P #3: paused 4h58m, PENDING_MISSING on resuming, switched to TV_SAMSUNG,
            // where nothing played again.
            mResumeRefreshVideoId = video.videoId
            failure.action("resume_refresh").action(switchNextClient()).action("reload_video")
            mVideoLoaderController?.reloadVideo(failure.kind)
        } else if (status == PoTokenStatus.PENDING_MISSING && !isMakeUnreachable
            && isOrderFirstClient(client) && isPoTokenClient(client)
            && !Helpers.equals(video.videoId, mResumeRefreshVideoId)
        ) {
            // The order's first client sent no poToken where it sends one: it had none (its make failed or backed off, or the one it
            // began with went with a stop the pause's timer never saw), not the wall. Once a video, the token made again and the formats
            // fetched anew on the same client, as after a long pause. Not a client that makes none (e.g. IOS, always PENDING_MISSING):
            // there's no token to make again, the switch would be the wall's without its count, and the client wouldn't be asked
            // after the others in the next runs (see applyAttestationWallSwitch). JP3QJBR5 #1 and Z80AQZR9 #1: TV's first make failed
            // while the box was busy after its start ("none: PoTokenException", "backed off, timeout"), and the run left TV for
            // TV_SAMSUNG on its first video; the next run made it in 3-4 s and TV played. B4R9NVFV #2: resumed after the box slept 20 h
            // with the video stopped, the run went TV > TV_SAMSUNG (403) > TV_DOWNGRADED.
            mResumeRefreshVideoId = video.videoId
            failure.action("potoken_refresh").action(switchNextClient()).action("reload_video")
            mVideoLoaderController?.reloadVideo(failure.kind)
        } else {
            applyAttestationWallSwitch(failure)
        }

        return true
    }

    /**
     * The client is the order's first: the run's own, where no fix moved it
     */
    private fun isOrderFirstClient(@Nullable client: String?): Boolean {
        val order = MediaServiceData.instance().getClientOrder()

        return client != null && order.isNotEmpty() && client == order[0]
    }

    /**
     * The client sends a poToken it makes (see AppClient#isWebPotRequired, #isTvPotRequired): false for one that sends none (e.g. IOS),
     * or one not known
     */
    private fun isPoTokenClient(@Nullable client: String?): Boolean {
        return isAppClientFlag(client, "isWebPotRequired") || isAppClientFlag(client, "isTvPotRequired")
    }

    /**
     * Played again after a pause of LONG_PAUSE_MS or more: sent 1 ms on, its decoder flushed and fed again from the keyframe before (a
     * seek to where it is does nothing, see ExoPlayerImplInternal#seekToInternal). N8TJN6Y6 #4: after a 1h14m pause a MediaTek AVC
     * decoder took no input for 7.7 s, the picture still with the sound on. Not a live stream's, nor over a fix asked for already (e.g. a
     * reload of streams that expired).
     */
    private fun restartDecoderAfterPause() {
        val video = getVideo()
        val player = getPlayer()

        if (player == null || video == null || video.isLive || mVideoLoaderController?.isFixPending() == true) {
            return
        }

        val positionMs = player.getPositionMs()
        val durationMs = player.getDurationMs()

        if (positionMs < 0 || (durationMs > 0 && positionMs + 1 >= durationMs)) {
            return
        }

        Log.d(TAG, String.format("Played again after a long pause: its decoder fed again from %s ms", positionMs))
        player.setPositionMs(positionMs + 1)
    }

    /**
     * Played again after a pause of PAUSE_LOADS_CHECK_MS or more, the player still holds its loading back since before the play (see
     * LoadHolds), and what's buffered ahead runs out: its loading doesn't go on again. The engine is restarted at the position before the
     * stall (8JH4YXGS #2: the restart at the 20 s stall played 3.8 s later), and why is recorded (action loads_after_pause, with
     * pausedMs). Checked again while the hold goes on; not when the hold ended (it loads), nor with the video's end loaded.
     */
    private fun checkLoadsAfterPause() {
        val video = getVideo()
        val player = getPlayer()

        if (player == null || video == null || video.isLive || isEmbedPlayer() || !Helpers.equals(video.videoId, mPlayAfterPauseVideoId)
            || !player.getPlayWhenReady() || mVideoLoaderController?.isFixPending() == true
        ) {
            return
        }

        val sincePlayMs = SystemClock.elapsedRealtime() - mPlayAfterPauseMs

        // It loaded since the play, or loads
        if (LoadHolds.getHeldMs() <= sincePlayMs) {
            return
        }

        val positionMs = player.getPositionMs()
        val bufferedPositionMs = player.getBufferedPositionMs()
        val durationMs = player.getDurationMs()

        // Its end is loaded: nothing more to load
        if (durationMs > 0 && bufferedPositionMs >= durationMs - VIDEO_END_THRESHOLD_MS) {
            return
        }

        val aheadMs = bufferedPositionMs - positionMs

        if (aheadMs > LOADS_AFTER_PAUSE_AHEAD_MS) {
            Utils.postDelayed(mCheckLoadsAfterPause, LOADS_AFTER_PAUSE_CHECK_MS)
            return
        }

        mPlayAfterPauseVideoId = null
        val failure = newFailure(PlayerFailure.KIND_STALL)
        FormatAttempts.addStallDetails(failure, positionMs)
        LoadHolds.addDetails(failure)
        failure.detail("bufferedMs", aheadMs)
            .detail("pausedMs", mPauseLengthMs)
            .detail("sincePlayMs", sincePlayMs)
        failure.action("loads_after_pause").action("restart_engine")
        Log.d(TAG, String.format("No load since the play after a pause of %s ms, %s ms ahead: the engine restarted", mPauseLengthMs, aheadMs))
        mVideoLoaderController?.restartEngine(failure.kind)
        failure.record()
    }

    /**
     * The video is paused for LONG_PAUSE_MS or more, or played again after such a pause within RESUME_WINDOW_MS
     */
    private fun isAfterLongPause(): Boolean {
        val nowMs = SystemClock.elapsedRealtime()

        return (mPausedSinceMs >= 0 && nowMs - mPausedSinceMs >= LONG_PAUSE_MS)
                || (mLongPauseEndMs >= 0 && nowMs - mLongPauseEndMs <= RESUME_WINDOW_MS)
    }

    /**
     * SABR's media server refused the request (HTTP 401 or 403, see SabrDefaultLoadErrorHandlingPolicy#isRefused) while the poToken's
     * attestation was pending: past its grace period, the server refuses it at the same position after every retry and app restart
     * (CX17FXZW #1-#4: 401s 7 times a minute, protection PENDING since 23 s before). The server holding back its media this way is a
     * PoTokenError of its own (see applySabrPoTokenAction): another client, counted toward the wall's lap (see countWallSwitch). Refused
     * otherwise, see applySabrRefusedRefetch.
     */
    private fun applySabrRefusedAction(error: Throwable?, failure: PlayerFailure): Boolean {
        if (getVideo() == null || !SabrDefaultLoadErrorHandlingPolicy.isRefused(error) || !isAttestationPending()) {
            return false
        }

        applyAttestationWallSwitch(failure)

        return true
    }

    /**
     * A SABR request got no answer (e.g. its read timed out, see isConnectionError) while the poToken's attestation was pending: the
     * server holding back the media, as a stall of it is (see runLongBufferingAction), not the network. 65FDWR9C #1: protection went
     * from OK to PENDING 58.6 s before, in a 21 h pause, and the engine restart on the same client played 0 ms before the user left.
     * After a fix asked for already (see runEngineErrorAction): the player it replaces may time out on its way out.
     */
    private fun applySabrTimeoutAction(error: Throwable?, failure: PlayerFailure): Boolean {
        // Within the grace period the server still sends: a timeout then is the network's, reloaded as one (see applyEngineErrorAction)
        if (!isConnectionError(error) || !isAtAttestationWall()) {
            return false
        }

        applyAttestationWallSwitch(failure)

        return true
    }

    /**
     * SABR's server holds back the media while the poToken's attestation is pending, past its grace period (see isAttestationPending):
     * the next client, and the video again, counted toward the wall's lap (see countWallSwitch). Every client had its try: it stops
     * there, and says why.
     */
    private fun applyAttestationWallSwitch(failure: PlayerFailure) {
        // The player a switch asked for a moment ago replaces failed on its way out: its formats are the client counted already, and
        // counting it again would end the lap after one client
        if (mVideoLoaderController?.isFixPending() == true) {
            failure.action("fix_pending")
            return
        }

        // A card's preview: ended, as its errors at its start are (see runEngineErrorAction), and the run's client stays. Z80AQZR9 #1: a
        // preview 76 s after boot, TV's poToken not made yet, moved every video of the run to TV_SAMSUNG.
        val player = getPlayer()
        if (isEmbedPlayer() && player != null) {
            failure.action("finish_embed")
            player.finish()
            return
        }

        // The video's own client (see applyClientPickDrop): its wall isn't the run's
        if (applyClientPickDrop(failure)) {
            failure.action("reload_video")
            mVideoLoaderController?.reloadVideo(failure.kind)
            return
        }

        // Before the lap forgets it (see countWallSwitch)
        val isMovedForVideo = mVideoLoaderController?.isMovedForVideo() == true

        if (!countWallSwitch(failure)) {
            stopAtAttestationWall(failure)
            return
        }

        // Asked after the others for a while, in the runs after this one too: the DuneHD's WEB never got its attestation, and each open
        // began at it again (0VE934JH #1, EZTWPPQ3 #1, 5VDGKNSN #1, see VideoInfoService#onAttestationWall)
        YouTubeServiceManager.instance().onAttestationWall(mVideoLoaderController?.getFormatClient())
        // A client the video was moved to by a fix (see VideoLoaderController#pickNextClientForVideo): the next one for the video too,
        // the lap counted the same, and the run's client stays. JAWT8HYC #11, #13: a lap for a connection that failed on every client
        // reached WEB_SAFARI and MWEB, whose walls switched the run's client twice, signed in, with TV at no wall.
        val picked = if (isMovedForVideo) mVideoLoaderController?.pickNextClientForVideo() else null

        if (picked != null) {
            failure.action("client_for_video:$picked").action("reload_video")
        } else {
            failure.action("switch_next_client_now").action("reload_video")
            YouTubeServiceManager.instance().switchNextClientNow()
        }

        mVideoLoaderController?.reloadVideo(failure.kind)
    }

    /**
     * The client that failed the video is the video's own, not the run's: picked for it in the player, or remembered from when it was
     * moved to it in a run before (see VideoLoaderController#dropClientPick). Its failure says nothing of the run's client, which the
     * fixes for a client that fails would move every video off. The pick is dropped and the video asked of the order's clients again,
     * once a video: failing there too, it's fixed as any other. KX3NEPNX #1-#7: WEB picked in the player for a video TV was playing
     * hit the wall at once, and the run went WEB_SAFARI, IOS, MWEB, ANDROID_VR, each refused, 19 s before TV played it again. MB3MT5W3
     * #3: VISIONOS, remembered for a video since the day before, was refused at 0:59.9 and the run moved from TV, which had played the
     * seven videos before, to TV_DOWNGRADED and WEB.
     *
     * @return whether it was dropped: the caller reloads the video
     */
    private fun applyClientPickDrop(failure: PlayerFailure): Boolean {
        val video = getVideo()

        if (video == null || video.videoId == null || Helpers.equals(video.videoId, mPickDropVideoId)) {
            return false
        }

        val dropped = mVideoLoaderController?.dropClientPick() ?: return false

        mPickDropVideoId = video.videoId
        failure.action("drop_client_pick:$dropped")

        return true
    }

    /**
     * The client is switched for the attestation wall: past its grace period (about the video's first minute), SABR's server holds back
     * the media of a poToken whose attestation is pending, and IOS's fresh sessions are refused. Counted for the video while it never
     * plays past where it stopped. Signed out, every client of the order failed it: the TV ones asked for a sign-in, the web ones'
     * attestation stayed pending, IOS's sessions were refused; the app went from client to client at 0:59.9, a reload each time, for 2
     * and 3.5 minutes till the user left (97Z1YWD3 #1-#23, 45 errors). Both MediaServiceCore's switch and the client picked for the video
     * (see VideoLoaderController#pickNextClientForVideo) go round the order: once a client its formats came from comes round again,
     * every client of it had its try.
     *
     * @return false when every client had its try: the caller stops (see stopAtAttestationWall), it neither switches nor reloads
     */
    private fun countWallSwitch(failure: PlayerFailure): Boolean {
        val videoId = getVideo()?.videoId ?: return true

        val positionMs = getPlayer()?.getPositionMs() ?: -1
        val nowMs = SystemClock.elapsedRealtime()

        // Another video, this one played past the wall since, or its lap left long ago: a lap of its own
        if (videoId != mWallVideoId || positionMs > mWallPositionMs + WALL_PASSED_MS || nowMs - mWallSwitchMs > WALL_LAP_GAP_MS) {
            resetWall()
            mWallVideoId = videoId
        }

        mWallSwitchMs = nowMs

        mWallPositionMs = Math.max(mWallPositionMs, positionMs)
        mIsWallSignInAsked = mIsWallSignInAsked or isSignInAsked(ClientAttempts.get(videoId))
        // What it played on the client was the server's grace, not the client playing it
        mVideoLoaderController?.forgetWallClientPick()

        val client = mVideoLoaderController?.getFormatClient()
        val isLapDone = client != null && mWallClients.contains(client)
                || mWallSwitches >= MediaServiceData.instance().getClientOrder().size

        if (!isLapDone) {
            mWallSwitches++

            if (client != null) {
                mWallClients.add(client)
            }
        }

        // The clients of its lap so far, this one's included
        failure.detail("wallClients", JSONArray(mWallClients))

        return !isLapDone
    }

    /**
     * Every client had its try at the attestation wall (see countWallSwitch): nothing more is reloaded, and the user is told why, paused
     * where it stopped. Signed out, or asked by a client for a sign-in (a bot check), to sign in: signed in on the same box, TV played
     * every start (97Z1YWD3). Played or opened again, it has another lap.
     */
    private fun stopAtAttestationWall(failure: PlayerFailure) {
        val isSignInToTell = mIsWallSignInAsked || !isSignedIn()
        failure.action(if (isSignInToTell) "attestation_stop_sign_in" else "attestation_stop")
        resetWall()
        val context = getContext() ?: return

        val message = context.getString(if (isSignInToTell) R.string.msg_attestation_sign_in else R.string.msg_attestation_wall)
        MessageHelpers.showLongMessage(context, message)

        val player = getPlayer()
        if (player != null) {
            player.setPlayWhenReady(false)
            // In place of the error's title: what the user can do about it, kept when the video's details come again (see
            // releaseStopTitle)
            holdStopTitle(message)
            player.showProgressBar(false)
            // The title is seen only with the controls
            player.showOverlay(true)
        }
    }

    private fun resetWall() {
        mWallVideoId = null
        mWallPositionMs = -1
        mWallClients.clear()
        mWallSwitches = 0
        mIsWallSignInAsked = false
    }

    /**
     * A client asked for a sign-in, not for the viewer's age: a bot check (97Z1YWD3, signed out: TV, TV_SAMSUNG and TV_DOWNGRADED, "sign
     * in to confirm you're not a bot")
     */
    private fun isSignInAsked(@Nullable attempts: List<ClientAttempts.Attempt>?): Boolean {
        if (attempts == null) {
            return false
        }

        for (attempt in attempts) {
            if (!attempt.ageGated && STATUS_LOGIN_REQUIRED == attempt.status) {
                return true
            }
        }

        return false
    }

    /**
     * An account is signed in. Not the account manager's: a test's.
     */
    open fun isSignedIn(): Boolean = YouTubeSignInService.instance().isSigned()

    /**
     * SABR's server refused the request with a SabrError (see SabrProtocolError), e.g. sabr.malformed_config: the player response's
     * ustreamer config no longer applies, and every request after it is refused. Sent again, the request gets the same answer: the
     * player response is fetched again, with the same client. Refused again soon after, or refused with a player response the stream
     * had just fetched again itself (the server asked it to, see SabrManifest#requestSessionRefresh), the fresh one didn't help: the
     * next client right away, for this video only (see VideoLoaderController#pickNextClientForVideo). Not its poToken first (see
     * YouTubeServiceManager#switchNextClient): that one may be reset again a minute later, so a client refused each time after that
     * was never left.<br/>
     * Unless the video played on the client since the refusal before: that's of the stream, not of the client. 0CW972QK and H8ZP1GPV:
     * TV played Hf-CqpBeDs0 15-40 s at a time, each time refused 38-95 ms into a session the stream had just swapped in (see
     * SabrManifest#refreshSession), during a burst of seeks, and the clients it was moved to failed it (503s, a poToken pending) for
     * 6-15 s a lap. The player response is fetched again and the video reloaded on it: a whole new stream. Refused again before it
     * played, the next client.<br/>
     * Not reset when it plays: a refused player response plays what it loaded before.
     */
    private fun applySabrProtocolErrorAction(error: Throwable?, failure: PlayerFailure): Boolean {
        val video = getVideo()
        val cause = error?.cause

        if (cause !is SabrProtocolError || video == null) {
            return false
        }

        // What the refused request asked for, and how fresh its session was (see SabrManifest#describeRequest)
        failure.detail("sabrRequest", cause.getRequest())
        val sessionAgeMs = cause.getSessionAgeMs()
        failure.detail("sabrSessionAgeMs", if (sessionAgeMs >= 0) sessionAgeMs else null)

        val nowMs = SystemClock.elapsedRealtime()
        val isRepeated = Helpers.equals(video.videoId, mSabrProtocolErrorVideoId) && nowMs - mSabrProtocolErrorTimeMs <= REPEATED_SABR_ERROR_MS
        // The server had asked for the player response again, the stream fetched it, and the fresh one was refused too: fetched once
        // more, it's refused the same (89HAAW4J, XWR8QQN7, F0SVV9N8: refused, refetched, refused again, 1.8 s each time)
        val isFreshSessionRefused = sessionAgeMs >= 0 && sessionAgeMs <= FRESH_SABR_SESSION_MS
        val client = mVideoLoaderController?.getFormatClient()
        // Once per play: refused again before it plays a while, it's the client's. After a refetch, a play of what was buffered before
        // it doesn't count: the fresh session has to have loaded media. KZT4NKF7 #11-#13: refused 35 ms into each refetched session,
        // which loaded nothing, the video played its 5-6 s buffered each time, and it was refetched three times in 70 s before the
        // client was left (1m46s in all).
        val hasLoadedSinceRefetch = video.videoId != mProtocolRefetchVideoId
                || FormatAttempts.getMediaLoads() > mProtocolRefetchLoads
        val hasPlayedOnClient = client != null && mSabrPlayedVideoId != null && mSabrPlayedVideoId == video.videoId
                && client == mSabrPlayedClient && nowMs - mSabrPlayedMs >= SABR_PLAYED_MS && hasLoadedSinceRefetch
        mSabrPlayedVideoId = null
        mSabrPlayedClient = null
        mProtocolRefetchVideoId = null

        if (hasPlayedOnClient) {
            // It played: the refusals before it are another lap's (see countSabrRefusal), whatever this one is. One kept through a
            // refusal that's neither repeated nor of a fresh session (the first after minutes of play) ended the lap after it a
            // client early, on the one that refused the video before it played.
            mSabrRefusedClients.clear()
        }

        if ((isRepeated || isFreshSessionRefused) && hasPlayedOnClient) {
            failure.detail("sabrPlayedOnClient", true)
        }

        if ((isRepeated || isFreshSessionRefused) && !hasPlayedOnClient) {
            // A fresh session refused with the attestation pending is the wall's (see countWallSwitch): 97Z1YWD3's IOS, which sends no
            // poToken (PENDING_MISSING), was refused sabr.no_video_selected 30-200 ms into each, ten times
            if (isFreshSessionRefused && isAtAttestationWall() && mVideoLoaderController?.isFixPending() != true && !countWallSwitch(failure)) {
                stopAtAttestationWall(failure)
                return true
            }

            // The player a fix asked for a moment ago replaces: its client is counted already
            val isFixPending = mVideoLoaderController?.isFixPending() == true

            // The client refused this video already, and the clients tried since came back to it: every one had its try
            if (!isFixPending && !countSabrRefusal(video, client, failure)) {
                stopSabrRefusedLap(video, cause, failure)
                return true
            }

            MessageHelpers.showLongMessage(getContext(), ErrorMessages.describe(cause))

            // Its fresh session refused before it played anything: asked after the order's others for a while, as a client at the
            // wall is (see VideoInfoService#onAttestationWall), so a fetch that walks the order doesn't come back with it first. Not
            // the order's first, which plays the other videos. No IOS session played in 69 submissions (0 of 35 starts, 207 refusals
            // on 4 devices, signed in or not), and the fetch gave it back as playable 118 times.
            if (isFreshSessionRefused && !isFixPending && client != null && !isOrderFirstClient(client)) {
                YouTubeServiceManager.instance().onAttestationWall(client)
            }

            if (applyClientPickDrop(failure)) {
                Log.d(TAG, "SABR refused the video's own client: the order's clients again")
            } else {
                // The client refuses this video: the next one for it only, remembered for when it's opened again. The other videos
                // play on the order's first (89HAAW4J: TV played the others, and the switch kept TV_SAMSUNG for all of them).
                val picked = mVideoLoaderController?.pickNextClientForVideo()

                if (picked != null) {
                    failure.action("client_for_video:$picked")
                } else {
                    failure.action("switch_next_client_now")
                    YouTubeServiceManager.instance().switchNextClientNow()
                }
            }
        } else {
            failure.action("refetch_player")
            YouTubeServiceManager.instance().reloadPlayerResponse(video.videoId, null)
            mProtocolRefetchVideoId = video.videoId
            mProtocolRefetchLoads = FormatAttempts.getMediaLoads()
        }

        mSabrProtocolErrorVideoId = video.videoId
        mSabrProtocolErrorTimeMs = nowMs
        failure.action("reload_video")
        mVideoLoaderController?.reloadVideo(failure.kind)

        return true
    }

    /**
     * SABR refused the video on the client before it played there: counted for the video, with the clients that refused it before. The
     * client picked for it next (see VideoLoaderController#pickNextClientForVideo) is asked first, and the fetch goes on along the order
     * when that one can't play it, so it may come back with a client that refused it already, which is refused again, and picked past
     * again. ZM31BP8G #13-#111 and G1VTVZX2 #7-#29, signed out: IOS's session was refused 30-160 ms in, GEO was picked, the fetch
     * answered "GEO, ANDROID_VR, VISIONOS, WEB_EMBED unplayable, IOS ok", and IOS was refused again, every 3 s till the user left: 205
     * errors, 35 starts that never played, the run's client left on IOS. JAWT8HYC #16: a lap of ten clients came back to TV, refused as
     * it had been 7 min before, and went on to TV_SAMSUNG again.
     *
     * @return false when the client refused it before in this lap: the caller stops (see stopSabrRefusedLap)
     */
    private fun countSabrRefusal(video: Video, @Nullable client: String?, failure: PlayerFailure): Boolean {
        if (!Helpers.equals(video.videoId, mSabrRefusedVideoId)) {
            mSabrRefusedVideoId = video.videoId
            mSabrRefusedClients.clear()
        }

        val isLapDone = client != null && mSabrRefusedClients.contains(client)

        if (client != null && !isLapDone) {
            mSabrRefusedClients.add(client)
        }

        failure.detail("sabrRefusedClients", JSONArray(mSabrRefusedClients))

        return !isLapDone
    }

    /**
     * Every client the video was asked of refused it or couldn't play it (see countSabrRefusal): nothing more is reloaded, the user is
     * told why, and the run's client is the order's first again, not the one the lap ended on. Signed out, or asked by a client for a
     * sign-in (a bot check), to sign in (see stopAtAttestationWall); else that YouTube refused it, with the refusal (see
     * stopRefusedVideo). Played or opened again, it has another lap.
     */
    private fun stopSabrRefusedLap(video: Video, cause: Throwable, failure: PlayerFailure) {
        mSabrRefusedVideoId = null
        mSabrRefusedClients.clear()
        // A lap's switches may have moved it (see applyAttestationWallSwitch): ZM31BP8G and G1VTVZX2 began their next runs on IOS
        failure.action("reset_client")
        YouTubeServiceManager.instance().resetClient()

        if (!isSignedIn() || isSignInAsked(ClientAttempts.get(video.videoId))) {
            mIsWallSignInAsked = true
            stopAtAttestationWall(failure)
        } else {
            stopRefusedVideo(ErrorMessages.describe(cause), failure)
        }
    }

    /**
     * Tunneling was turned off (see TunnelingFallback#turnOff): the engine restarts without it, or with a freeze that's over (a start's,
     * see onHealthFailure), the next player is made without it. Turned off in another run before, it's suspended on the device from now
     * on, and the message says so.
     *
     * @param isRestarted the engine restarts now
     * @param isTurnedOff it was on till now (see TunnelingFallback#turnOff): the user is told, once
     */
    private fun applyTunnelingOff(failure: PlayerFailure, isRestarted: Boolean, isTurnedOff: Boolean) {
        val isSuspended = TunnelingFallback.isSuspended(getContext())
        failure.action(if (isSuspended) "tunneling_suspended" else "tunneling_off")

        if (isTurnedOff) {
            MessageHelpers.showLongMessage(getContext(), if (isSuspended) R.string.msg_tunneling_suspended else R.string.msg_tunneling_off)
        }

        if (isRestarted) {
            failure.action("restart_engine")
            mVideoLoaderController?.restartEngine(failure.kind)
        }
    }

    /**
     * The video's stall switched the client as one that hangs at start (see runLongBufferingAction), and its failure now is the
     * network's: the switch was the outage's, the first client again (QYZPW0FN: switched to VISIONOS during an outage, kept for every
     * video of the run after it)
     */
    private fun undoStallClientSwitch(failure: PlayerFailure) {
        val video = getVideo()

        if (video == null || mStallSwitchVideoId == null || mStallSwitchVideoId != video.videoId) {
            return
        }

        mStallSwitchVideoId = null
        failure.action("reset_client")
        YouTubeServiceManager.instance().resetClient()
    }

    /**
     * Why the video stopped, in place of its title till it plays again or another one opens (see releaseStopTitle). Set as a plain
     * title, the reload's metadata put the video's title back moments later, and only the toast had said why (forbidden_stop on the
     * emulator, 2026-12-08).
     */
    private fun holdStopTitle(message: String) {
        getPlayer()?.holdTitle(message)
        mIsStopTitleHeld = true
    }

    /**
     * The video plays again, another one opens or the player closes: its own title again
     */
    private fun releaseStopTitle() {
        if (!mIsStopTitleHeld) {
            return
        }

        mIsStopTitleHeld = false

        getPlayer()?.holdTitle(null)
    }

    /**
     * A lowering for the line's speed (see #lowerVideoFormat): the format it went down from is gone back to, step by step, as the line
     * keeps up again (see #checkRaise). Lowered again soon after a raise, the line doesn't keep up after all: no more raises for the video.
     */
    private fun noteLoweredForLine(from: FormatItem, limit: FormatItem) {
        val video = getVideo()
        val videoId = video?.videoId ?: return

        val nowMs = SystemClock.elapsedRealtime()

        if (videoId != mRaiseVideoId) {
            mRaiseVideoId = videoId
            mRaiseTo = from
            mRaisedAtMs = -1
            mIsRaiseBlocked = false
        } else if (mRaiseTo == null || getQualityHeight(from) > getQualityHeight(mRaiseTo!!)) {
            mRaiseTo = from
        }

        if (mRaisedAtMs >= 0 && nowMs - mRaisedAtMs < RAISE_HOLD_MS) {
            mIsRaiseBlocked = true
        }

        mLineLimit = limit
        mRaiseAfterMs = nowMs + RAISE_WAIT_MS
    }

    /**
     * Once a minute: a video lowered for the line's speed goes one size up, in the player that plays, when the line keeps up with
     * RAISE_MARGIN times its bitrate, RAISE_WAIT_MS after the lowering, its last stall and its last raise, up to the format it was lowered
     * from. A lowering held for the rest of the video: KQTV8EAX #2-#3, a one-minute crawl on a line proven at 50 Mbps left 4K60 at 720p30
     * for 40 min; APEQH09X #14-#16, the user put 1080p back by hand three times. Not over a pick of the user's since (see
     * #onVideoFormatPicked).
     */
    override fun onTickle() {
        checkRaise()
    }

    @VisibleForTesting
    fun checkRaise() {
        val video = getVideo()
        val raiseTo = mRaiseTo
        val player = getPlayer()

        if (raiseTo == null || mIsRaiseBlocked || video == null || !Helpers.equals(video.videoId, mRaiseVideoId) || player == null
            || !player.isPlaying() || isEmbedPlayer() || SystemClock.elapsedRealtime() < mRaiseAfterMs
        ) {
            return
        }

        val playing = player.getVideoFormat()
        val videoFormats = player.getVideoFormats()

        if (playing == null) {
            return
        }

        // Another fix set the video's limit since (e.g. a lower frame rate for its drops): not raised over it
        if (mLineLimit == null || mLineLimit != mVideoFallback) {
            mRaiseTo = null
            return
        }

        val size = Math.max(playing.width, playing.height)
        val toSize = Math.max(raiseTo.width, raiseTo.height)

        if (size >= toSize) {
            mRaiseTo = null
            return
        }

        val keptUpKbps = FormatAttempts.getKeptUpKbps()
        val upSize = findNextSizeUp(videoFormats, size, toSize)
        val up = if (upSize > 0) findOfSize(videoFormats, upSize, getCodecName(raiseTo)) else null
        val bitrate = if (up != null) getBitrate(up) else -1

        if (up == null || keptUpKbps <= 0 || bitrate <= 0 || bitrate / 1_000.0 * RAISE_MARGIN > keptUpKbps) {
            return
        }

        val nowMs = SystemClock.elapsedRealtime()
        mRaisedAtMs = nowMs
        mRaiseAfterMs = nowMs + RAISE_WAIT_MS
        // The line keeps up: the next videos start at what's asked for again
        clearLineCap()

        if (upSize >= toSize) {
            // Back where it was: the lowering's limit goes
            mVideoFallback = null
            getPlayerData().setTempVideoFormat(null)
            mRaiseTo = null
            mLineLimit = null
        } else {
            // A limit, as the lowering's, kept through a reload of the video
            val limit = ExoFormatItem.fromVideoSpec(
                String.format(Locale.US, "%d,%d,%d,%s", up.width, up.height, 60, getCodecName(up)), false
            )

            if (limit != null) {
                getPlayerData().setTempVideoFormat(limit)
                mVideoFallback = limit
                mLineLimit = limit
            }
        }

        Log.d(TAG, String.format("The line keeps up with %s kbps: raised to %s", keptUpKbps, up))
        FormatAttempts.onSelected(FormatAttempts.REASON_RAISED)
        PlayerCommands.onFormat(PlayerCommands.SOURCE_APP, FormatAttempts.REASON_RAISED, up, player.getPositionMs())
        player.setFormat(up)
    }

    /**
     * The smallest size (the longest side) of the formats above the one given and no bigger than the most, -1 for none
     */
    private fun findNextSizeUp(videoFormats: List<FormatItem>, size: Int, maxSize: Int): Int {
        var result = -1

        for (format in videoFormats) {
            val formatSize = Math.max(format.width, format.height)

            if (formatSize > size && formatSize <= maxSize && (result < 0 || formatSize < result)) {
                result = formatSize
            }
        }

        return result
    }

    private fun applyEngineErrorAction(type: Int, rendererIndex: Int, error: Throwable?, failure: PlayerFailure) {
        var restartEngine = true
        var restartDelayMs = RETRY_MS
        var showMessage = true
        val errorContent = error?.message
        val errorTitle = getErrorTitle(type, rendererIndex, error)
        // What the user is told: why, and the host of the server it came from ("HTTP 403 (rr3---sn-4g5e6nzl.googlevideo.com)"), not
        // "Response code: 403", nor the whole URL of "Unable to connect to" (see ErrorMessages#describe). The decisions below go by
        // the error's own message.
        val errorShown = if (error != null) ErrorMessages.describe(error) else null
        val errorMessage = "$errorTitle\n$errorShown"
        Log.e(TAG, "$errorTitle\n$errorContent")

        if (applyNetworkDownWait(error, failure)) {
            return
        }

        val isUnableToConnect = Helpers.startsWithAny(errorContent, "Unable to connect to")
        val isCronetError = Helpers.containsAny(errorContent, "Exception in CronetUrlRequest")
        // The connection's, as its own causes tell (see ConnectionErrors): it reset, timed out, failed its TLS, was refused. No engine
        // nor client is shown at fault, and the engine switches below were saved in the settings: XPE94F8T #3, #4, #13-#17 (a VPN that
        // reset the video's connections while the audio's loaded at 25-50 Mbps) turned the user's OkHttp to Cronet, the default and
        // back seven times in 10 minutes, and none played; 20AMXTSY #1 left Cronet in the settings hours later.
        val isNetworkFailure = (isUnableToConnect || isCronetError) && LoadErrors.isConnectionError(error)

        if (isNetworkFailure || (isUnableToConnect && mBufferingDetector.isPlayable() && isConnectionError(error))) {
            // Its connection broke, played or not: not the device's date nor no internet. Counted for the video and reloaded without
            // a word, as a broken connection of the source is (see applyNetworkErrorReload), then the next client for this video only.
            // R71TW3F4 #1-#13: WEB's server timed out every 40 s, and 13 engine restarts with nothing changed played 40 s each, with
            // ~7 s of black screen and an error toast every time; TV played that video 17 min on the same device. The engine stays.
            restartEngine = false
            showMessage = false

            if (!applyNetworkErrorReload(error, failure, true)) {
                if (applyConnectionLapEnd(failure) || applyNoAddressWait(error, failure)) {
                    return
                }

                val picked = mVideoLoaderController?.pickNextClientForVideo()

                if (picked != null) {
                    failure.action("client_for_video:$picked")
                } else {
                    // No other client (e.g. the order has one): restarted, told
                    restartEngine = true
                    showMessage = true
                }
            }
        } else if (isUnableToConnect) {
            // Not a connection's failure by its causes (e.g. a wrong date on the device): no engine is shown at fault either. Restarted
            // as before, with the user's engine.
            Log.d(TAG, "Unable to connect, not by its connection: restarted with the engine kept")
        } else if (error is OutOfMemoryError || error?.cause is OutOfMemoryError) {
            if (getPlayerTweaksData().getPlayerDataSource() == PlayerTweaksData.PLAYER_DATA_SOURCE_OKHTTP) {
                // OkHttp has memory leak problems
                if (enableFasterDataSource()) {
                    failure.action("switch_engine:" + Utils.getNetworkEngineId(Utils.getFasterDataSource()))
                }
            } else if (getPlayerData().getVideoBufferType() == PlayerConstants.BUFFER_HIGH || getPlayerData().getVideoBufferType() == PlayerConstants.BUFFER_HIGHEST) {
                failure.action("lower_buffer")
                getPlayerData().setVideoBufferType(PlayerConstants.BUFFER_MEDIUM)
            } else {
                failure.action("lower_quality")
                lowerVideoQuality() // NOTE: restart engine required
            }
        } else if (isCronetError && !getPlayerTweaksData().isNetworkErrorFixingDisabled()) {
            // Cronet's own, not its connection's (e.g. QUIC's protocol, XPE94F8T #4, on a network that breaks QUIC): OkHttp for this
            // video only (see NetworkEngineFallback), the user's engine kept in the settings. It set the default engine for good.
            val video = getVideo()
            if (video != null && !video.isLive) { // Finished live stream may provoke errors in Cronet
                applyOkHttpFallback(video, failure)
            } else {
                restartEngine = false
            }
        } else if (type == PlayerEngineEventListener.ERROR_TYPE_SOURCE && rendererIndex == PlayerEngineEventListener.RENDERER_INDEX_UNKNOWN) {
            // NOTE: Starts with any (url deciphered incorrectly)
            // "Response code: 403" (poToken error, forbidden)
            // "Response code: 404" (not sure whether below helps)
            // "Response code: 503" (not sure whether below helps)
            // "Response code: 400" (not sure whether below helps)
            // "Response code: 429" (subtitle error, too many requests)
            // "Response code: 500" (subtitle error, generic server error)

            // NOTE: Fixing too many requests or network issues
            // NOTE: All these errors have unknown renderer (-1)
            // "Unable to connect to", "Invalid NAL length", "Response code: 421",
            // "Response code: 404", "Response code: 429", "Invalid integer size",
            // "Unexpected ArrayIndexOutOfBoundsException", "Unexpected IndexOutOfBoundsException"

            restartEngine = false
            showMessage = false

            val isGeneralError = Helpers.startsWithAny(errorContent, "Response code: 429", "Response code: 500")
            if (isGeneralError && isSubtitlesEnabled()) {
                failure.action("disable_subtitles_for_video")
                disableSubtitlesForVideo() // Response code: 429
                // Told, not turned off without a word: EQ82C19S's subtitles came back 86 s, 4 min and 13 s after each of three, most likely
                // the user's CC button, and the 429s with them
                tellSubtitlesOff(getVideo())
            } else if (applyServerErrorClientPick(error, failure)) {
                // Response code: 503
                Log.d(TAG, "Server error of the video's stream: the next client for it only")
            } else if (!mBufferingDetector.isPlayable()) { // Response code: 403
                // Not the client the video moves to next, whatever moves it (see VideoLoaderController#isRefusedForVideo)
                if (isRefused(error)) {
                    mVideoLoaderController?.onClientRefused(mVideoLoaderController?.getFormatClient())
                }

                // The stream fails instantly if nParam isn't correct.
                // Note, nParam generation strictly tied to the client but some reported that OkHttp could help.
                // The next client for this video first: one refusal moved every video after it (see applyForbiddenClientPick). The
                // video's own client dropped before that (see applyClientPickDrop): the order's clients again.
                if (!applyClientPickDrop(failure) && !applyForbiddenClientPick(failure)) {
                    if (mForbiddenPicks > MAX_FORBIDDEN_PICKS) {
                        stopRefusedVideo(errorShown, failure)
                        return
                    }

                    failure.action("switch_next_client_now")
                    YouTubeServiceManager.instance().switchNextClientNow()
                }

                showMessage = true
            } else if (applySabrRefusedRefetch(error, failure)) {
                // Response code: 401, 403 of SABR
                Log.d(TAG, "SABR refused a request of a video that played: its player response fetched again")
            } else if (!applyNetworkErrorReload(error, failure) && !applyClientPickDrop(failure)) {
                // A broken connection (e.g. a read timeout) or response (see isBrokenResponse) is only reloaded, with the same client.
                // The video's own client that refused it after it played is dropped for the order's (see applyClientPickDrop).
                failure.action(switchNextClient()) // Response code: 403
            }
        } else if (type == PlayerEngineEventListener.ERROR_TYPE_RENDERER && rendererIndex == PlayerEngineEventListener.RENDERER_INDEX_SUBTITLE) {
            // "Response code: 429" (subtitle error)
            // "Response code: 500" (subtitle error)
            failure.action("disable_subtitles_for_video")
            disableSubtitlesForVideo()
            restartEngine = false
            // Why they're off, in place of the error's text (see tellSubtitlesOff)
            showMessage = false
            tellSubtitlesOff(getVideo())
        } else if (type == PlayerEngineEventListener.ERROR_TYPE_RENDERER && rendererIndex == PlayerEngineEventListener.RENDERER_INDEX_VIDEO
            && isDecoderUnavailable(error) && getVideo() != null && !Helpers.equals(getVideo()?.videoId, mDecoderMemoryVideoId)
        ) {
            // No memory for the decoder (CodecException 0xfffffff4), or it failed to start ("start failed"), once a video: the player
            // before still holds one (a reload keeps the decoders, see ExoPlayerController#resetPlayerState), and the engine's restart
            // below releases them all. The same format again, before anything is given up. ZN893J9B #1, #45, #51, #54: 4K VP9 failed
            // so right after a client or format change, and the video went on as AVC 1080p on a TV that had played 4K 187 times.
            // 7QXAA7J8 #36: 4K VP9 failed to start after the user's audio picks, 38 s into its play.
            mDecoderMemoryVideoId = getVideo()?.videoId
            failure.action("release_decoders")
            showMessage = false
        } else if (type == PlayerEngineEventListener.ERROR_TYPE_RENDERER && rendererIndex == PlayerEngineEventListener.RENDERER_INDEX_VIDEO
            && isDecoderUnavailable(error) && isVideoAvc() && getVideo() != null
            && !Helpers.equals(getVideo()?.videoId, mDecoderAvcVideoId)
        ) {
            // AVC, the fallback below, can't be made or started either, once a video: falling back to AVC from AVC reloads with the
            // decoders kept, and it failed the same way. 7QXAA7J8 #37-#38: AVC 1080p failed to start 16 times in 17 s, a temp_video_avc
            // reload each time, after the 4K VP9 that failed to start was left with its decoder. The engine's restart releases them.
            mDecoderAvcVideoId = getVideo()?.videoId
            failure.action("release_decoders")
            showMessage = false
        } else if (type == PlayerEngineEventListener.ERROR_TYPE_RENDERER && rendererIndex == PlayerEngineEventListener.RENDERER_INDEX_VIDEO) {
            failure.action("temp_video_avc")
            getPlayerData().setTempVideoFormat(FormatItem.VIDEO_FHD_AVC_30)
            // Through the reload asked for below too, which clears the temp formats (see onNewVideo): without it the reload played the
            // same format again, and failed the same way. MZX5291X #84-#86: 24 reloads of a VP9 4K30 the decoder had no memory for, in
            // a minute; HYWXH932 #1-#3: 9 of an AV1 720p30 with no AV1 decoder.
            mVideoFallback = FormatItem.VIDEO_FHD_AVC_30
            if (getPlayerTweaksData().isSWDecoderForced()) {
                failure.action("disable_sw_decoder")
                getPlayerTweaksData().setSWDecoderForced(false)
            } else {
                restartEngine = false
            }
        } else if (type == PlayerEngineEventListener.ERROR_TYPE_RENDERER && error is AudioSink.InitializationException) {
            // Whose refusal it is, why, and whether the device would take another config (see AudioOutputProbe)
            val refusal = error
            val refusalFormat = refusal.format
            val audioOutput = AudioOutputProbe.probe(
                getContext(),
                if (refusalFormat != null) refusalFormat.sampleRate else 0,
                if (refusalFormat != null) refusalFormat.channelCount else 0, 0
            )
            failure.detail("audioOutput", audioOutput)
            // Told the device's at its first refusal (see getDeviceRefusalSign), null when it may be the app's own
            val deviceRefusal = if (!mIsAudioRefusedByDevice && AudioTrackCounts.getOpen() == 0) getDeviceRefusalSign(audioOutput) else null
            failure.detail("deviceAudioRefusal", deviceRefusal)

            // The device refused a new AudioTrack even after DefaultAudioSink retried (see AudioTrackInitRetry). Once, it can be the
            // app's own: a seek briefly holds two tracks. The format plays fine, so don't save another one. A reload frees the old
            // track; if this video keeps failing, restart the engine to free everything the player holds. Refused by the device
            // already (see applyDeviceAudioRefusal), a reload is no use.
            if (++mAudioInitErrorCount == 1 && !mIsAudioRefusedByDevice && deviceRefusal == null) {
                failure.action("audio_reload")
                restartEngine = false
                showMessage = false
            } else if (mAudioInitErrorCount == 1 && deviceRefusal != null) {
                // The device's at its first refusal, with none of the app's tracks open: no reload, nor another format, helps. GCGHXXNM #1
                // and 5P95ZQRE #1 each took a reload refused the same 1.7-1.9 s later before the user was told.
                restartDelayMs = applyDeviceAudioRefusal(failure)
                showMessage = false
            } else {
                // Or the device refuses this audio config (e.g. passthrough): go on with AAC until another video opens
                val audioFormat = getPlayer()?.getAudioFormat()
                val fallback = applyAudioFallback(audioFormat?.track?.format)
                failure.action("audio_fallback:" + getFallbackName(fallback))

                // The format's on the device, as its fallback says: its stream is marked failed (see markFailedStream)
                if (fallback != null) {
                    FormatAttempts.onStreamFailed(false)
                }

                if (fallback == null && AudioTrackCounts.getOpen() == 0) {
                    restartDelayMs = applyDeviceAudioRefusal(failure)
                    showMessage = false
                } else if (fallback == null && mAudioInitErrorCount > MAX_AUDIO_INIT_RESTARTS && getVideo() != null) {
                    // Nothing left to change, and refused again: each restart waits longer for the device to have room for a track
                    // (FARAJV5R #17–#35: 40 restarts a minute for 10 minutes). Told once.
                    restartDelayMs = mAudioInitRetries.next(getVideo()?.videoId)
                    showMessage = mAudioInitRetries.getCount(getVideo()?.videoId) == 1
                }
            }
        } else if (type == PlayerEngineEventListener.ERROR_TYPE_RENDERER && isAudioOutputGone(error)) {
            // The AudioTrack died under the player: its output went away (see #isAudioOutputGone). The output's, not the stream's: a
            // new track on the output there now, the formats kept. QNXHB8CA #1: "AudioTrack write failed: -6" as the TV dropped its HDMI
            // sink (the media output the built-in speaker, the player made again around it as the TV went off and on), and
            // audio_hq_mp4a saved AAC over the user's Opus 160k for good, on a device that had played Opus 293 times.
            failure.action("audio_reload")
            restartEngine = false
            showMessage = false
        } else if (type == PlayerEngineEventListener.ERROR_TYPE_RENDERER && rendererIndex == PlayerEngineEventListener.RENDERER_INDEX_AUDIO) {
            // For this video only, not the user's format: saved, one failed write left AAC in the settings for good (QNXHB8CA #1, a
            // dead track as above). Through the reload asked for below too, as the video's fallback is (see temp_video_avc).
            // W1PJ6SBR #24, #25: an AC-3 track's write failed, and again 7 s later on the reload of the same video.
            failure.action("audio_hq_mp4a")
            mAudioFallback = FormatItem.AUDIO_HQ_MP4A
            getPlayerData().setTempAudioFormat(FormatItem.AUDIO_HQ_MP4A)
            restartEngine = false
        } else if (error is MediaCodecDecoderException) {
            // The decoder failed even after the renderer re-initialized it. A restart may be enough, but once the video fails again it
            // goes on with a format most devices decode, until another video opens. The saved formats stay.
            if (++mDecoderErrorCount > 1) {
                failure.action(
                    "decoder_fallback:" + getFallbackName(
                        applyDecoderErrorFallback(
                            error,
                            if (rendererIndex == PlayerEngineEventListener.RENDERER_INDEX_VIDEO) C.TRACK_TYPE_VIDEO else C.TRACK_TYPE_AUDIO
                        )
                    )
                )
            }
        } else if (type == PlayerEngineEventListener.ERROR_TYPE_UNEXPECTED) {
            if (error is NullPointerException) {
                // SABR extractor throws NPE on subtitle error
                // NOTE: the engine should be restarted
                // Off for the video only, and only when they're on: any NPE turned them off in the settings for good, the subtitles per
                // channel with them, whether they were on or not
                if (isSubtitlesEnabled()) {
                    failure.action("disable_subtitles_for_video")
                    disableSubtitlesForVideo()
                }
            } else if (Helpers.startsWithAny(errorContent, "Buffer too small") && applyInputSizeRaise(errorContent, failure)) {
                // IllegalStateException: Buffer too small (5242880 < 7208383): room for the sample, the engine restarted with it
                Log.d(TAG, "Input buffer too small: the decoder configured again with room for the sample")
            } else if (Helpers.startsWithAny(
                    errorContent,
                    "Buffer too small", "Invalid to call at Released state; only valid in executing state"
                )
            ) {
                // IllegalStateException: Buffer too small (5242880 < 7208383)
                // NOTE: The bug. Avoid calling reloadVideo() after lowering the quality.
                // This will change current format to 'Disabled'. Do restartEngine() instead.
                failure.action("lower_quality")
                lowerVideoQuality() // NOTE: restart engine required
            }
        }

        if (showMessage) {
            MessageHelpers.showLongMessage(getContext(), errorMessage)
            getPlayer()?.setTitle(errorShown)
        }

        if (restartEngine) {
            failure.action(delayed("restart_engine", restartDelayMs))
            mVideoLoaderController?.restartEngine(restartDelayMs.toInt(), failure.kind)
        } else {
            // Need at least to reload the video because the player becomes idle after error
            failure.action("reload_video")
            mVideoLoaderController?.reloadVideo(failure.kind)
        }
    }

    /**
     * The video format playing is AVC (H.264): the one the decoder fallback goes to (see temp_video_avc)
     */
    private fun isVideoAvc(): Boolean {
        val player = getPlayer()
        val video = player?.getVideoFormat()
        val format: Format? = video?.track?.format

        return format != null && (MimeTypes.VIDEO_H264 == format.sampleMimeType || format.codecs != null && format.codecs!!.startsWith("avc"))
    }

    @SuppressLint("StringFormatMatches")
    private fun getErrorTitle(type: Int, rendererIndex: Int, error: Throwable?): String {
        when (type) {
            // Some ciphered data could be outdated.
            // Might happen when the app wasn't used quite a long time.
            PlayerEngineEventListener.ERROR_TYPE_SOURCE -> {
                val msgResId = when (rendererIndex) {
                    PlayerEngineEventListener.RENDERER_INDEX_VIDEO -> R.string.msg_player_error_video_source
                    PlayerEngineEventListener.RENDERER_INDEX_AUDIO -> R.string.msg_player_error_audio_source
                    PlayerEngineEventListener.RENDERER_INDEX_SUBTITLE -> R.string.msg_player_error_subtitle_source
                    else -> R.string.unknown_source_error
                }
                return getContext()!!.getString(msgResId)
            }
            PlayerEngineEventListener.ERROR_TYPE_RENDERER -> {
                if (error is AudioSink.InitializationException) {
                    // Rarely a format problem (see applyEngineErrorAction)
                    return getContext()!!.getString(R.string.msg_player_error, type)
                }
                val msgResId = when (rendererIndex) {
                    PlayerEngineEventListener.RENDERER_INDEX_VIDEO -> R.string.msg_player_error_video_renderer
                    PlayerEngineEventListener.RENDERER_INDEX_AUDIO -> R.string.msg_player_error_audio_renderer
                    PlayerEngineEventListener.RENDERER_INDEX_SUBTITLE -> R.string.msg_player_error_subtitle_renderer
                    else -> R.string.unknown_renderer_error
                }
                return getContext()!!.getString(msgResId)
            }
            PlayerEngineEventListener.ERROR_TYPE_UNEXPECTED -> return getContext()!!.getString(R.string.player_unexpected_error)
            else -> return getContext()!!.getString(R.string.msg_player_error, type)
        }
    }

    fun runFormatErrorAction(error: Throwable) {
        if (getPlayer() == null) {
            return
        }

        val video = getVideo()
        val attempts = if (video != null) ClientAttempts.get(video.videoId) else null
        val unplayable = getUnplayable(attempts)
        val failure = newFailure(if (unplayable != null) PlayerFailure.KIND_UNPLAYABLE else PlayerFailure.KIND_FORMAT_ERROR)
            .clientAttempts(attempts)

        // Every client said it can't be played: the error is only that no formats came ("fromNullable result is null"), and it said
        // nothing the playability doesn't (19 of 8E1WXX00's 31 failures, a chain of members-only videos). Not recorded as one.
        if (unplayable == null || !isEmptyResult(error)) {
            failure.error(error)
        }

        // The start ends at the failed fetch, not when the user leaves (see VideoStarts#onFormatsFailed)
        if (video != null) {
            VideoStarts.onFormatsFailed(video.videoId, unplayable != null)
        }

        try {
            if (unplayable != null) {
                failure.playability(unplayable.status, unplayable.reason)
                runUnplayableAction(unplayable, getLastingCause(attempts, getPlayedClient(getVideo())), failure)
            } else {
                runFormatErrorAction(error, attempts, failure)
            }
        } finally {
            failure.record()
        }
    }

    /**
     * The fetch of the formats gave none: RxHelper's error for a null result, which tells nothing of why
     */
    private fun isEmptyResult(@Nullable error: Throwable?): Boolean =
        error != null && Helpers.containsAny(error.message, "fromNullable result is null")

    /**
     * Every client that answered said the video can't be played: the first one's why. One that couldn't connect (see
     * ClientAttempts.Attempt#connectionError) answered nothing, e.g. its poToken's request to another host failed (N888ND4C #25-#36: four
     * TV clients said the video is blocked in the country, and WEB's poToken failing TLS to www.google.com made it a network failure,
     * reloaded every 2-30 s). Null when one gave formats or failed some other way, or none answered (e.g. no network).
     */
    /**
     * Why it won't play in a while either, null when it may: a client said only the channel's members watch it (see
     * ClientAttempts.Attempt#members), and the account isn't one; one refused it for the viewer's age (see #ageGated: every client
     * asked for a sign-in did so for the age, 6ABPRYGH); or each one said it's gone (status ERROR, e.g. removed by the uploader or
     * private, BG2Y27G3); or each one said it can't be played (status UNPLAYABLE) or it's gone, every client tried answering so
     * (6BX0H5B1 #109: "This live stream recording is not available" on 9 clients, ERROR on WEB_EMBED and GEO, all 11 asked again every
     * 30 s); or each one asked for a sign-in, the client a video played on minutes ago too (see isSignInRefusedByPlayingClient). A bot
     * check (a sign-in asked for not for the age, of every video) or an upcoming stream isn't one of them, nor an UNPLAYABLE while a
     * client tried didn't answer (e.g. it couldn't connect, N888ND4C #25-#36): that one may play it.
     *
     * @param playedClient the client a video played on lately (see getPlayedClient), null for none
     */
    /**
     * The client another video played on last, if it began to within PLAYED_CLIENT_MS: null for none. Not the video's own: one that
     * played and is refused now (e.g. its reload's fetch, an hour on) was refused for the session, not for what it is.
     */
    @Nullable
    private fun getPlayedClient(@Nullable video: Video?): String? {
        if (mPlayedClient == null || video == null || Helpers.equals(video.videoId, mPlayedVideoId)) {
            return null
        }

        return if (SystemClock.elapsedRealtime() - mPlayedMs <= PLAYED_CLIENT_MS) mPlayedClient else null
    }

    /**
     * Its reason is shown, and it's tried again in a while: each second asked every client again (about 20 requests a second).
     * One that won't play in a while either isn't tried again (see getLastingCause): 6ABPRYGH's age-restricted ones asked 10 clients
     * again every 30 s, as did BG2Y27G3's removed one. The next video plays when it came next (autoplay, the Next button, see
     * VideoLoaderController.skipMembersVideo). Its reason shows till then: what's next may be known only once its metadata loaded. A
     * members' one is remembered (see MembersVideos).
     *
     * @param lastingCause why it won't play in a while either, null when it may (see getLastingCause)
     */
    private fun runUnplayableAction(unplayable: ClientAttempts.Attempt, @Nullable lastingCause: String?, failure: PlayerFailure) {
        if (isEmbedPlayer()) {
            failure.action("finish_embed")
            getPlayer()?.finish()
            return
        }

        val reason = unplayable.reason ?: unplayable.status
        Log.e(TAG, String.format("Unplayable on every client: %s", reason))

        if (reason != null) {
            getPlayer()?.setTitle(reason)
        }

        val player = getPlayer()
        player?.showProgressBar(false)
        // The reason is the title, seen only with the controls: up, or the screen stays black. Nothing plays, so they don't hide
        player?.showOverlay(true)

        if (lastingCause != null) {
            val video = getVideo()

            if (video != null) {
                if (LASTING_MEMBERS == lastingCause) {
                    MembersVideos.add(video.videoId)
                }

                // The reason stays the title when its metadata loads (see below, VideoLoaderController.skipMembersVideo)
                video.syncUnplayable(reason)
            }

            if (mVideoLoaderController?.skipMembersVideo(video) == true) {
                failure.action(lastingCause + "_next")
                return
            }

            failure.action(lastingCause + "_stay")
            // Its suggestions, and the next video of the Next button, come with its metadata: that loads once a video plays (see
            // SuggestionsController.onVideoLoaded)
            val suggestions = getController(SuggestionsController::class.java)

            if (suggestions != null && video != null) {
                suggestions.loadSuggestions(video)
            }

            return
        }

        failure.action("reload_video_" + UNPLAYABLE_RELOAD_MS / 1_000 + "s")
        mVideoLoaderController?.reloadVideo(UNPLAYABLE_RELOAD_MS.toInt(), failure.kind)
    }

    /**
     * @param attempts of the fetch that failed, each client's (see ClientAttempts)
     */
    private fun runFormatErrorAction(error: Throwable, @Nullable attempts: List<ClientAttempts.Attempt>?, failure: PlayerFailure) {
        if (isEmbedPlayer()) {
            failure.action("finish_embed")
            getPlayer()?.finish()
            return
        }

        val message = error.message
        val className = error.javaClass.simpleName
        val fullMsg = String.format("loadFormatInfo error: %s: %s", className, Utils.getStackTraceAsString(error))
        Log.e(TAG, fullMsg)
        val videoId = getVideo()?.videoId
        // Told by the failures themselves, not by what failed before: the fetch's error didn't connect or got no answer (e.g. FARAJV5R
        // #55: something else answered for youtube.com), or every client's attempt didn't (a refused one gives no exception, see
        // RetrofitHelper#takeConnectException). The poToken's WebView keeps what its request failed with (see
        // PoTokenWebView#keepInitError): a broken WebView isn't one that couldn't connect. Another client wouldn't help. Not when a client
        // answered: YouTube was reached, and what failed to connect was another host (e.g. www.google.com, a poToken's, N888ND4C #25-#36).
        val isNetworkDown = (LoadErrors.isConnectionError(error) && !hasAnyAnswer(attempts)) || isEveryAttemptUnconnected(attempts)

        if (!Helpers.containsAny(message, "fromNullable result is null")) {
            // Why, and the host of the server it failed with (see ErrorMessages#describe), e.g. "loadFormatInfo error: timed out
            // (www.youtube.com)": the stack trace shown named a host only when its message had a URL. The log has the trace.
            val shownMsg = "loadFormatInfo error: " + ErrorMessages.describe(error)

            // Once a run, not each time it's tried again (a stack trace a second for 15 minutes)
            if (mFetchRetries.getCount(videoId) == 0) {
                MessageHelpers.showLongMessage(getContext(), shownMsg)
            }

            getPlayer()?.setTitle(shownMsg)
        }

        // A name that didn't resolve ("No address associated with hostname") is one of these, as the network's: the DNS isn't switched
        // to IPv4 and the app restarted for it anymore. Every DNS type ends in the system's lookup, which had just failed (IPv4 is the
        // system's, its addresses reordered; Google's falls back to it), and the DNS is read at each lookup.
        if (isNetworkDown) {
            failure.action("network_wait")
            undoStallClientSwitch(failure)
            waitForNetwork()
            reloadLater(failure, mFetchRetries.next(videoId))
        } else if (Helpers.containsAny(message, "Unexpected token", "Syntax error", "invalid argument") || // temporal fix
            Helpers.equalsAny(className, "PoTokenException", "BadWebViewException")
        ) {
            failure.action(switchNextClient()).action("reload_video")
            mVideoLoaderController?.reloadVideo(failure.kind)
        } else if (Helpers.containsAny(message, "is not defined")) {
            failure.action("invalidate_cache").action("reload_video")
            YouTubeServiceManager.instance().invalidateCache()
            mVideoLoaderController?.reloadVideo(failure.kind)
        } else {
            Log.e(TAG, "Probably no internet connection")
            reloadLater(failure, mFetchRetries.next(videoId))
        }
    }

    /**
     * Each client tried failed on its connection (see ClientAttempts.Attempt#connectionError): none got an answer
     */
    private fun isEveryAttemptUnconnected(@Nullable attempts: List<ClientAttempts.Attempt>?): Boolean {
        if (attempts == null || attempts.isEmpty()) {
            return false
        }

        for (attempt in attempts) {
            if (attempt.connectionError == null) {
                return false
            }
        }

        return true
    }

    /**
     * The video loaded again, after the wait (see RetryBackoff), unless it plays before (see onPlay)
     */
    private fun reloadLater(failure: PlayerFailure, delayMs: Long) {
        failure.action(delayed("reload_video", delayMs))
        mVideoLoaderController?.reloadVideoAfterWait(delayMs.toInt(), failure.kind)
    }

    /**
     * For the failure's actions: e.g. "reload_video", "reload_video_4s" for a wait longer than the usual one (see RETRY_MS)
     */
    private fun delayed(action: String, delayMs: Long): String =
        if (delayMs > RETRY_MS) action + "_" + delayMs / 1_000 + "s" else action

    /**
     * Bad idea. Faster source is different among devices
     *
     * @return it wasn't on
     */
    private fun enableFasterDataSource(): Boolean {
        if (isFasterDataSourceEnabled()) {
            return false
        }

        getPlayerTweaksData().setPlayerDataSource(Utils.getFasterDataSource())

        return true
    }

    /**
     * Bad idea. Faster source is different among devices
     */
    private fun isFasterDataSourceEnabled(): Boolean {
        val fasterDataSource = Utils.getFasterDataSource()
        return getPlayerTweaksData().getPlayerDataSource() == fasterDataSource
    }

    private fun isSubtitlesEnabled(): Boolean {
        val player = getPlayer()
        return player != null && FormatItem.SUBTITLE_NONE != player.getSubtitleFormat()
    }

    /**
     * Off for the video only: a 429 (too many requests) or a 500 is their server's, for now. They were turned off in the settings, and
     * one rate limit left the user without subtitles from then on. Its reloads play without them (see
     * VideoStateController#restoreSubtitleFormat), the next video with the user's.
     */
    private fun disableSubtitlesForVideo() {
        getPlayerData().setSubtitlesOffFor(getVideo()?.videoId)

        getPlayer()?.setFormat(FormatItem.SUBTITLE_NONE)
    }

    /**
     * A subtitle load failed with an HTTP 429, 500, 502, 503 or 504 (see ExoPlayerController#onHttpError), recorded after: they're off
     * for the video now, in the player that plays (see disableSubtitlesForVideo), and the user is told once. ExoPlayer tried the load
     * again every ~5.4 s while the player was ready (the text renderer is always ready), and the next buffering (a seek, a SponsorBlock
     * skip, an audio pick) made it fatal: EQ82C19S's timedtext answered 429 219 times in 23 min, 5BNBH1NN's 108 times, with 5 reloads
     * and starts of 10-34 s. Not again when they're off already (e.g. a load in flight when they were turned off).
     */
    override fun onSubtitleLoadError(failure: PlayerFailure, responseCode: Int) {
        val video = getVideo()

        if (video == null || !isSubtitlesEnabled()) {
            return
        }

        val subtitles = getPlayer()?.getSubtitleFormat()
        val isTranslated = subtitles != null && SubtitleTrack.isAuto(subtitles.language)
        // Whether YouTube's translation was refused, or the captions themselves
        failure.detail("subtitlesTranslated", isTranslated)
        val original = if (isTranslated && responseCode == 429) findOriginalSubtitles() else null

        // Looked for: what was found, or that none was, and how many tracks the video offers. AX2YDTBM #1-#3 were turned off three times,
        // nothing saying whether the video had no captions of its own or the lookup missed them.
        if (isTranslated && responseCode == 429) {
            val offered = getPlayer()?.getSubtitleFormats()
            failure.detail("originalSubtitles", if (original != null) original.language else "none")
            failure.detail("subtitleTracks", offered?.size ?: 0)
        }

        if (original != null) {
            // The translation's rate limit, not the captions': the ones it translates, for the video. MZX5291X, E9VB38VG and 20TP218P
            // asked for auto-translated subtitles, refused with 429 on many videos, and had none on them since 32.80.9.
            failure.action("original_subtitles")
            getPlayer()?.setFormat(original)
            tellSubtitlesOriginal(video)
            return
        }

        failure.action("disable_subtitles_for_video")
        disableSubtitlesForVideo()
        tellSubtitlesOff(video)
    }

    /**
     * The video's subtitles that aren't a translation (see SubtitleTrack#isAuto), the first offered: YouTube lists a video's own captions
     * before the translations of them. Null for none.
     */
    @Nullable
    private fun findOriginalSubtitles(): FormatItem? {
        val formats = getPlayer()?.getSubtitleFormats() ?: return null

        for (format in formats) {
            if (format != null && FormatItem.SUBTITLE_NONE != format && format.language != null
                && !SubtitleTrack.isAuto(format.language)
            ) {
                return format
            }
        }

        return null
    }

    /**
     * The user is told the subtitles shown are the original ones (see onSubtitleLoadError), once a video
     */
    private fun tellSubtitlesOriginal(@Nullable video: Video?) {
        if (video == null || isEmbedPlayer() || Helpers.equals(video.videoId, mSubtitlesOffToldVideoId)) {
            return
        }

        mSubtitlesOffToldVideoId = video.videoId
        MessageHelpers.showLongMessage(getContext(), R.string.msg_subtitles_original_for_video)
    }

    /**
     * The user is told the subtitles are off for the video (see disableSubtitlesForVideo), once a video: off without a word, they came
     * back, most likely by the user's CC button, and failed again (EQ82C19S: 86 s, 4 min and 13 s after each of three). Not in a card's
     * preview.
     */
    private fun tellSubtitlesOff(@Nullable video: Video?) {
        if (video == null || isEmbedPlayer() || Helpers.equals(video.videoId, mSubtitlesOffToldVideoId)) {
            return
        }

        mSubtitlesOffToldVideoId = video.videoId
        MessageHelpers.showLongMessage(getContext(), R.string.msg_subtitles_off_for_video)
    }

    private fun isStreamEnded(): Boolean {
        val player = getPlayer() ?: return false
        val video = getVideo() ?: return false

        return video.isLiveEnd && player.getDurationMs() > 0
                && player.getDurationMs() - player.getPositionMs() < STREAM_END_THRESHOLD_MS
    }

    /**
     * A live stream stalls, or fails to load, close to the end of its timeline: it may have ended while it played. Its metadata knows
     * (see Video#sync): that is read at the first and a minute after, while the fix below goes on. A stream the server calls live
     * isn't touched. Once its stream ended, its reloads load segments past the end that 404 and stall again, 7 failures and 3 minutes in
     * FVNAAYZD #29–#35, and what the video's metadata said was only read again once a reload had loaded it, as in #9 and #10 (21 s).
     * Checked as it buffers too, before a stall is called (see checkLiveHeadEnd).
     *
     * @param failure of the stall or the error, null for a check as it buffers
     */
    private fun checkLiveEnd(@Nullable failure: PlayerFailure?) {
        val video = getVideo()
        val player = getPlayer()

        if (video == null || player == null || !video.isLive || video.isLiveEnd) {
            return
        }

        val durationMs = player.getDurationMs()

        // A live stream stalling at its head is a connection's, not an end: only the last minutes of its timeline are checked
        if (durationMs <= 0 || durationMs - player.getPositionMs() >= STREAM_END_THRESHOLD_MS) {
            return
        }

        val nowMs = SystemClock.elapsedRealtime()

        val isCheckedLately = Helpers.equals(video.videoId, mLiveEndCheckVideoId) && nowMs - mLiveEndCheckTimeMs < LIVE_END_CHECK_MS

        // Checked as it buffered, the stall's check is made all the same, once: the metadata says it ended some time after the media
        // stops (RFH1606Q #109: at the 20 s stall), and the early "live" would have put the next check off a minute
        if (isCheckedLately && !(failure != null && mIsLiveEndCheckEarly)) {
            // Checked lately: the metadata said it's live, or hasn't come yet
            if (failure != null) {
                failure.detail("liveEndCheckedMsAgo", nowMs - mLiveEndCheckTimeMs)
            }

            return
        }

        mLiveEndCheckVideoId = video.videoId
        mLiveEndCheckTimeMs = nowMs
        mIsLiveEndCheckEarly = failure == null

        if (failure != null) {
            failure.action("live_end_check")
        } else {
            Log.d(TAG, "A live stream buffers near its end, its server waiting for the head: its end is checked")
        }

        loadMetadata(video) { metadata -> onLiveEndChecked(video, metadata) }
    }

    /**
     * Not the player's own metadata load: a test's
     */
    open fun loadMetadata(video: Video, onMetadata: MediaServiceManager.OnMetadata) {
        // A load of its own: MediaServiceManager's are one at a time, a check as it buffers would drop a video menu's (e.g. a like's),
        // and a menu opened would drop the check
        RxHelper.disposeActions(mLiveEndMetadataAction)
        val service = YouTubeServiceManager.instance().getMediaItemService()
        val mediaItem = video.mediaItem
        val observable: Observable<MediaItemMetadata> = if (mediaItem != null) service.getMetadataObserve(mediaItem)
        else service.getMetadataObserve(video.videoId, video.getPlaylistId(), video.playlistIndex, video.playlistParams)
        mLiveEndMetadataAction = observable.subscribe(
            { metadata -> onMetadata.onMetadata(metadata) },
            { error -> Log.e(TAG, String.format("The live end's metadata: %s", error.message)) }
        )
    }

    /**
     * The metadata of a live stream that stalled near its end (see checkLiveEnd): not live any more, it ended, and the reload asked for
     * is of a stream with nothing left to play
     */
    private fun onLiveEndChecked(video: Video, @Nullable metadata: MediaItemMetadata?) {
        if (metadata == null || metadata.isLive || getVideo() !== video) {
            return
        }

        video.isLiveEnd = true
        Log.d(TAG, "The live stream ended: " + video.videoId)

        mVideoLoaderController?.cancelPendingFixes()

        getMainController()?.onPlayEnd()
    }

    /**
     * A video (not a live stream) that played, stalled or failed at its end: it ended. One that never played is stuck at its start
     *
     * @param thresholdMs what's left of it at most: of a short video, a tenth of it, VIDEO_END_THRESHOLD_MS at least (a 6 s clip that
     *                    failed 1.5 s in hasn't ended)
     */
    private fun isAtVideoEnd(thresholdMs: Long): Boolean {
        val player = getPlayer() ?: return false
        val video = getVideo() ?: return false

        if (video.isLive || !mBufferingDetector.isPlayable()) {
            return false
        }

        val durationMs = player.getDurationMs()
        val endMs = Math.max(VIDEO_END_THRESHOLD_MS, Math.min(thresholdMs, durationMs / 10))

        return durationMs > 0 && durationMs - player.getPositionMs() < endMs
    }

    /**
     * The server holds back the media for the attestation (see isAttestationPending): pending past its grace period, or the video's
     * wall lap goes on (see countWallSwitch), a reload's pending being new. Within the grace period it still sends: what fails then
     * isn't the wall, and a switch would be for every video after it, IOS's being always pending (PENDING_MISSING).
     */
    private fun isAtAttestationWall(): Boolean {
        val video = getVideo()
        val videoId = video?.videoId

        if (videoId == null || !isAttestationPending()) {
            return false
        }

        val isInLap = videoId == mWallVideoId && SystemClock.elapsedRealtime() - mWallSwitchMs <= WALL_LAP_GAP_MS

        return isInLap || ProtectionStatuses.getPendingMs(videoId, mSourceChangedMs) >= ATTESTATION_GRACE_MS
    }

    /**
     * The video streams over SABR, and the server's last word on its poToken, since the source opened, is that the attestation is
     * pending (see ProtectionStatuses). Over another protocol, or told before, that word was of a stream before (e.g. the client
     * switched to VISIONOS's DASH, or to another SABR client whose requests got no answer yet).
     */
    private fun isAttestationPending(): Boolean {
        val video = getVideo()

        return video != null && PlayerFailure.PROTOCOL_SABR == mVideoLoaderController?.getFormatProtocol()
                && ProtectionStatuses.isAttestationPending(video.videoId, mSourceChangedMs)
    }

    private fun isOfflineVideo(): Boolean {
        val video = getVideo() ?: return false
        if (getPlayer() == null) {
            return false
        }

        return !video.isLive && !video.isLiveEnd
    }

    /**
     * A live stream played LIVE_BEHIND_HEAD_MS or more behind the end of its window, its server not telling of a wait for the head lately
     * (see LiveHeadWaits): what it loads is there already
     */
    private fun isLiveBehindHead(): Boolean {
        val player = getPlayer() ?: return false
        val video = getVideo() ?: return false

        if (!video.isLive || video.isLiveEnd) {
            return false
        }

        val durationMs = player.getDurationMs()
        val positionMs = player.getPositionMs()

        return durationMs > 0 && positionMs >= 0 && durationMs - positionMs >= LIVE_BEHIND_HEAD_MS
                && LiveHeadWaits.countWithin(LIVE_HEAD_WAIT_WINDOW_MS) == 0
    }

    /**
     * NOTE: Applied with restartEngine(). reloadVideo() resets the temp formats, so a reload of the same video applies it again
     * (see onNewVideo).
     */
    private fun applyDecoderErrorFallback(error: MediaCodecDecoderException, trackType: Int): FormatItem? {
        var fallback: FormatItem? = null

        // Media3's decoder error carries no format: the fallback is picked from the track type alone.
        if (trackType == C.TRACK_TYPE_VIDEO) {
            fallback = DecoderErrorFallback.getVideoFormat(null)

            if (fallback != null) {
                mVideoFallback = fallback
                getPlayerData().setTempVideoFormat(fallback)
            }
        } else if (trackType == C.TRACK_TYPE_AUDIO) {
            fallback = applyAudioFallback(null)
        }

        // Null: nothing left to fall back to, the restart is all there is
        Log.e(TAG, String.format("Decoder error fallback: %s", fallback?.track?.format))

        return fallback
    }

    /**
     * AAC in the language of the failed track for the video in mDecoderErrorVideoId, unless the failed format is AAC already.<br/>
     * NOTE: Applied with restartEngine() (see applyDecoderErrorFallback).
     */
    private fun applyAudioFallback(failed: Format?): FormatItem? {
        val audioFormat = getPlayerData().getFormat(FormatItem.TYPE_AUDIO)
        // The language of the failed track: the format picked for this video isn't saved
        val language = if (failed != null && failed.language != null) failed.language
        else if (audioFormat != null) audioFormat.language else null
        val fallback = DecoderErrorFallback.getAudioFormat(failed, language)

        if (fallback != null) {
            mAudioFallback = fallback
            getPlayerData().setTempAudioFormat(fallback)
        }

        return fallback
    }

    /**
     * Refused again with no AudioTrack of the app's open, and no other audio format to try: it's the device's, not the app's memory.
     * A Shield refused every 44.1 kHz track for 20 minutes and more, a new process's first one too, and played again only once the
     * device was restarted (FARAJV5R #40–#41: a process 110 s old, the device booted at 07:53:57; #104: booted 23 s after it;
     * 9M6NBWN7: a process 18.7 s old). No restart of the player helps: the user is told once to restart the device, and it's tried
     * again with a wait growing across the videos, till a video's sound plays.
     *
     * @return the wait before the engine is restarted
     */
    private fun applyDeviceAudioRefusal(failure: PlayerFailure): Long {
        failure.action("device_audio_refused")

        if (!mIsAudioRefusedByDevice) {
            mIsAudioRefusedByDevice = true
            MessageHelpers.showLongMessage(getContext(), R.string.msg_device_refuses_audio)
        }

        val player = getPlayer()
        val context = getContext()
        if (player != null && context != null) {
            // In place of the error's title: what the user can do about it
            player.setTitle(context.getString(R.string.msg_device_refuses_audio))
        }

        return mDeviceAudioRetries.next(DEVICE_AUDIO_RETRY_KEY)
    }

    /**
     * Why an AudioTrack refused with none of the app's open is the device's at its first refusal (see applyEngineErrorAction): "probe"
     * when the probe's own tracks were all refused too, every rate, config and output it tried (see AudioOutputProbe); "boot" when the
     * device refused one before this one since it booted, and none was built since (see AudioTracksSinceBoot), e.g. in the app's
     * process before. Null for neither: once, it may be the app's own (a seek briefly holds two tracks). GCGHXXNM #1: the probe refused
     * 44.1 kHz, 48 kHz, the player's config, low-latency and float with 0 tracks of the app's open; 5P95ZQRE #1: a new process's first
     * track, refused in the boot GCGHXXNM's were, 247 built before the boot's first refusal and none since.
     */
    @Nullable
    private fun getDeviceRefusalSign(@Nullable audioOutput: JSONObject?): String? {
        if (isEveryProbeTrackRefused(audioOutput)) {
            return "probe"
        }

        return if (isRefusedSinceBoot()) "boot" else null
    }

    /**
     * Each track the probe tried was refused (see AudioOutputProbe#probe: "track44100", "trackAsPlayer"…), and it tried one at least.
     * False for a probe that failed on its way (its "error"): what it would have told isn't known.
     */
    private fun isEveryProbeTrackRefused(@Nullable audioOutput: JSONObject?): Boolean {
        if (audioOutput == null || audioOutput.has("error")) {
            return false
        }

        var refused = 0
        val keys = audioOutput.keys()

        while (keys.hasNext()) {
            val key = keys.next()

            if (!key.startsWith("track")) {
                continue
            }

            if ("refused" != audioOutput.optString(key)) {
                return false
            }

            refused++
        }

        return refused > 0
    }

    /**
     * The device refused an AudioTrack before this one since it booted, whatever the app's process, and none was built since the first
     * of them (see AudioTracksSinceBoot#build). This one is counted already: the player is told of it after (see AudioTrackCounts#onFailed).
     */
    private fun isRefusedSinceBoot(): Boolean {
        return try {
            val counts = AudioTracksSinceBoot.build()

            counts != null && counts.optLong("failed") >= 2 && !counts.isNull("builtBeforeFirstFailure")
                    && counts.optLong("built") == counts.optLong("builtBeforeFirstFailure")
        } catch (e: JSONException) {
            false
        }
    }

    /**
     * For the failure's actions, e.g. "avc1"
     */
    private fun getFallbackName(fallback: FormatItem?): String {
        val format: Format? = fallback?.track?.format

        return if (format == null) "none" else format.codecs ?: format.sampleMimeType.toString()
    }

    /**
     * The video, where the player is at, its formats and where they're from
     */
    private fun newFailure(kind: String): PlayerFailure {
        val video = getVideo()
        val failure = PlayerFailure.create(getContext(), kind).video(video).embed(isEmbedPlayer())

        if (video == null) {
            // None at hand, e.g. the player is gone: the one the formats tried are of (DMQEWB9B #1 had no video ID at all)
            failure.videoId(FormatAttempts.getVideoId())
        }

        val videoLoaderController = mVideoLoaderController
        if (videoLoaderController != null) {
            failure.source(videoLoaderController.getFormatClient(), videoLoaderController.getFormatProtocol())
            videoLoaderController.addPickedClient(failure)
        }

        val player = getPlayer()
        if (player != null) {
            failure.playback(player.getPositionMs(), player.getDurationMs(), mBufferingDetector.isPlayable())

            try {
                // The player's are the video before's till this one's reached it (e.g. its fetch failed)
                if (mVideoLoaderController == null || mVideoLoaderController?.isFormatOfVideo() == true) {
                    failure.formats(player.getVideoFormat(), player.getAudioFormat())
                }
            } catch (e: RuntimeException) {
                // The engine may be released already: the fix goes on without them
                Log.e(TAG, String.format("Can't read the formats of the failure: %s", e.message))
            }
        }

        return failure
    }

    private fun reapplyDecoderErrorFallback() {
        mVideoFallback?.let { getPlayerData().setTempVideoFormat(it) }
        mAudioFallback?.let { getPlayerData().setTempAudioFormat(it) }
    }

    /**
     * NOTE: The bug. Avoid calling reloadVideo() after lowering the quality.<br/>
     * This will change current format to 'Disabled'. Do reloadEngine() instead.
     */
    private fun lowerVideoQuality(): Boolean = lowerVideoFormat(Integer.MAX_VALUE) != null

    /**
     * See lowerVideoQuality(): the biggest size down that's no bigger than the one given (e.g. the display's), at once
     *
     * @param maxSize the longest side's, e.g. 1280 for 720p
     */
    private fun lowerVideoQuality(maxSize: Int): Boolean = lowerVideoFormat(maxSize) != null

    /**
     * See lowerVideoQuality(): the connection is too slow for the format (see FormatAttempts#isTooSlow), the biggest size down whose
     * bitrate it keeps up with, down to the user's minimum (see PlayerData#getMinVideoHeight), not the next size down. 38SJBX4C #1: a 4K
     * VP9 stalled at 479 kbps, was lowered to 1440p (8.9 Mbps, still ~18 times the connection), and the reload's first video chunk was
     * still loading 18.4 s in when the user left. The next size down when the bitrate it keeps up with isn't known.
     */
    private fun lowerVideoQualityToThroughput(): Boolean = lowerVideoFormatToThroughput() != null

    /**
     * See lowerVideoQualityToThroughput()
     *
     * @return the format of the size down picked, of the stream's list, null for none
     */
    @Nullable
    private fun lowerVideoFormatToThroughput(): FormatItem? = lowerVideoFormat(Integer.MAX_VALUE, FormatAttempts.getKeptUpKbps())

    /**
     * The format lowered to (see lowerVideoFormat, which keeps its limit for the video's reloads) is played in the player that plays, as
     * #applyDisplaySizeLowering does: the playback's health failures come while it plays, its engine needs no restart. Not after a long
     * stall: its player has stood for 20 s, its connections may hang, and an engine restart makes new ones.
     */
    private fun setLowerFormat(lower: FormatItem) {
        val player = getPlayer() ?: return

        // The app's, not a pick of the user's made a moment before: 0MN3HFCF #2's lowering read "user_selected"
        FormatAttempts.onSelected(FormatAttempts.REASON_LOWERED)
        PlayerCommands.onFormat(PlayerCommands.SOURCE_APP, FormatAttempts.REASON_LOWERED, lower, player.getPositionMs())
        player.setFormat(lower)
        // What it buffered so far was of the format it leaves, answered by this: the switch's own rebuffer isn't added to it.
        // 9WYQHBKT #2: a 19.1 s stall was answered by lowering the quality, and the switch's 0.9 s of buffering made the 20 s of a
        // long stall (see BufferingDetector), reloading a video that had just begun to play again.
        val isBuffering = player.getPlayWhenReady() && !player.isPlaying()
        mBufferingDetector.reset()

        if (isBuffering) {
            mBufferingDetector.onStartBuffering()
        }
    }

    /**
     * See lowerVideoQuality(int)
     *
     * @return the format of the size down picked, of the stream's list, null for none
     */
    @Nullable
    private fun lowerVideoFormat(maxSize: Int): FormatItem? = lowerVideoFormat(maxSize, -1)

    /**
     * See lowerVideoQuality(int), #lowerVideoQualityToThroughput
     *
     * @param keptUpKbps the bitrate the connection keeps up with, -1 for the next size down whatever it is
     * @return the format of the size down picked, of the stream's list, null for none
     */
    @Nullable
    private fun lowerVideoFormat(maxSize: Int, keptUpKbps: Long): FormatItem? {
        val player = getPlayer() ?: return null

        val videoFormats = player.getVideoFormats()
        val videoFormat = player.getVideoFormat() ?: return null

        val size = Math.max(videoFormat.width, videoFormat.height)
        val isByThroughput = keptUpKbps > 0
        // The user's minimum: no lowering goes below it. Before the setting, a lowering for the line's speed went down to 360p, and the
        // user who saw a 4K video go to 360p at its first stall played it at 4K by hand with no stall.
        val minHeight = getMinLoweredHeight(videoFormat)
        // 720p, or the user's minimum when higher: a step down for anything but the line's speed (e.g. a decoder's limit) stops there,
        // and one for the speed tries the same size at a lower frame rate first (see the loop below)
        val fpsFirstHeight = Math.max(MIN_LOWERED_HEIGHT, minHeight)

        if (getQualityHeight(videoFormat) <= fpsFirstHeight && !isByThroughput) {
            return null
        }

        val playingCodec = getCodecName(videoFormat)
        var lowerSize = -1
        var lower: FormatItem? = null

        if (getQualityHeight(videoFormat) <= fpsFirstHeight) {
            // At 720p or the user's minimum or below already: its own size first, at a lower frame rate (see the loop below)
            lowerSize = size
            lower = videoFormat
        } else {
            // The next size down: another codec of the same size wouldn't help. Of it, the codec playing, else the smallest (see
            // findOfSize).
            for (format in videoFormats) {
                val formatSize = Math.max(format.width, format.height)

                if (formatSize > 0 && formatSize < size && formatSize <= maxSize && formatSize > lowerSize) {
                    lowerSize = formatSize
                }
            }

            // None below the one playing: a format whose size isn't known (-1) isn't it
            if (lowerSize <= 0) {
                return null
            }

            lower = findOfSize(videoFormats, lowerSize, playingCodec)

            // Below the user's minimum (e.g. the display's size is, see applyDisplaySizeLowering)
            if (lower == null || getQualityHeight(lower) < minHeight) {
                return null
            }
        }

        var isSlower = false

        // Down to the biggest size whose bitrate the connection keeps up with. From 720p (or the user's minimum when higher) on, the same
        // size at a lower frame rate first, then the size down, the user's minimum the least: YAPGRCMY #109-#110, KWF356ZZ #8, N8TJN6Y6 #2
        // and 6EFMFJ69 #2-#3 stalled at 720p on lines too slow for it (1.5 Mbps against 720p60's 2.3), and were reloaded at 720p each
        // time. The smallest of those when none fits. One whose bitrate isn't known is kept.
        while (isByThroughput && lower != null && isBeyond(lower, keptUpKbps)) {
            if (getQualityHeight(lower) <= fpsFirstHeight) {
                val slower = findSlowerOfSize(videoFormats, lower, playingCodec)

                if (slower != null) {
                    lower = slower
                    isSlower = true
                    continue
                }
            }

            val nextSize = findNextSizeDown(videoFormats, lowerSize)
            val next = if (nextSize > 0) findOfSize(videoFormats, nextSize, playingCodec) else null

            if (next == null || getQualityHeight(next) < minHeight) {
                break
            }

            lowerSize = nextSize
            lower = next
            isSlower = false
        }

        val codec = getCodecName(lower)

        // Nothing lower than what plays (e.g. 720p at its lowest frame rate already, or nothing below it)
        if (lower == null || codec == null || lower == videoFormat) {
            return null
        }

        // A limit, as the decoder error fallback's, not the track: the track list is the stream's, and a reload makes another one. The
        // fps is a limit too, so 30 fps videos match: 60, or the lower frame rate picked at the same size.
        val fps = if (isSlower) Math.max(1, Math.round(lower.frameRate)) else 60
        val limit = ExoFormatItem.fromVideoSpec(
            String.format(Locale.US, "%d,%d,%d,%s", lower.width, lower.height, fps, codec), false
        ) ?: return null

        // This helps to persist the format between engine restart
        getPlayerData().setTempVideoFormat(limit)
        // And a reload of the video (see onNewVideo). Till another video.
        mVideoFallback = limit

        if (isByThroughput) {
            // The line's: the next videos start no higher for a while (see applyLineCap), longer on a line far below the format, and in
            // the runs after this one too (see LineCaps)
            mLineCap = limit
            mLineCapMs = SystemClock.elapsedRealtime()
            val bitrate = getBitrate(videoFormat)
            mLineCapKeepMs = if (bitrate > 0 && keptUpKbps.toDouble() < bitrate / 1_000.0 * LINE_CAP_FAR_BELOW) LINE_CAP_LONG_MS else LINE_CAP_MS
            val context = getContext()
            LineCaps.remember(
                context, String.format(Locale.US, "%d,%d,%d,%s", lower.width, lower.height, fps, codec),
                mLineCapKeepMs, if (context != null) DeviceCapabilities.getNetworkTransport(context) else null
            )
            noteLoweredForLine(videoFormat, limit)
        }

        return lower
    }

    /**
     * Another video opens within LINE_CAP_MS of a lowering for the line's speed (see lowerVideoFormat): it starts no higher than the
     * format lowered to, in the codec asked for, for this video (as a lowering, see reapplyDecoderErrorFallback). Not when what's asked
     * for is no higher, nor after the user picked a format in the player. 2M97DBJ5: 26 stalls lowered 4K VP9 on a 0.4-20 Mbps line, each
     * for its video, and the next one started at 4K again (11 in 45 min); KWF356ZZ and 26H8MFRP #1 the same.
     */
    private fun applyLineCap(@Nullable item: Video?) {
        restoreLineCap()
        val cap = mLineCap

        if (cap == null || item == null || SystemClock.elapsedRealtime() - mLineCapMs > mLineCapKeepMs) {
            clearLineCap()
            return
        }

        val requested = getPlayerData().getFormat(FormatItem.TYPE_VIDEO)

        if (requested == null || getPlayerData().isVideoOff) {
            return
        }

        // Below the least a lowering of what's asked for goes to now (the user's minimum, raised since the lowering): over
        if (getQualityHeight(cap) < getMinLoweredHeight(requested)) {
            clearLineCap()
            return
        }

        val capSize = Math.max(cap.width, cap.height)
        val requestedSize = Math.max(requested.width, requested.height)
        val isHigher = requestedSize <= 0 || requestedSize > capSize
                || (requestedSize == capSize && requested.frameRate > cap.frameRate + 1)

        if (!isHigher) {
            return
        }

        val codec = getCodecName(requested)
        val fps = Math.max(1, Math.round(cap.frameRate))
        val limit = ExoFormatItem.fromVideoSpec(
            String.format(
                Locale.US, "%d,%d,%d,%s", cap.width, cap.height, fps,
                codec ?: getCodecName(cap)
            ), false
        ) ?: return

        Log.d(TAG, String.format("Another video soon after a lowering for the line: no higher than %s", limit))
        getPlayerData().setTempVideoFormat(limit)
        mVideoFallback = limit
        // Raised as the line keeps up, as the video lowered is (see checkRaise): a line that came back doesn't hold the next videos low
        // for the cap's time. Up to what's asked for, any size for the auto quality.
        mRaiseVideoId = item.videoId
        mRaiseTo = if (requestedSize > 0) requested else ExoFormatItem.fromVideoSpec(
            String.format(
                Locale.US, "%d,%d,%d,%s",
                AUTO_RAISE_SIZE, AUTO_RAISE_SIZE, fps, codec ?: getCodecName(cap)
            ), false
        )
        mRaisedAtMs = -1
        mIsRaiseBlocked = false
        mLineLimit = limit
        mRaiseAfterMs = SystemClock.elapsedRealtime() + RAISE_WAIT_MS
        // Said in the start's record: a lower format with no reason otherwise (0X2AC3EJ)
        VideoStarts.onLineCap(
            item.videoId, String.format(
                Locale.US, "%dp%d %s, lowered %d min ago", getQualityHeight(cap), fps,
                codec ?: getCodecName(cap), (SystemClock.elapsedRealtime() - mLineCapMs) / 60_000
            )
        )
    }

    /**
     * The cap a run before kept (see LineCaps), on the network it was measured on: read once a run, as its first video opens
     */
    private fun restoreLineCap() {
        val context = getContext()

        if (mIsLineCapRestored || context == null) {
            return
        }

        mIsLineCapRestored = true
        val kept = if (mLineCap == null) LineCaps.get(context, DeviceCapabilities.getNetworkTransport(context)) else null
        val limit = if (kept != null) ExoFormatItem.fromVideoSpec(kept.limit, false) else null

        if (limit == null) {
            return
        }

        mLineCap = limit
        mLineCapKeepMs = kept!!.keepMs
        mLineCapMs = SystemClock.elapsedRealtime() - (kept.keepMs - kept.leftMs)
    }

    /**
     * The line's cap is over (see applyLineCap): the next videos start at what's asked for, in this run and the next ones
     */
    private fun clearLineCap() {
        if (mLineCap != null) {
            LineCaps.forget(getContext())
        }

        mLineCap = null
    }

    /**
     * The longest side of the biggest picture the display shows, of the modes it can switch to (see DeviceCapabilities): -1 when it
     * can't be told. Not the device's: a test's.
     */
    open fun getDisplaySize(): Int {
        val context = getContext()

        return if (context != null) DeviceCapabilities.getLargestModeSize(context) else -1
    }

    /**
     * Of the formats of that size (the longest side), the codec playing's, else the one of the fewest bits a second: the smaller is the
     * point on a connection too slow for the format (Z6R2NPPX #6: AV1 1080p was lowered to VP9 720p at 1213k, AV1 720p offered, usually
     * the smaller). The list's first when none says its bitrate. Null for none.
     */
    @Nullable
    private fun findOfSize(videoFormats: List<FormatItem>, size: Int, @Nullable playingCodec: String?): FormatItem? {
        var result: FormatItem? = null

        for (format in videoFormats) {
            if (Math.max(format.width, format.height) != size) {
                continue
            }

            if (playingCodec != null && playingCodec == getCodecName(format)) {
                return format
            }

            if (result == null || isLowerBitrate(format, result)) {
                result = format
            }
        }

        return result
    }

    /**
     * Of the format's size, the one at the next frame rate below its, of the codec playing else any: e.g. 720p30 for 720p60. Null for
     * none, or a frame rate that isn't known.
     */
    @Nullable
    private fun findSlowerOfSize(videoFormats: List<FormatItem>, format: FormatItem, @Nullable playingCodec: String?): FormatItem? {
        val size = Math.max(format.width, format.height)
        val frameRate = format.frameRate
        var result: FormatItem? = null

        if (frameRate <= 0) {
            return null
        }

        for (other in videoFormats) {
            val otherRate = other.frameRate

            if (Math.max(other.width, other.height) != size || otherRate <= 0 || otherRate >= frameRate - 1) {
                continue
            }

            val isPlayingCodec = playingCodec != null && playingCodec == getCodecName(other)
            val isResultPlayingCodec = result != null && playingCodec != null && playingCodec == getCodecName(result)

            if (result == null || otherRate > result.frameRate
                || (otherRate == result.frameRate && isPlayingCodec && !isResultPlayingCodec)
            ) {
                result = other
            }
        }

        return result
    }

    /**
     * The biggest size (the longest side) of the formats below the one given, -1 for none
     */
    private fun findNextSizeDown(videoFormats: List<FormatItem>, size: Int): Int {
        var result = -1

        for (format in videoFormats) {
            val formatSize = Math.max(format.width, format.height)

            if (formatSize > 0 && formatSize < size && formatSize > result) {
                result = formatSize
            }
        }

        return result
    }

    /**
     * Its quality as YouTube names it, whatever its shape (see TrackSelectorUtil#getQualityHeight): 720 for 1280x720 and 720x1280
     */
    private fun getQualityHeight(format: FormatItem): Int = TrackSelectorUtil.getQualityHeight(format.width, format.height)

    /**
     * The least a lowering from the format goes to: the user's minimum (see PlayerData#getMinVideoHeight), or
     * BELOW_MINIMUM_LOWERED_HEIGHT for a format below it already, which the minimum doesn't hold. A format whose size isn't known (e.g.
     * the auto quality asked for) isn't below it.
     */
    private fun getMinLoweredHeight(from: FormatItem): Int {
        val minHeight = getPlayerData().minVideoHeight
        val height = getQualityHeight(from)

        return if (height > 0 && height < minHeight) Math.min(minHeight, BELOW_MINIMUM_LOWERED_HEIGHT) else minHeight
    }

    /**
     * A size smaller than the one playing is offered below the user's minimum (see PlayerData#getMinVideoHeight): what kept a lowering
     * for the line's speed from going lower (see lowerVideoFormat)
     */
    private fun isBelowMinimumOffered(): Boolean {
        val player = getPlayer() ?: return false

        val videoFormats = player.getVideoFormats()
        val videoFormat = player.getVideoFormat() ?: return false

        val size = Math.max(videoFormat.width, videoFormat.height)
        val minHeight = getPlayerData().minVideoHeight
        val height = getQualityHeight(videoFormat)

        // Played below the minimum already: the minimum isn't what holds it (see #getMinLoweredHeight)
        if (height > 0 && height < minHeight) {
            return false
        }

        for (format in videoFormats) {
            val formatSize = Math.max(format.width, format.height)

            if (formatSize > 0 && formatSize < size && getQualityHeight(format) < minHeight) {
                return true
            }
        }

        return false
    }

    /**
     * Its bitrate (the stream's, its peak) is more than the connection keeps up with; false when not known
     */
    private fun isBeyond(format: FormatItem, keptUpKbps: Long): Boolean {
        val bitrate = getBitrate(format)

        return bitrate > 0 && bitrate / 1_000L > keptUpKbps
    }

    /**
     * Of fewer bits a second than the other: its bitrate is known, and the other's isn't or is higher
     */
    private fun isLowerBitrate(format: FormatItem, other: FormatItem): Boolean {
        val bitrate = getBitrate(format)
        val otherBitrate = getBitrate(other)

        return bitrate > 0 && (otherBitrate <= 0 || bitrate < otherBitrate)
    }

    /**
     * Of the format's track, -1 when not known
     */
    private fun getBitrate(format: FormatItem): Int {
        val trackFormat: Format? = format.track?.format

        return if (trackFormat != null && trackFormat.bitrate > 0) trackFormat.bitrate else -1
    }

    /**
     * Of the format's track, e.g. "audio/opus", null when not known
     */
    @Nullable
    private fun getMimeType(@Nullable format: FormatItem?): String? {
        val trackFormat: Format? = format?.track?.format

        return trackFormat?.sampleMimeType
    }

    @Nullable
    private fun getCodecName(@Nullable format: FormatItem?): String? {
        // None (e.g. no size below the one playing, see lowerVideoQuality)
        if (format == null) {
            return null
        }

        val trackFormat: Format? = format.track?.format

        return if (trackFormat != null && trackFormat.codecs != null) TrackSelectorUtil.codecNameShort(trackFormat.codecs!!) else null
    }

    /**
     * The segments of the format came slower than it plays lately (see FormatAttempts#isTooSlow), and none of its loads failed on the
     * connection nor hangs on one: the connection keeps up with a lower one. One that stops answering isn't too slow (see the repeated
     * stall's, runLongBufferingAction), nor one with no segment lately (e.g. SABR's server asked it to back off), nor one whose loads
     * stopped (see FormatAttempts#isLoadStopped): it's reloaded instead. 6BX0H5B1 #7: no segment for 18 s, 1.8 Mbps over 30 s, and the
     * same 4K's reload played 12m55s at 27 Mbps; VDQAHNWA #1 and J987Q2G7 #2 lowered a dying connection's 1080p.
     */
    private fun isConnectionTooSlow(failure: PlayerFailure): Boolean {
        val hasConnectionError = LoadErrors.hasConnectionErrorWithin(CONNECTION_ERROR_WINDOW_MS)
        val stuckConnection = Connections.getStuckConnection(STUCK_CONNECTION_MS)
        val isLoadStopped = FormatAttempts.isLoadStopped()

        if (hasConnectionError || stuckConnection != null || isLoadStopped) {
            // Whether the loads stopped is a stall's detail already (see FormatAttempts#addStallDetails)
            failure.detail("loadConnectionError", hasConnectionError)
            failure.detail("stuckConnection", stuckConnection)
            return false
        }

        return FormatAttempts.isTooSlow()
    }

    /**
     * The video's loads crawl after a long play on fast ones (see FormatAttempts#isFastOverLongPlay), or after a crawl cut on a line that
     * proved fast, whatever was played (see FormatAttempts#isCrawlOnFastLine; KQTV8EAX #2 was 3m32s in, and lowered), not within
     * CRAWL_RELOAD_AGAIN_MS of the video's last such reload: reloaded rather than lowered. Counted when true.
     */
    private fun isCrawlAfterFastPlay(): Boolean {
        val video = getVideo() ?: return false

        if (!isCrawlReloadAllowed(video)
            || !(FormatAttempts.isFastOverLongPlay() || FormatAttempts.isCrawlOnFastLine())
        ) {
            return false
        }

        onCrawlReload(video)

        return true
    }

    /**
     * Not reloaded for its loads crawling in the last CRAWL_RELOAD_AGAIN_MS (see #isCrawlAfterFastPlay)
     */
    private fun isCrawlReloadAllowed(video: Video): Boolean =
        !Helpers.equals(video.videoId, mCrawlReloadVideoId) || SystemClock.elapsedRealtime() - mCrawlReloadMs >= CRAWL_RELOAD_AGAIN_MS

    private fun onCrawlReload(video: Video) {
        mCrawlReloadVideoId = video.videoId
        mCrawlReloadMs = SystemClock.elapsedRealtime()
    }

    /**
     * The segments of the format came slower than it plays lately (see FormatAttempts#isTooSlow), and its loads haven't stopped (see
     * FormatAttempts#isLoadStopped): a lower quality keeps up
     */
    private fun isTooSlowToKeepUp(): Boolean = FormatAttempts.isTooSlow() && !FormatAttempts.isLoadStopped()

    /**
     * The video stalled long not long after the last time
     */
    private fun isRepeatedStall(): Boolean {
        val videoId = getVideo()?.videoId
        val nowMs = SystemClock.elapsedRealtime()
        val isRepeated = videoId != null && videoId == mStallVideoId && nowMs - mStallTimeMs <= REPEATED_STALL_MS
        mStallVideoId = videoId
        mStallTimeMs = nowMs

        return isRepeated
    }

    /**
     * The user picked the video format playing in the player for this video (see #onVideoFormatPicked)
     */
    private fun isFormatPickedForVideo(): Boolean {
        val video = getVideo()

        return video != null && video.videoId != null && video.videoId == mFormatPickedVideoId
    }

    /**
     * A frame-drop fix over the format the user picked in the player for this video (see #onVideoFormatPicked): once a video, told why;
     * the user's pick after it stays (action drops_for_pick). 0PH4WF62 #4, #6, #8: each a few seconds after the user's pick of AV1
     * 1080p60 at 2x, the pick lowered three times; 8GM3WZN2 #4, #5 twice.
     *
     * @return whether the fix goes ahead
     */
    private fun allowDropsFixOverPick(failure: PlayerFailure, @Nullable playing: FormatItem?): Boolean {
        if (!isFormatPickedForVideo()) {
            return true
        }

        val video = getVideo()

        if (Helpers.equals(video?.videoId, mDropsPickOverVideoId)) {
            failure.action("drops_for_pick")
            return false
        }

        mDropsPickOverVideoId = video?.videoId
        val context = getContext()

        if (context != null && playing != null && !isEmbedPlayer()) {
            val speed = getPlayer()?.getSpeed() ?: 1f
            val quality = getQualityHeight(playing).toString() + "p" + Math.round(playing.frameRate) +
                    (if (speed > 1.01f) " · " + Helpers.formatFloat(speed.toDouble()) + "x" else "")
            MessageHelpers.showLongMessage(context, context.getString(R.string.msg_drops_at_pick, quality))
        }

        return true
    }

    /**
     * A network wait whose loads failed on their connection, or hang in it, while the names resolve: the video's server can't be reached,
     * and the network is up (the video's formats came). Told once a video, as `<why> (<host>)` (serverUnreachable): the user may know
     * their network, proxy or VPN blocks it. XJHG3WD3 #1-#3, DMSTNYZ2 #1: TLS handshakes to googlevideo servers hung, and the start
     * waited a minute saying nothing; CXDK96NY, KZT4NKF7, V621CS34, 6DB0YCMK, 1K5VE07T the same. Not when the network is down (a
     * name that doesn't resolve, "no network").
     */
    private fun tellServerUnreachable(failure: PlayerFailure, lookup: Connections.Lookup) {
        val video = getVideo()
        val context = getContext()

        if (video == null || context == null || isEmbedPlayer() || lookup == Connections.Lookup.FAILING) {
            return
        }

        var reason = LoadErrors.describeLastConnectionError(CONNECTION_ERROR_WINDOW_MS)

        if (reason == null) {
            reason = Connections.describeStuckConnect(STUCK_CONNECTION_MS)
        }

        if (reason == null || reason.startsWith(ConnectionErrors.NO_ADDRESS) || reason.startsWith(ConnectionErrors.DISCONNECTED)) {
            return
        }

        failure.detail("serverUnreachable", reason)

        if (Helpers.equals(video.videoId, mUnreachableToldVideoId)) {
            return
        }

        mUnreachableToldVideoId = video.videoId
        MessageHelpers.showLongMessage(context, context.getString(R.string.msg_server_unreachable, reason))
    }

    /**
     * The format the user picked in the player loads slower than it plays (see runLongBufferingAction): told once a video, with the
     * line's speed and what the format needs
     */
    private fun tellTooSlowForPick() {
        val video = getVideo()
        val context = getContext()

        if (video == null || context == null || isEmbedPlayer() || Helpers.equals(video.videoId, mTooSlowToldVideoId)) {
            return
        }

        mTooSlowToldVideoId = video.videoId
        MessageHelpers.showLongMessage(context, context.getString(R.string.msg_too_slow_for_format, getKeptUpSpeed()))
    }

    /**
     * Too slow for the user's minimum resolution (see runLongBufferingAction): told once a video, as a format picked is (see
     * tellTooSlowForPick), with the minimum and where it's set
     */
    private fun tellTooSlowForMinimum() {
        val video = getVideo()
        val context = getContext()

        if (video == null || context == null || isEmbedPlayer() || Helpers.equals(video.videoId, mTooSlowToldVideoId)) {
            return
        }

        mTooSlowToldVideoId = video.videoId
        MessageHelpers.showLongMessage(
            context, context.getString(
                R.string.msg_too_slow_for_minimum, getKeptUpSpeed(),
                getPlayerData().minVideoHeight.toString() + "p"
            )
        )
    }

    /**
     * The bitrate the connection keeps up with, e.g. "1.2 Mbps"; "?" when not known
     */
    private fun getKeptUpSpeed(): String {
        val keptUpKbps = FormatAttempts.getKeptUpKbps()

        return if (keptUpKbps > 0) String.format(Locale.US, "%.1f Mbps", keptUpKbps / 1000f) else "?"
    }

    /**
     * Another video opens after a stall switched the run's client as one that hangs at start, with no client to pick for that video
     * alone (see runLongBufferingAction): the switch was that video's, the order's first client again. V5MZD2W1 #10 and VFTA5QQT #1:
     * one video's stall moved the run to TV_SAMSUNG for 27 starts over 6 hours, and 23 starts overnight.
     */
    private fun restoreStallClientSwitch(@Nullable item: Video?) {
        if (mStallSwitchVideoId == null || item == null || mStallSwitchVideoId == item.videoId) {
            return
        }

        mStallSwitchVideoId = null
        Log.d(TAG, "Another video after a stall's client switch: the order's first client again")
        YouTubeServiceManager.instance().resetClient()
    }

    /**
     * The start hangs on a first segment that never came while the other track's did (see VideoStarts#isOneTrackStuck), the first
     * time for this video
     */
    private fun isFirstStuckLoad(): Boolean {
        val video = getVideo()

        if (video == null || Helpers.equals(video.videoId, mStuckLoadVideoId) || !VideoStarts.isOneTrackStuck()) {
            return false
        }

        mStuckLoadVideoId = video.videoId

        return true
    }

    /**
     * The connection to the server broke, or the response it sent did, not its answer (e.g. a read timeout, not a 403): another
     * client would stream from the same servers. Up to MAX_NETWORK_ERROR_RELOADS reloads a video, then the client is switched.
     */
    private fun applyNetworkErrorReload(error: Throwable?, failure: PlayerFailure): Boolean =
        applyNetworkErrorReload(error, failure, false)

    /**
     * @param isHostFailure the request couldn't connect to its server, or its connection failed (see applyEngineErrorAction), not a
     *                      response that broke on the way. Such a start that never played is reloaded once at most, and not at all when
     *                      the stream had moved to another of its servers within the player already (the failure's hostNumber is 2 or
     *                      more): the reload asks the same servers the same way. Of the Russian Shield's 21 network reloads of starts
     *                      that never played (65HFXBQ0 to 89M8PDMQ), the two that helped were the first for the video, after its
     *                      first server failed (P04T4DPF #1, 3ZDR703B #1: the reload began on the second, and played); the 11 after a
     *                      failure on the stream's second server, and every second and third one, repeated the same resets 4-15 s
     *                      each before the client that played was picked (Q8RKTFP7 #6-#11: three reloads a video, five videos).
     */
    private fun applyNetworkErrorReload(error: Throwable?, failure: PlayerFailure, isHostFailure: Boolean): Boolean {
        val video = getVideo() ?: return false

        if (!(isConnectionError(error) || isBrokenResponse(error))) {
            return false
        }

        val nowMs = SystemClock.elapsedRealtime()
        mConnectionErrorVideoId = video.videoId
        mConnectionErrorMs = nowMs

        if (!Helpers.equals(video.videoId, mNetworkErrorVideoId) || nowMs - mNetworkErrorReloadMs > NETWORK_RELOAD_WINDOW_MS) {
            mNetworkErrorVideoId = video.videoId
            mNetworkErrorReloads = 0
        }

        if (isHostFailure && !mBufferingDetector.isPlayable()
            && (mNetworkErrorReloads >= 1 || FormatAttempts.getHostNumber(getFailedHost(error)) >= 2)
        ) {
            return false
        }

        if (++mNetworkErrorReloads > MAX_NETWORK_ERROR_RELOADS) {
            return false
        }

        mNetworkErrorReloadMs = nowMs
        failure.action("network_reload $mNetworkErrorReloads/$MAX_NETWORK_ERROR_RELOADS")

        if (isBrokenResponse(error)) {
            // 15 of the 16 broken SABR responses whose commands were known came 52-786 ms after a seek, OkHttp's too (see
            // PlayerCommands#getMsSinceSeek): said with each, not read from the commands
            val msSinceSeek = PlayerCommands.getMsSinceSeek()
            failure.detail("msSinceSeek", if (msSinceSeek >= 0) msSinceSeek else null)
            applyOkHttpFallback(video, failure)

            // The SABR session it broke in isn't played on: the reload fetches the formats again, a new session. N2AZGES8 #1-#2: the
            // reload after an UnknownPartError reused the 3m37s-old formats, loaded video 209 s behind the position with two
            // EOFExceptions, and never played till the stall's client switch 21 s later.
            if (PlayerFailure.PROTOCOL_SABR == mVideoLoaderController?.getFormatProtocol()) {
                failure.action("refetch_formats")
                YouTubeServiceManager.instance().invalidateFormatCache()
            }
        }

        return true
    }

    /**
     * The video was moved to MAX_CONNECTION_PICKS clients for its connection failing, and failed on each before it played: the clients
     * stream from the same servers, and the ones left would fail the same way. It waits for the network where it is, each wait longer,
     * as a start that hangs on its connection does (see runLongBufferingAction), and the user is told why, once. Q8RKTFP7 #16-#24:
     * eight clients in 75 s on a network that reset every host, WEB's poToken and two walls among them, and it gave up on its 11th;
     * 89M8PDMQ: the same video played 78 s later, once its servers were others.
     *
     * @return whether it waits: nothing more to do for the failure
     */
    private fun applyConnectionLapEnd(failure: PlayerFailure): Boolean {
        val videoId = getVideo()?.videoId ?: return false

        // Another video, or this one played since: a lap of its own
        if (videoId != mConnectionPickVideoId || mBufferingDetector.isPlayable()) {
            mConnectionPickVideoId = videoId
            mConnectionPicks = 0
        }

        if (++mConnectionPicks <= MAX_CONNECTION_PICKS) {
            return false
        }

        failure.action("network_wait")
        undoStallClientSwitch(failure)
        waitForNetwork()

        if (videoId != mUnreachableToldVideoId && !isEmbedPlayer()) {
            mUnreachableToldVideoId = videoId
            MessageHelpers.showLongMessage(getContext(), R.string.msg_servers_unreachable)
        }

        reloadLater(failure, mStallRetries.next(videoId))

        return true
    }

    /**
     * The player's request failed on its connection while the device has no network, or the request says it has none (Cronet's
     * ERR_INTERNET_DISCONNECTED, see ConnectionErrors#DISCONNECTED): no engine or client is to blame, and the engine switches of
     * applyEngineErrorAction are saved in the settings. 3TKGJY3Z #3-#5: a Wi-Fi drop of about 30 s, no network in each failure's state;
     * Cronet's ERR_INTERNET_DISCONNECTED set the default engine, the default's name that didn't resolve switched it to OkHttp, and the
     * user's Cronet was gone for good. Waited out instead, as a fetch that can't connect is (see loadFormatInfo), each wait longer
     * till it plays. A connection that fails with the network up is fixed as before.
     */
    private fun applyNetworkDownWait(error: Throwable?, failure: PlayerFailure): Boolean {
        val video = getVideo() ?: return false

        if (!LoadErrors.isConnectionError(error)
            || (hasActiveNetwork() && ConnectionErrors.DISCONNECTED != ConnectionErrors.describe(error))
        ) {
            return false
        }

        failure.action("network_wait")
        undoStallClientSwitch(failure)
        waitForNetwork()
        reloadLater(failure, mStallRetries.next(video.videoId))

        return true
    }

    /**
     * Its server's name didn't resolve, nor another server's of the video's loads lately (see LoadErrors#countHostsFailedWithin): the
     * network's DNS, not the client's, whose streams are on servers of the same domain, and whose fetch asks www.youtube.com. Waited for,
     * as a network that's down (see applyNetworkDownWait), not moved to the next client. YBVDMEDF #4: r2---sn-q4fl6nds didn't resolve for
     * 30 s, then the reload's fallback host didn't either, and the video was moved to VISIONOS, whose /player didn't resolve
     * www.youtube.com (#5-#13); it stayed there once the network came back. A refusal is fixed as before (N3DNK9GZ #2: TV's hosts refused
     * Cronet in 4-24 ms, and VISIONOS's answered).
     */
    private fun applyNoAddressWait(error: Throwable?, failure: PlayerFailure): Boolean {
        val video = getVideo() ?: return false

        if (ConnectionErrors.NO_ADDRESS != ConnectionErrors.describe(error)) {
            return false
        }

        val hosts = LoadErrors.countHostsFailedWithin(ConnectionErrors.NO_ADDRESS, NO_ADDRESS_WINDOW_MS)

        if (hosts < 2) {
            return false
        }

        failure.detail("noAddressHosts", hosts)
        failure.action("network_wait")
        undoStallClientSwitch(failure)
        waitForNetwork()
        reloadLater(failure, mStallRetries.next(video.videoId))

        return true
    }

    /**
     * The reload asked for after a network wait runs as soon as a network comes back (see NetworkReturn), not when its wait ends.
     * FBHSKBXY #2-#11: a 6 min Wi-Fi outage, 10 reloads ~33 s apart, and it played again up to 30 s after the network came back.
     */
    private fun waitForNetwork() {
        val context = getContext()
        // Its video waited for the network, till it plays (see runLongBufferingAction's outage_end_reload)
        val video = getVideo()
        mNetworkWaitVideoId = video?.videoId

        if (context == null || mIsNetworkWaiting) {
            return
        }

        mIsNetworkWaiting = true
        NetworkReturn.addListener(context, mNetworkReturnListener)
    }

    /**
     * How long ago the video's loads last failed on their connection (see #applyNetworkErrorReload): -1 when longer than
     * NETWORK_TROUBLE_MS, never, or another video's
     */
    private fun getNetworkErrorAgoMs(): Long {
        val video = getVideo()

        if (video == null || mConnectionErrorMs <= 0 || !Helpers.equals(video.videoId, mConnectionErrorVideoId)) {
            return -1
        }

        val agoMs = SystemClock.elapsedRealtime() - mConnectionErrorMs

        return if (agoMs <= NETWORK_TROUBLE_MS) agoMs else -1
    }

    private fun stopNetworkWait() {
        if (!mIsNetworkWaiting) {
            return
        }

        mIsNetworkWaiting = false
        NetworkReturn.removeListener(mNetworkReturnListener)
    }

    /**
     * A network came back during a network wait: its reload, if it's still to come, runs now
     */
    @VisibleForTesting
    fun onNetworkReturned() {
        if (!mIsNetworkWaiting) {
            return
        }

        stopNetworkWait()

        if (mVideoLoaderController?.runPendingReloadNow() == true) {
            Log.d(TAG, "The network came back: reloading now")
        }
    }

    /**
     * The device has a network, validated or not (a network that never validates, its check blocked, still plays): true when it can't
     * be told. Not the system's: a test's.
     */
    open fun hasActiveNetwork(): Boolean {
        val context = getContext()
        val manager = context?.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager

        if (manager == null) {
            return true
        }

        return try {
            val network = manager.activeNetwork

            network != null && manager.getNetworkCapabilities(network) != null
        } catch (e: RuntimeException) { // e.g. a SecurityException of a vendor's build: unknown, as before
            true
        }
    }

    /**
     * A SABR response read out of step happened with Cronet or the default engine 20 times in 628 plays, and with OkHttp none in 679
     * (2026-11-19's submissions: FVNAAYZD, RF6HBNNH, F8DMFX2M, 84ENEA2S, 2Q5RK79E, DMQEWB9B), so the video's reload read with OkHttp.
     * OkHttp did it too: Z6R2NPPX #2-#4 (32.70.5, 32.71.3, okhttp_no_ipv6), 0.2-0.3 s after a seek each, as 15 of those 16 whose
     * commands were known. Their cause was a load a seek cancelled reading on into the next response, whatever the engine, fixed in
     * 32.80.1 (see SabrExtractorInput). From 32.80.1 on, the 18 submissions of 2026-11-25 had none in about 200 SABR starts on Cronet
     * and 230 on OkHttp. Kept for the one in 16 that came with no seek, till more of them say whether any is left on another engine:
     * it does nothing till one is, for one video, and a response broken again on OkHttp says it isn't the engine's (its failure has the
     * engine in use). For this video only, the engine saved in the settings is the user's (see NetworkEngineFallback). The reload builds
     * the player's connections anew (see PlayerMediaSourceFactory#releaseIfEngineChanged).
     */
    private fun applyOkHttpFallback(video: Video, failure: PlayerFailure) {
        if (getPlayerTweaksData().isNetworkErrorFixingDisabled) {
            return
        }

        var engine: String? = null

        try {
            engine = Utils.getEffectiveNetworkEngine(getContext()!!)
        } catch (e: RuntimeException) {
            // Cronet couldn't be checked: it's not OkHttp that's in use
        }

        if (Helpers.equals(engine, Utils.NETWORK_ENGINE_OKHTTP)) {
            return
        }

        failure.action("engine_okhttp_for_video")
        NetworkEngineFallback.useOkHttpFor(video.videoId)
    }

    /**
     * The response read had bytes its format doesn't start with, broken on the way or read out of step, not the client's formats: a
     * SABR one no part starts with (see SabrStream#nextKnownUMPPart), a part whose size can't be skipped or whose payload isn't its
     * protobuf (DMQEWB9B #1, FVNAAYZD #13 and #15: these were the client's switch), or a segment the extractor can't parse once the
     * video played (CX17FXZW #13: "Skipping atom with length > 2147483647" in a DASH segment, right after a 17.7 s stall at 706 kbps).
     * One that fails the same way each time is the client's after MAX_NETWORK_ERROR_RELOADS. A response that ends inside a sample too
     * (see #isEndedInSample).
     */
    private fun isBrokenResponse(error: Throwable?): Boolean {
        var cause: Throwable? = error
        while (cause != null) {
            if (cause is BrokenResponseError || cause is ParserException) {
                return true
            }
            cause = cause.cause
        }

        return isEndedInSample(error)
    }

    /**
     * The response read ended inside a sample: an EOFException of the extractor, not of the connection (an HttpDataSourceException's is,
     * see #isConnectionError). A82ZMX0Z #1: a SABR audio chunk whose media parts ended before its trun's sample did (SabrExtractorInput's
     * END_OF_INPUT), tried 8 times in 41 s, then fatal. It went to switchNextClient, which stayed on TV and made its poToken again: 5.0 s
     * of a 10.25 s reload, with the protection OK. The reload's new session played on: reloaded as a broken response, with the poToken
     * kept (see applyNetworkErrorReload).
     */
    private fun isEndedInSample(error: Throwable?): Boolean {
        var cause: Throwable? = error
        while (cause != null) {
            if (cause is HttpDataSourceException) {
                return false
            }

            if (cause is EOFException) {
                return true
            }

            if (cause.cause === cause) {
                break
            }
            cause = cause.cause
        }

        return false
    }

    /**
     * The data source failed on the connection: an I/O error under it. An answer of the server (a response code, a content type)
     * has none. SABR wraps it in an IllegalStateException (see UMPDecoder).
     */
    private fun isConnectionError(error: Throwable?): Boolean {
        var cause: Throwable? = error
        while (cause != null) {
            if (cause is HttpDataSourceException) {
                return cause.cause is IOException
            }
            cause = cause.cause
        }

        return false
    }

    /**
     * The stream's server failed its segments (HTTP 5xx, e.g. 503): the next client for this video only, as a SABR refusal's (see
     * applySabrProtocolErrorAction), remembered once it plays there. The other videos keep the order's first client. A switch of the
     * client for all of them kept the run on the client it ended on (97MSK8B6 #2, #4, #7: TV_SAMSUNG's, VISIONOS's and
     * TV_DOWNGRADED's DASH answered 503, and every video after them played on WEB, each start waiting 4–4.8 s for its server's
     * backoff, where TV's SABR waited none in 1,488 starts).
     *
     * @return whether a client was picked, false for none to pick (e.g. the order has one client)
     */
    private fun applyServerErrorClientPick(error: Throwable?, failure: PlayerFailure): Boolean {
        if (getVideo() == null || !isServerError(error)) {
            return false
        }

        val picked = mVideoLoaderController?.pickNextClientForVideo() ?: return false

        failure.action("client_for_video:$picked")

        return true
    }

    /**
     * The stream refused a video that never played (a 403): the next client for this video only. The next client for all of them, as
     * before, once the client refused another video in the last FORBIDDEN_WINDOW_MS (its n param, say, wrong for every video), the video
     * was moved MAX_FORBIDDEN_PICKS times, or there's no client to move it to. 35D4G55J #2: one 403 of TV's SABR on a fallback host moved
     * every video after it to TV_SAMSUNG, then VISIONOS, whose DASH refused 9 more (#3-#14), their starts 3.2-10.6 s where TV's were
     * 2.6-3.7 s.
     *
     * @return whether a client was picked for the video
     */
    private fun applyForbiddenClientPick(failure: PlayerFailure): Boolean {
        val video = getVideo()
        val client = mVideoLoaderController?.getFormatClient()

        if (video == null || video.videoId == null || client == null) {
            return false
        }

        val nowMs = SystemClock.elapsedRealtime()
        val isSameVideo = video.videoId == mForbiddenVideoId
        val isOtherVideoRefused = !isSameVideo && client == mForbiddenClient && nowMs - mForbiddenMs <= FORBIDDEN_WINDOW_MS
        mForbiddenPicks = if (isSameVideo) mForbiddenPicks + 1 else 1
        mForbiddenClient = client
        mForbiddenVideoId = video.videoId
        mForbiddenMs = nowMs

        if (isOtherVideoRefused || mForbiddenPicks > MAX_FORBIDDEN_PICKS) {
            return false
        }

        val picked = mVideoLoaderController?.pickNextClientForVideo() ?: return false

        failure.action("client_for_video:$picked")

        return true
    }

    /**
     * The video was moved to MAX_FORBIDDEN_PICKS clients (see applyForbiddenClientPick), and the stream refused it on each: it's the
     * video's (its region, a block), not any client's. Nothing more is reloaded, the run's client stays, and the user is told why, as at
     * the attestation wall (see stopAtAttestationWall). VKTHSY1C #1-#32: 403 on 9 clients, SABR's and DASH's; after the per-video picks
     * the run's client was switched 12 times in 50 s, and left wherever the cycle stopped. Played or opened again, it has another lap.
     *
     * @param reason the error as the user's told it, its host with it (see ErrorMessages#describe)
     */
    private fun stopRefusedVideo(@Nullable reason: String?, failure: PlayerFailure) {
        failure.action("forbidden_stop")
        mForbiddenPicks = 0
        mForbiddenVideoId = null
        mForbiddenClient = null
        val context = getContext() ?: return

        val message = context.getString(R.string.msg_refused_on_every_client, reason ?: "HTTP 403")
        MessageHelpers.showLongMessage(context, message)

        val player = getPlayer()
        if (player != null) {
            player.setPlayWhenReady(false)
            // In place of the error's title: what the user can do about it, kept when the video's details come again (see
            // releaseStopTitle)
            holdStopTitle(message)
            player.showProgressBar(false)
            // The title is seen only with the controls
            player.showOverlay(true)
        }
    }

    /**
     * A sample bigger than the video decoder's input buffer, "Buffer too small (3145728 < 3567728)": the decoders of its format's type
     * and size are configured with room for it and a quarter more (see DebugInfoMediaCodecVideoRenderer#setMinInputSize), for the rest
     * of the run, and the engine
     * restarted, once a video. MZX5291X #67, #126 and E9VB38VG #1 lowered 4K VP9 to 1440p, on boxes that play it, for one big frame.
     * Again for the video, or a size not told: the quality's lowered, as before.
     *
     * @return whether the input size was raised
     */
    private fun applyInputSizeRaise(@Nullable errorContent: String?, failure: PlayerFailure): Boolean {
        val video = getVideo()
        val matcher: Matcher? = if (errorContent != null) BUFFER_TOO_SMALL.matcher(errorContent) else null

        if (video == null || matcher == null || !matcher.find() || Helpers.equals(video.videoId, mInputSizeVideoId)) {
            return false
        }

        val needed: Long

        try {
            needed = matcher.group(2).toLong()
        } catch (e: NumberFormatException) {
            return false
        }

        // Of the format that failed: the decoders of its type and size get the room, not every one
        val videoFormat = getPlayer()?.getVideoFormat()
        val format: Format? = videoFormat?.track?.format

        // A preset's has its codec only
        val mimeType: String? = if (format == null) null
        else if (format.sampleMimeType != null) format.sampleMimeType else MimeTypes.getVideoMediaMimeType(format.codecs)

        if (needed <= 0 || needed > MAX_INPUT_SIZE || mimeType == null || format!!.width <= 0 || format.height <= 0) {
            return false
        }

        mInputSizeVideoId = video.videoId
        val size = Math.min(MAX_INPUT_SIZE, needed + needed / 4).toInt()
        DebugInfoMediaCodecVideoRenderer.setMinInputSize(mimeType, format.width, format.height, size)
        failure.action("raise_input_size:$size")

        return true
    }

    /**
     * The server refused the stream's request: HTTP 401 or 403
     */
    private fun isRefused(@Nullable error: Throwable?): Boolean {
        var cause: Throwable? = error
        while (cause != null) {
            if (cause is InvalidResponseCodeException) {
                val code = cause.responseCode
                return code == 401 || code == 403
            }
            cause = cause.cause
        }

        return false
    }

    /**
     * SABR's server refused a request (HTTP 401 or 403) of a video that played, its poToken's attestation not pending (see
     * applySabrRefusedAction): its player response is fetched again first, with the same poToken, as a SabrError's is (see
     * applySabrProtocolErrorAction). WVE7ZKDD #2: refused on a rewind 87 s into a session whose protection was OK; switch_next_client
     * made TV's poToken again, 2.2 s of a 5.3 s reload, and the reload played 15 min on TV. Refused again within REPEATED_SABR_ERROR_MS,
     * the poToken is made again or the client switched (see switchNextClient).
     */
    private fun applySabrRefusedRefetch(error: Throwable?, failure: PlayerFailure): Boolean {
        val video = getVideo()

        if (video == null || PlayerFailure.PROTOCOL_SABR != mVideoLoaderController?.getFormatProtocol()
            || !SabrDefaultLoadErrorHandlingPolicy.isRefused(error)
        ) {
            return false
        }

        val nowMs = SystemClock.elapsedRealtime()

        if (Helpers.equals(video.videoId, mSabrRefetchVideoId) && nowMs - mSabrRefetchMs <= REPEATED_SABR_ERROR_MS) {
            return false
        }

        mSabrRefetchVideoId = video.videoId
        mSabrRefetchMs = nowMs
        failure.action("refetch_player")
        YouTubeServiceManager.instance().reloadPlayerResponse(video.videoId, null)

        return true
    }

    /**
     * The next client for every video, or the same client with its poToken made again when it can be (see
     * YouTubeServiceManager#switchNextClientOrPoToken): the action says which. It read switch_next_client when the reload stayed on TV
     * with a new poToken (WVE7ZKDD #2), as 65FDWR9C #2-#7's first one stayed on WEB.
     *
     * @return the action, e.g. "switch_next_client:WEB", "reset_potoken:TV"
     */
    private fun switchNextClient(): String {
        val client = mVideoLoaderController?.getFormatClient()
        val next = switchNextClientOrPoToken()

        return if (next != null) "switch_next_client:$next" else "reset_potoken" + (if (client != null) ":$client" else "")
    }

    /**
     * See YouTubeServiceManager#switchNextClientOrPoToken. Not the service's: a test's.
     */
    @Nullable
    open fun switchNextClientOrPoToken(): String? = YouTubeServiceManager.instance().switchNextClientOrPoToken()

    companion object {
        private val TAG = ErrorFixerController::class.java.simpleName
        private const val STREAM_END_THRESHOLD_MS = 180_000L

        /**
         * A video stalled this close to its end has ended: nothing's left to load there (e.g. its whole-second length is past its
         * media), and a reload played it again from 0:00
         */
        private const val VIDEO_END_THRESHOLD_MS = 2_000L

        /**
         * A video that failed this close to its end has ended: its fix takes longer than what's left (97MSK8B6 #8: WEB's SABR refused it
         * 2.4 s before its end, and four clients in 15 s didn't play it)
         */
        private const val VIDEO_END_ERROR_THRESHOLD_MS = 5_000L
        private const val MAX_SABR_ERROR_FIX_ATTEMPTS = 3
        private const val MAX_NETWORK_ERROR_RELOADS = 3

        /**
         * A video's network reloads are counted anew once this long passed since its last: it played on in between. JAWT8HYC #5: reloaded
         * once at 2:57, it played 6 min on another client, and its break at 9:57 began at "2/3".
         */
        private const val NETWORK_RELOAD_WINDOW_MS = 5 * 60_000L

        /**
         * A stall that nothing tells the connections of is the network's this long after the video's loads failed on their connection
         * (see #getNetworkErrorAgoMs)
         */
        @VisibleForTesting
        const val NETWORK_TROUBLE_MS = 5 * 60_000L

        /**
         * The clients one video is moved to for its connection failing on each, before it waits for the network where it is (see
         * applyConnectionLapEnd): as a refused one's (see MAX_FORBIDDEN_PICKS)
         */
        private const val MAX_CONNECTION_PICKS = 3

        /**
         * Stalled long again within this: the quality is lowered rather than reloading again
         */
        private const val REPEATED_STALL_MS = 3 * 60 * 1_000L

        /**
         * Refused again within this after its player response was fetched again: the fresh one didn't help
         */
        private const val REPEATED_SABR_ERROR_MS = 3 * 60 * 1_000L
        private const val AUDIO_PLAYED_MS = 1_000L
        private const val UNPLAYABLE_RELOAD_MS = 30_000

        /**
         * Why an unplayable one won't play in a while either (see getLastingCause): the start of its action's name, e.g. "members_next"
         */
        private const val LASTING_MEMBERS = "members"
        private const val LASTING_AGE_GATED = "age_gated"
        private const val LASTING_GONE = "gone"
        private const val LASTING_UNPLAYABLE = "unplayable"
        private const val LASTING_SIGN_IN = "sign_in"

        /**
         * How long ago a client played a video for its sign-in refusal of another to be that video's (see isSignInRefusedByPlayingClient)
         */
        private const val PLAYED_CLIENT_MS = 15 * 60 * 1_000L

        /**
         * The playability status of a video that's gone, e.g. removed by the uploader or private
         */
        private const val STATUS_ERROR = "ERROR"

        /**
         * Of a video the client says can't be played, e.g. "This live stream recording is not available", or blocked in the country
         */
        private const val STATUS_UNPLAYABLE = "UNPLAYABLE"
        private const val STATUS_LOGIN_REQUIRED = "LOGIN_REQUIRED"
        private const val AUDIO_PLAYED_CHECK_MS = 2_000L

        /**
         * Of a reload or an engine restart, as before: the player's error passes first
         */
        private const val RETRY_MS = 1_000L

        /**
         * The longest wait before a fix is tried again (see RetryBackoff)
         */
        private const val MAX_RETRY_MS = 30_000L

        /**
         * Refused AudioTracks of a video, with nothing left to fall back to, restarted at once: past them, each restart waits longer
         */
        private const val MAX_AUDIO_INIT_RESTARTS = 2

        /**
         * Of mDeviceAudioRetries: the device's, whatever the video
         */
        private const val DEVICE_AUDIO_RETRY_KEY = "device"

        /**
         * A load failed on its connection this recently: the connection is what fails a start that hangs (see LoadErrors)
         */
        private const val CONNECTION_ERROR_WINDOW_MS = 30_000L

        /**
         * Servers whose names didn't resolve this recently are the network's DNS failing (see applyNoAddressWait)
         */
        private const val NO_ADDRESS_WINDOW_MS = 60_000L

        /**
         * A stall while the player has held its loading back this long has its buffer full: it waits for a renderer that has nothing to
         * play (see runLongBufferingAction)
         */
        private const val LOAD_HELD_STALL_MS = 5_000L

        /**
         * A start that buffers is first checked for a decoder stuck behind a held load this long after it began, and again as often (see
         * checkHeldLoad)
         */
        private const val HELD_LOAD_CHECK_MS = LOAD_HELD_STALL_MS + 1_000
        private const val HELD_LOAD_RECHECK_MS = 2_000L

        /**
         * A new connection of the player still in its lookup or connecting after this long (the connect timeout): the network's (see
         * Connections#getStuckConnection)
         */
        private const val STUCK_CONNECTION_MS = 5_000L

        /**
         * A start's connection still connecting (its TLS handshake too) this long hangs: the start is acted on before its long buffering's
         * 20 s (see #isStartHung). XJHG3WD3 #1-#3: TLS handshakes to the video's servers hung 12 s each, the start waited 20 s a time.
         */
        private const val HUNG_CONNECT_MS = 8_000L

        /**
         * A live stall with a wait for the stream's head this recent stands at the head (see isLiveHeadStill): the server asks the next
         * request to wait 5 s at most
         */
        private const val LIVE_HEAD_WAIT_WINDOW_MS = 10_000L

        /**
         * A live stream that stood still this close to the end of its window, or closer, stands at the stream's head (see isLiveHeadStill):
         * played at the head, it's 15 s behind (see LiveEdge), a stand there began 15-25 s behind. One farther behind waits for a "head"
         * the server put far behind the end: SQYN4WQX #1-#3 stood at 1:25:59.9 of a 2:33:09 timeline for 18 min, ILQQpgV2bcU 39 min before
         * its end, and RFH1606Q #73, #77, #82 (lives just started, opened at 0:00.1 of a 35 s timeline) played only once reloaded.
         */
        private const val LIVE_HEAD_NEAR_MS = 30_000L

        /**
         * A live stream that buffers near its end is checked for its end this soon, and again as often till its server tells of a wait for
         * the head (see checkLiveHeadEnd)
         */
        private const val LIVE_HEAD_END_CHECK_MS = 2_000L

        /**
         * A live stream played this far behind its head is played from its DVR window: its loads aren't paced by the stream (see
         * isLiveBehindHead). A few segments of the longest, past the live buffer of the official app (15 s).
         */
        private const val LIVE_BEHIND_HEAD_MS = 60_000L

        /**
         * A SABR refusal this soon after the stream fetched the player response again (see SabrProtocolError#getSessionAgeMs): the fresh
         * one was refused, another fetch gets the same
         */
        private const val FRESH_SABR_SESSION_MS = 60_000L

        /**
         * Played on the client this long before a SABR refusal, it's the stream's, not the client's (see applySabrProtocolErrorAction): a
         * client that refuses each request after its first answer isn't kept on and on. 0CW972QK's TV played 15-40 s each time.
         */
        private const val SABR_PLAYED_MS = 5_000L

        /**
         * A live stream's metadata is read again at most this often for a video (see checkLiveEnd)
         */
        private const val LIVE_END_CHECK_MS = 60_000L

        /**
         * A live stream's formats aren't fetched again sooner for the video: the ones fetched may be of the stream still live, its segments
         * still gone (see onLiveSegmentsGone)
         */
        private const val LIVE_REFETCH_MS = 60_000L

        /**
         * A client whose stream refused another video that never played this soon before refuses them all (e.g. its n param is wrong): the
         * next client for every video, as before (see applyForbiddenClientPick)
         */
        private const val FORBIDDEN_WINDOW_MS = 10 * 60_000L

        /**
         * The clients tried for one video whose stream refused it before it played, before the next client for all is the fix
         */
        private const val MAX_FORBIDDEN_PICKS = 3

        /**
         * Played this far past where the attestation wall stopped it, a client got past it: its lap starts over (see countWallSwitch)
         */
        private const val WALL_PASSED_MS = 10_000L

        /**
         * No switch counted for this long, its lap was left (e.g. the video closed and opened again later): another starts (see
         * countWallSwitch). 97Z1YWD3's switches came 5-15 s apart.
         */
        private const val WALL_LAP_GAP_MS = 120_000L

        /**
         * The attestation pending this long, the server's grace period is over: it sends no more media (65FDWR9C #1: 58.6 s; 97Z1YWD3
         * stopped at 0:59.9). Sooner, a request that got no answer is the network's.
         */
        private const val ATTESTATION_GRACE_MS = 50_000L

        /**
         * Dropping frames on this many videos on a codec at a rate, the next ones try another (see onHealthFailure, applySpeedCodec)
         */
        private const val FRAME_DROP_VIDEOS = 2

        /**
         * The lowest quality a step down for anything but the line's speed lowers to (see #lowerVideoFormat): 720p, or the user's minimum
         * when higher (see PlayerData#getMinVideoHeight). For the speed, the user's minimum.
         */
        private const val MIN_LOWERED_HEIGHT = 720

        /**
         * Frames a second at the playback's speed that a frame-drop fix keeps within when the speed makes a format's too many (see
         * #applyDropsLowering): the most a TV decoder declares for HD
         */
        private const val MAX_KEPT_FRAME_RATE = 60

        /**
         * Past this many frames a second at the speed, the frame rate goes down before the size, whatever the device kept up with (see
         * isRateFirst): 60 fps at 2x
         */
        private const val RATE_FIRST_FRAME_RATE = 90

        /**
         * The least a format played below the user's minimum already (the user's pick of a lower one, a video with nothing higher) is
         * lowered to for the line's speed, as every format was before the minimum was a setting (see #getMinLoweredHeight)
         */
        private const val BELOW_MINIMUM_LOWERED_HEIGHT = 360

        /**
         * A lowering for the line's speed caps the videos opened this long after it (see applyLineCap)
         */
        private const val LINE_CAP_MS = 10 * 60 * 1_000L

        /**
         * A lowering for a line far below the format's bitrate (see LINE_CAP_FAR_BELOW) caps the videos this long: such a line doesn't come
         * back in minutes. The Hisense of B9RHP23Z, HAHBEMM7 and 84P22K7G: 4K on 4-8 Mbps at 11:38, 12:00 and 15:22, lowered each time,
         * the cap gone by the next video 22 min after the first. A raise lifts it as the line keeps up (see checkRaise).
         */
        private const val LINE_CAP_LONG_MS = 60 * 60 * 1_000L

        /**
         * Of the bitrate of the format lowered from: a line that kept up with less is far below it (see LINE_CAP_LONG_MS)
         */
        private const val LINE_CAP_FAR_BELOW = 0.5

        /**
         * What a video capped under the auto quality is raised up to (see applyLineCap): any size the stream has
         */
        private const val AUTO_RAISE_SIZE = 7680

        /**
         * After a lowering for the line's speed, a stall or a raise: this long before the next raise is tried (see #checkRaise)
         */
        private const val RAISE_WAIT_MS = 2 * 60 * 1_000L

        /**
         * A raise needs the line to keep up with this many times the higher format's bitrate (see #checkRaise)
         */
        private const val RAISE_MARGIN = 1.5

        /**
         * Lowered again this soon after a raise: the line doesn't keep up after all, no more raises for the video (see #noteLoweredForLine)
         */
        private const val RAISE_HOLD_MS = 5 * 60 * 1_000L

        /**
         * A video reloaded for its loads crawling (see #isCrawlAfterFastPlay) is reloaded so again this long after: a crawl sooner is lowered
         * for, the line slowed rather than one connection or session
         */
        private const val CRAWL_RELOAD_AGAIN_MS = 10 * 60 * 1_000L

        /**
         * A pause this long leaves the video's session and poToken old: a poToken error on resuming is theirs (see applySabrPoTokenAction)
         */
        private const val LONG_PAUSE_MS = 30 * 60 * 1_000L

        /**
         * Played again after a pause this long or more, the video's loading is checked to go on (see #checkLoadsAfterPause), every
         * LOADS_AFTER_PAUSE_CHECK_MS while it holds since before the play. Played on with LOADS_AFTER_PAUSE_AHEAD_MS or less ahead, it
         * doesn't load again. 8JH4YXGS #2: paused 7m16s with its loading held, 10.4 s buffered; no load was made after the play, and it
         * stalled 3.8 s in, for 20 s.
         */
        private const val PAUSE_LOADS_CHECK_MS = 2 * 60 * 1_000L
        private const val LOADS_AFTER_PAUSE_CHECK_MS = 1_000L
        private const val LOADS_AFTER_PAUSE_AHEAD_MS = 3_000L

        /**
         * AudioTrack.ERROR_DEAD_OBJECT (API 24), and the native status it comes from (see #isAudioOutputGone)
         */
        private const val AUDIO_TRACK_DEAD_OBJECT = -6
        private const val NATIVE_DEAD_OBJECT = -32

        /**
         * Played again after a long pause, a poToken error this long after is the pause's
         */
        private const val RESUME_WINDOW_MS = 2 * 60 * 1_000L

        /**
         * Buffering this long at the video's end, it ended (see checkEndStall)
         */
        private const val END_STALL_MS = 3_000L

        /**
         * "Buffer too small (3145728 < 3567728)": the buffer's size and the sample's (see applyInputSizeRaise)
         */
        private val BUFFER_TOO_SMALL = Pattern.compile("Buffer too small \\((\\d+) < (\\d+)\\)")

        /**
         * The biggest input buffer asked of a decoder (see applyInputSizeRaise): 16 MB
         */
        private const val MAX_INPUT_SIZE = 16L * 1024 * 1024

        /**
         * A format the user left by the menu dropped this many frames, and this share of the ones it played, to count as its codec's drops
         * (see recordLeftCodecDrops): as a frame drops failure's least (see PlaybackHealth#DROPS_MIN), and a few in a hundred. BQJTQQ6T's AV1
         * at 1.6x dropped 9-16 %.
         */
        private const val LEFT_DROPS_MIN = 30
        private const val LEFT_DROPS_RATIO = 0.05

        /**
         * Of a switch, for the debug overlay: Android's word, which the display may not keep (see onModeStart)
         */
        // Android's word, from the modes the box lists (Display.Mode#getAlternativeRefreshRates), not the user's "Match content frame rate":
        // the box or the TV may still blank the screen
        private const val SEAMLESS = " (seamless per Android)"
        private const val NOT_SEAMLESS = " (not seamless)"
        private const val PREFS = "afr_mode_switches"
        private const val KEY_UNCONFIRMED = "unconfirmed"

        /**
         * The display's modes the switches not reported were counted for (see getUnconfirmedSwitches)
         */
        private const val KEY_MODES = "modes"

        /**
         * How often the display is looked at for a switch the system makes before the AFR is applied (see checkSystemSwitch)
         */
        private const val SYSTEM_SWITCH_CHECK_MS = 100L

        /**
         * The AFR's blocks of the play state restored at a load (see VideoStateController#blockPlay)
         */
        private const val PLAY_BLOCK_HOLD = "AFR hold"
        private const val PLAY_BLOCK_PAUSE = "AFR pause"

        /**
         * AppClient is internal to the media module: its members are read by name from here
         */
        private const val APP_CLIENT_CLASS = "com.campsite1191.cove.youtubeapi.common.helpers.AppClient"

        /**
         * A client tried got an answer: a response, playable or not (not one that failed on its connection or got none)
         */
        @VisibleForTesting
        @JvmStatic
        fun hasAnyAnswer(@Nullable attempts: List<ClientAttempts.Attempt>?): Boolean {
            if (attempts == null) {
                return false
            }

            for (attempt in attempts) {
                if (ClientAttempts.RESULT_EXCEPTION != attempt.result && ClientAttempts.RESULT_NULL_RESPONSE != attempt.result) {
                    return true
                }
            }

            return false
        }

        /**
         * The server answered the stream's request with an HTTP 5xx code
         */
        @VisibleForTesting
        @JvmStatic
        fun isServerError(@Nullable error: Throwable?): Boolean {
            var cause: Throwable? = error
            while (cause != null) {
                if (cause is InvalidResponseCodeException) {
                    val code = cause.responseCode
                    return code >= 500 && code < 600
                }
                cause = cause.cause
            }

            return false
        }

        /**
         * Why it won't play in a while either, null when it may (see the instance's from()) - see getLastingCause above
         */
        @VisibleForTesting
        @Nullable
        @JvmStatic
        fun getLastingCause(@Nullable attempts: List<ClientAttempts.Attempt>?, @Nullable playedClient: String?): String? {
            if (attempts == null) {
                return null
            }

            var isAgeGated = false
            var isLoginRequired = false

            for (attempt in attempts) {
                if (attempt.members) {
                    return LASTING_MEMBERS
                }

                isAgeGated = isAgeGated or attempt.ageGated
                isLoginRequired = isLoginRequired or (!attempt.ageGated && STATUS_LOGIN_REQUIRED == attempt.status)
            }

            if (isAgeGated) {
                return if (isLoginRequired) null else LASTING_AGE_GATED
            }

            if (isLoginRequired && isSignInRefusedByPlayingClient(attempts, playedClient)) {
                return LASTING_SIGN_IN
            }

            // A client that doesn't send the account asking for a sign-in doesn't say otherwise when one that sends it said it's gone: a
            // private video (YYPVQBK7 #1: TV, TV_SAMSUNG and TV_DOWNGRADED said "This video is private", VISIONOS and the web clients asked
            // for a sign-in, and all 11 were asked again every 30 s). A bot check asks the ones that send it too.
            var isGone = false
            var isUnplayable = false
            var isRefusedWithAccount = false
            var isSignInAsked = false
            var isUnanswered = false

            for (attempt in attempts) {
                // E.g. it couldn't connect, or answered nothing (see getUnplayable)
                if (ClientAttempts.RESULT_UNPLAYABLE != attempt.result) {
                    isUnanswered = true
                    continue
                }

                if (STATUS_ERROR == attempt.status) {
                    isGone = true
                    isRefusedWithAccount = isRefusedWithAccount or isAccountClient(attempt.client)
                } else if (STATUS_UNPLAYABLE == attempt.status) {
                    isUnplayable = true
                    isRefusedWithAccount = isRefusedWithAccount or isAccountClient(attempt.client)
                } else if (STATUS_LOGIN_REQUIRED == attempt.status && !isAccountClient(attempt.client)) {
                    isSignInAsked = true
                } else {
                    return null
                }
            }

            if (isSignInAsked && !isRefusedWithAccount) {
                return null
            }

            if (isUnplayable) {
                return if (isUnanswered) null else LASTING_UNPLAYABLE
            }

            return if (isGone) LASTING_GONE else null
        }

        /**
         * The decoder couldn't be made, or failed, for want of memory: "CodecException: Error 0xfffffff4" (NO_MEMORY) somewhere in the
         * error's causes. By their text: the exception's class isn't there on every Android version the app runs on.
         */
        @VisibleForTesting
        @JvmStatic
        fun isDecoderOutOfMemory(@Nullable error: Throwable?): Boolean {
            var depth = 0

            var cause = error
            while (cause != null && depth < 10) {
                val text = cause.toString()

                if (text.contains("0xfffffff4") || text.contains("NO_MEMORY")) {
                    return true
                }
                cause = cause.cause
                depth++
            }

            return false
        }

        /**
         * The decoder couldn't be made or started: no memory for it (see #isDecoderOutOfMemory), or "CodecException: start failed" in the
         * error's causes, a hardware instance still held (7QXAA7J8 #36-#38)
         */
        @VisibleForTesting
        @JvmStatic
        fun isDecoderUnavailable(@Nullable error: Throwable?): Boolean {
            if (isDecoderOutOfMemory(error)) {
                return true
            }

            var depth = 0

            var cause = error
            while (cause != null && depth < 10) {
                val text = cause.toString()

                if (text.contains("CodecException") && text.contains("start failed")) {
                    return true
                }
                cause = cause.cause
                depth++
            }

            return false
        }

        /**
         * Every client that answered said the video can't be played: the first one's why (see the instance's getUnplayable)
         */
        @VisibleForTesting
        @Nullable
        @JvmStatic
        fun getUnplayable(@Nullable attempts: List<ClientAttempts.Attempt>?): ClientAttempts.Attempt? {
            if (attempts == null) {
                return null
            }

            var first: ClientAttempts.Attempt? = null

            for (attempt in attempts) {
                if (ClientAttempts.RESULT_UNPLAYABLE == attempt.result) {
                    if (first == null) {
                        first = attempt
                    }
                } else if (ClientAttempts.RESULT_NULL_RESPONSE != attempt.result && attempt.connectionError == null) {
                    return null
                }
            }

            return first
        }

        /**
         * The client sends the signed-in account with its requests (see AppClient#isAuthSupported): false for one not known
         */
        private fun isAccountClient(@Nullable client: String?): Boolean = isAppClientFlag(client, "isAuthSupported")

        /**
         * Each client that answered asked for a sign-in, and one of them is the client a video played on minutes ago (see the instance's)
         */
        private fun isSignInRefusedByPlayingClient(attempts: List<ClientAttempts.Attempt>, @Nullable playedClient: String?): Boolean {
            if (playedClient == null) {
                return false
            }

            var isRefusedByIt = false

            for (attempt in attempts) {
                if (ClientAttempts.RESULT_UNPLAYABLE != attempt.result) {
                    continue
                }

                if (attempt.ageGated || STATUS_LOGIN_REQUIRED != attempt.status) {
                    return false
                }

                isRefusedByIt = isRefusedByIt or (playedClient == attempt.client)
            }

            return isRefusedByIt
        }

        /**
         * One of AppClient's flags, read by name: AppClient is internal to the media module, so Kotlin outside it can't name it.
         */
        private fun isAppClientFlag(@Nullable client: String?, flagMethod: String): Boolean {
            if (client == null) {
                return false
            }

            return try {
                val appClientClass = Class.forName(APP_CLIENT_CLASS)
                val appClient = appClientClass.getMethod("valueOf", String::class.java).invoke(null, client)
                appClientClass.getMethod(flagMethod).invoke(appClient) as Boolean
            } catch (e: ReflectiveOperationException) {
                // Not a client, or not a flag: as the Java code's valueOf failing
                false
            }
        }
    }
}
