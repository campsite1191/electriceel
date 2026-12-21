package com.campsite1191.cove.smartyoutubetv2.common.diagnostics

import android.annotation.SuppressLint
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.os.Process
import android.os.SystemClock
import android.text.TextUtils
import android.util.Log

import androidx.annotation.Nullable
import androidx.annotation.VisibleForTesting

import androidx.media3.common.C
import androidx.media3.common.Format

import com.campsite1191.cove.smartyoutubetv2.sabr.DefaultSabrChunkSource
import com.campsite1191.cove.smartyoutubetv2.sabr.parser.SabrStream
import com.campsite1191.cove.sharedutils.cronet.CronetManager
import com.campsite1191.cove.sharedutils.helpers.Helpers
import com.campsite1191.cove.sharedutils.rx.RxHelper
import com.campsite1191.cove.smartyoutubetv2.common.utils.Utils
import com.campsite1191.cove.youtubeapi.service.YouTubeServiceManager
import com.campsite1191.cove.youtubeapi.videoinfo.V2.FetchStages
import com.campsite1191.cove.youtubeapi.videoinfo.V2.WarmUps

import org.json.JSONException
import org.json.JSONObject

import java.util.ArrayList
import java.util.Arrays
import java.util.Collections
import java.util.Comparator
import java.util.LinkedHashMap
import java.util.Locale

/**
 * The first segments of a start, by kind: each its own row
 */
private val CHUNK_STAGES = arrayOf(VideoStarts.STAGE_VIDEO_INIT_CHUNK, VideoStarts.STAGE_AUDIO_INIT_CHUNK,
        VideoStarts.STAGE_FIRST_VIDEO_CHUNK, VideoStarts.STAGE_FIRST_AUDIO_CHUNK)

/**
 * The init segments' loads after the first one, by track (as CHUNK_STAGES' first two), as one row: from the first of them to the
 * end of the last, its detail how many and their bytes, e.g. "57 more, 9 KB". SABR asks again when an init request's answer had
 * no init segment (e.g. the server held the stream, KKSJMSQX: 0 KB, then seconds with no row), or the format changed.
 */
private val INIT_AGAIN_STAGES = arrayOf(VideoStarts.STAGE_VIDEO_INIT_AGAIN, VideoStarts.STAGE_AUDIO_INIT_AGAIN)

/**
 * The media segments loaded after the first one, by track (as CHUNK_STAGES' last two), as one row: from the first of them to the
 * end of the last, its detail how many and their bytes, e.g. "5, 12.3 MB". Of a start that didn't play at its first frame (see
 * AFTER_FRAME_MIN_MS): what the player went on loading while it waited, e.g. the audio asked for again after a seek back.
 */
private val MORE_CHUNK_STAGES = arrayOf(VideoStarts.STAGE_MORE_VIDEO_CHUNKS, VideoStarts.STAGE_MORE_AUDIO_CHUNKS)

/**
 * Times each video started, from the user's action to the video playing: when a frame is shown and the playback runs. Each start is
 * recorded (see VideoStartLog), logged as a graph (see StartGraphText) and shown when the user wants it (see VideoStartController),
 * with where its time went: the player screen, the formats fetched (each stage of the fetch, see FetchStages), the source opened,
 * the buffering… Used on the main thread.
 */
object VideoStarts {
    private val TAG = VideoStarts::class.java.simpleName

    /**
     * Of the graphs logged, for adb users: adb logcat -s VideoStart
     */
    const val LOG_TAG = "VideoStart"

    /**
     * Not playing by then, the start is late: ready and paused, it's recorded as paused (see #giveUp); otherwise it's timed on, till
     * it plays, is left, or MAX_RECORDED_MS
     */
    const val MAX_START_MS = 15_000L

    /**
     * Not playing by then, the start is given up and recorded as it is (see VideoStart#OUTCOME_GAVE_UP). Given up at 15 s, a start's
     * record stopped there though the video went on to play: 97Z1YWD3's start 92 was ready ~26 s after the click, its last ~11 s not
     * recorded, and R71TW3F4's oKgDcmHScsM (gave_up) played 0.7 s after. A player's first preprocess takes 22-27 s on a slow box
     * (H5B64KBE, Y1D66CNW); past a minute the user has most likely gone.
     */
    const val MAX_RECORDED_MS = 60_000L

    /**
     * Ready and paused past its 15 s: paused from then if it still is this long after (see #onPlayerState). The app pauses too: auto
     * frame rate holds the playback for the display's mode switch, and its pause setting goes up to 15 s (see AutoFrameRateController).
     */
    const val LATE_PAUSED_MS = 16_000L

    /**
     * A start that never played is recorded when it ran this long: one left sooner was skipped by the user (e.g. pressing next
     * twice), not stuck. One found unplayable is recorded however soon.
     */
    const val MIN_ABANDONED_MS = 2_000L

    /**
     * A link processed this long after the process started didn't start it (something else did, e.g. a service)
     */
    const val MAX_COLD_START_MS = 30_000L
    const val STAGE_APP_START = "app start"

    /**
     * A moment at the start of a reload that played after one gave up (see onReload): how many reloads it took, and since when
     */
    const val STAGE_RECOVERY = "recovery"

    /**
     * A reload this long after a start that gave up isn't its recovery any more
     */
    const val MAX_RECOVERY_MS = 10 * 60 * 1_000L
    const val STAGE_PLAYER_SCREEN = "player screen"

    /**
     * The player's screen was behind another and came back (see onViewPaused), as one row from when it went
     */
    const val STAGE_SCREEN_BEHIND = "screen behind"

    /**
     * Behind another screen this long, the start was left (see onViewPaused)
     */
    const val VIEW_PAUSED_MS = 5_000L
    const val STAGE_ENGINE_RESTART = "engine restart"

    /**
     * A moment at the start of an engine restart the user's keys put off (see VideoLoaderController#deferRestartForKeys), its detail how
     * long: a key press cancelled the error fixer's restart, and nothing said so (TZGYENAR #2, D5ZZKPFW #1 and #3, GJ60PAC4 #2,
     * EQ82C19S #1)
     */
    const val STAGE_RESTART_PUT_OFF = "restart put off"

    /**
     * Of an engine restart: the player released, then the next one built (see #onEngineReleaseEnded)
     */
    const val STAGE_ENGINE_RELEASE = "release"
    const val STAGE_ENGINE_BUILD = "build"
    const val STAGE_FORMATS = "formats"
    const val STAGE_QUEUE = "queue"

    /**
     * A wait this long for the fetch to begin says what the threads were busy with (see #getQueueDetail)
     */
    private const val QUEUE_LOAD_MS = 500L
    const val STAGE_TO_PLAYER = "to the player"
    const val STAGE_OPEN = "open"

    /**
     * Steps of the open stage, on the main thread (see timeOpenStep): the controllers' handling of the formats, the build of the
     * media source, and the controllers' handling of the source change, each of those that takes long
     */
    const val STAGE_CENSORED_WORDS = "censored words"
    const val STAGE_END_SCREEN = "end screen"
    const val STAGE_MEDIA_SOURCE = "media source"
    const val STAGE_SOURCE_CHANGED = "source changed"
    const val STAGE_CONTROLLER = "controller"

    /**
     * A step inside another (e.g. a controller's part of the source change) shorter than this isn't a stage of its own: some twenty
     * controllers take ~0 ms each
     */
    private const val MIN_INNER_STEP_MS = 2L
    const val STAGE_BUFFERING = "buffering"
    const val STAGE_FIRST_VIDEO_CHUNK = "first video chunk"
    const val STAGE_FIRST_AUDIO_CHUNK = "first audio chunk"
    const val STAGE_VIDEO_INIT_CHUNK = "video init chunk"
    const val STAGE_AUDIO_INIT_CHUNK = "audio init chunk"
    const val STAGE_LOADING_HELD = "loading held"

    /**
     * A new connection of the player, its detail the load that made it first, e.g. "video init chunk" (see Connections)
     */
    const val STAGE_CONNECT = "connect"

    /**
     * A request of the player, from being sent to the first byte of its answer, its detail the load it's of (see Connections)
     */
    const val STAGE_RESPONSE = "response"

    /**
     * A request of the player on an engine other than OkHttp, from being made to its answer's headers, connect included (see
     * Connections#timeOpenings)
     */
    const val STAGE_OPENING = "opening"

    /**
     * The wait SABR's server asked for, from when it said so (see ServerBackoffs)
     */
    const val STAGE_SERVER_BACKOFF = "server backoff"

    /**
     * More waits of SABR's server than rows are shown for, as one: from the first told to the end of the last, its detail how many,
     * and the first and last asked (see ServerBackoffs)
     */
    const val STAGE_SERVER_HOLD = "server hold"

    /**
     * A SABR request whose first try didn't answer in time, from it to the one sent again, its detail why and where (see InitResends)
     */
    const val STAGE_SENT_AGAIN = "sent again"

    /**
     * A live stream at its head: its request for the next segment got none, and the next one waits, from then for as long (see
     * LiveHeadWaits)
     */
    const val STAGE_LIVE_HEAD = "live head"

    /**
     * What SABR's server made of the poToken when it said so, a moment: the first, then each change (see ProtectionStatuses)
     */
    const val STAGE_PROTECTION = "protection"

    /**
     * A load of the player that failed, from when it was asked for, its detail the load and why, e.g. "video chunk, timed out" (see
     * LoadErrors): the player tries it again after a wait
     */
    const val STAGE_LOAD_ERROR = "load error"

    /**
     * A load of the player cancelled while it started (e.g. by a seek), from when it was asked for, its detail the load and the bytes
     * it got, e.g. "video chunk, 36 KB" (see #onLoadCanceled)
     */
    const val STAGE_LOAD_CANCELLED = "load cancelled"

    /**
     * Of a start: a seek cancels a load of each track at most (see MAX_SEEKS)
     */
    const val MAX_CANCELLED_LOADS = 20

    /**
     * A moment of the formats stage: the formats the player got were made before this start's fetch began (e.g. cached, or the ones a
     * reload took), its detail how long before, e.g. "made 11h36m ago" (see #onFormats)
     */
    const val STAGE_REUSED = "reused"

    /**
     * Made this much before the fetch began, formats are another fetch's
     */
    private const val REUSED_MIN_MS = 1_000L
    const val STAGE_VIDEO_INIT_AGAIN = "video init chunk again"
    const val STAGE_AUDIO_INIT_AGAIN = "audio init chunk again"
    const val STAGE_MORE_VIDEO_CHUNKS = "more video chunks"
    const val STAGE_MORE_AUDIO_CHUNKS = "more audio chunks"

    /**
     * A renderer that couldn't play from where it was after the start's first frame, till it could (see RendererWaits): the player is
     * ready only once the video's and the audio's both can
     */
    const val STAGE_VIDEO_NOT_READY = "video not ready"
    const val STAGE_AUDIO_NOT_READY = "audio not ready"

    /**
     * Played this long after its first frame, a start has rows for what it waited on meanwhile (see MORE_CHUNK_STAGES and
     * STAGE_AUDIO_NOT_READY). The frame was shown at 1226 ms and it played at 2882 ms, with 30.8 s buffered and no row between
     * (6EZTNXBF): sooner, the two are one moment.
     */
    const val AFTER_FRAME_MIN_MS = 200L
    const val STAGE_VIDEO_DECODER = "video decoder"

    /**
     * A moment at the first frame of a start whose video decoder wasn't made for it (no STAGE_VIDEO_DECODER row): the one of the video
     * before was kept (see ExoPlayerController), or the source's own was reused
     */
    const val STAGE_DECODER_KEPT = "video decoder kept"

    /**
     * The frames decoded only to reach where the video starts (e.g. a resume's position), from the keyframe before it, till its first
     * frame: from the first of them (see DebugInfoMediaCodecVideoRenderer#getSkippedToPosition)
     */
    const val STAGE_TO_POSITION = "to the position"

    /**
     * What a resume made of the keyframe before its position (see #onKeyframeResume), after the frames on its "to the position" row.
     * Told only to the log, a resume that decoded 72 4K frames in 1084 ms, not gone back to its keyframe, didn't say why (WVE7ZKDD
     * 11-24 22:43:55).
     */
    const val KEYFRAME_GONE_BACK = "gone back to the keyframe"
    const val KEYFRAME_DECODER_THERE = "decoder there already"
    const val KEYFRAME_AUDIO_LOADING = "audio still loading"
    const val KEYFRAME_OTHER_POSITION = "decoded to another position"
    const val KEYFRAME_NOT_WORTH_IT = "not worth going back"

    /**
     * Before a decision made again once the audio came in (see KEYFRAME_AUDIO_LOADING)
     */
    const val KEYFRAME_AFTER_AUDIO = "after the audio"

    /**
     * Before a decision made again once the time told left was up (see #describeKeyframeRecheck)
     */
    const val KEYFRAME_RECHECKED = "re-checked"
    const val STAGE_MODE_SWITCH = "display mode switch"

    /**
     * The playback held by auto frame rate's pause setting (see AutoFrameRateController#savePlayback), till it was let go: starts with
     * their first frame up and a full buffer played seconds later, no row said why (6PYNS53T, 1P5GQ87Z, G58H8T4Y)
     */
    const val STAGE_AFR_PAUSE = "afr pause"

    /**
     * Its first frame up and not playing: what the player's last check of whether to start said while it waited (see StartPlaybackCheck),
     * from the first frame to the play. AX3FKJJ1 12-06 07:27 and 08:12 waited 2.7-2.8 s with their first frame up and no "not ready"
     * row, as RFH1606Q mJMDps9ubhE with 33 s buffered, and nothing said what the check was given.
     */
    const val STAGE_START_CHECK = "start check"

    /**
     * While a start waits after its first frame, the player's check is looked at this often (see #pollStartCheck)
     */
    private const val START_CHECK_POLL_MS = 250L

    /**
     * Played this long after the user's action or more, a start says the state of the memory too, as one that never played does (see
     * #build): 4S30S8TQ's heap of 229-246 MB (16-50 MB on the same box before) couldn't be dated, and its starts were slow
     */
    const val STATE_PLAYED_MIN_MS = 5_000L
    const val STAGE_FIRST_FRAME = "first frame"

    /**
     * A moment: the playback was sent elsewhere while it started, its detail where to (see #onSeek)
     */
    const val STAGE_SEEK = "seek"

    /**
     * A moment of the formats: a live stream's, "live" or "ended" (see #onLiveState)
     */
    const val STAGE_LIVE_STATE = "live state"

    /**
     * A moment of the formats: why they came from another client than the order's first (see #onClientReason)
     */
    const val STAGE_CLIENT_REASON = "client reason"

    /**
     * A moment: the video starts no higher than a lowering for the line's speed went to a short while before (see #onLineCap)
     */
    const val STAGE_LINE_CAP = "line cap"

    /**
     * A notice the user was shown as the video started, e.g. "poToken: TLS failed (www.google.com)" (see #onNotice): a moment
     */
    const val STAGE_NOTICE = "notice"

    /**
     * Moments: the user paused or played while it started, "not ready" when the player wasn't (see #onPlayerState)
     */
    const val STAGE_PAUSE = "pause"
    const val STAGE_PLAY = "play"

    /**
     * Of a start: a user pausing and playing again and again isn't a row each
     */
    const val MAX_PLAY_PAUSES = 10

    /**
     * Of a start: a user scrubbing past it isn't a row each
     */
    const val MAX_SEEKS = 10

    /**
     * A moment: the start played from elsewhere than its last seek sent it, its detail where from (see #onPlaying). KR3PR5X5 #1: sent to
     * 22:18, it played from 22:10.4, its audio from before the position, and the picture stood at 22:17.5 for 7.6 s till the clock got
     * there; only the commands' "ready at 22:10.0" told.
     */
    const val STAGE_POSITION_MOVED = "position moved"

    /**
     * Played this far or more from where its seek sent it, a start says so (see STAGE_POSITION_MOVED): a keyframe re-seek is a seek of
     * its own, a resume's catch-up starts at its position
     */
    const val POSITION_MOVED_MIN_MS = 1_000L

    /**
     * How a mode switch the playback waited for ended (see onModeSwitchEnd)
     */
    const val MODE_SWITCH_REPORTED = "reported"
    const val MODE_SWITCH_TIMED_OUT = "timed out"

    /**
     * Made by the system for the surface's frame rate before the app asked for it (see AutoFrameRateController#onSystemSwitchMade)
     */
    const val MODE_SWITCH_BY_SYSTEM = "made by the system"
    private const val MAX_MODE_REPORTS = 3
    private const val APP_PACKAGE = "com.campsite1191.cove.smartyoutubetv2."

    /**
     * The methods that pass a seek on to the player (see describeSeekCaller): not what made it
     */
    private val SEEK_PASS_THROUGHS: Set<String> = java.util.HashSet(java.util.Arrays.asList(
            "setPositionMs", "setResumePositionMs", "seekTo", "onSeek", "run", "handleMessage", "dispatchMessage", "dispatchSeekTo"))

    /**
     * The whole of a fetch (see FetchStages#open): its stages are shown, not it
     */
    private const val FETCH = "fetch"
    private const val DETAIL_RETRY = "retry"

    /**
     * Of the formats stage whose fetch failed (see onFormatsFailed)
     */
    const val DETAIL_FAILED = "failed"

    /**
     * Of a segment not loaded whole when the video played
     */
    private const val DETAIL_LOADING = "still loading"

    /**
     * Of a stage that hadn't ended when the start was looked at or given up
     */
    const val DETAIL_GOING = "still going"

    /**
     * logcat cuts an entry at about 4 KB
     */
    private const val MAX_LOG_ENTRY = 3_000

    @VisibleForTesting
    @JvmField
    internal var sClock: Clock = Clock { SystemClock.elapsedRealtime() }

    @VisibleForTesting
    @JvmField
    internal var sWallClock: Clock = Clock { System.currentTimeMillis() }

    /**
     * In the clock's time
     */
    @VisibleForTesting
    @JvmField
    internal var sProcessStart: Clock = Clock { Process.getStartElapsedRealtime() }

    @VisibleForTesting
    @JvmField
    internal var sFetchStages: FetchStageSource = object : FetchStageSource {
        override fun take(videoId: String?): List<FetchStages.Stage> {
            return FetchStages.take(videoId)
        }

        override fun peek(videoId: String?): List<FetchStages.Stage> {
            return FetchStages.peek(videoId)
        }
    }

    @VisibleForTesting
    @JvmField
    internal var sScheduler: Scheduler = HandlerScheduler()

    /**
     * A start not playing 15 s after the user's action is late, then given up a minute after it, even when nothing happens any more
     * (e.g. a request hangs)
     */
    private val sGiveUp: Runnable = Runnable { giveUp() }

    @VisibleForTesting
    @JvmField
    internal val sLeaveBehind: Runnable = Runnable { leaveBehind() }

    /**
     * The network engine the player uses (see Utils#getEffectiveNetworkEngine)
     */
    @VisibleForTesting
    @JvmField
    internal var sEngine: EngineSource = EngineSource { getEffectiveEngine() }

    @VisibleForTesting
    @JvmField
    internal var sLoadHolds: LoadHoldSource = LoadHoldSource { fromMs, toMs -> LoadHolds.take(fromMs, toMs) }

    @VisibleForTesting
    @JvmField
    internal var sConnections: LoadHoldSource = LoadHoldSource { fromMs, toMs -> Connections.take(fromMs, toMs) }

    @VisibleForTesting
    @JvmField
    internal var sBackoffs: LoadHoldSource = LoadHoldSource { fromMs, toMs -> ServerBackoffs.take(fromMs, toMs) }

    @VisibleForTesting
    @JvmField
    internal var sLiveHeadWaits: LoadHoldSource = LoadHoldSource { fromMs, toMs -> LiveHeadWaits.take(fromMs, toMs) }

    @VisibleForTesting
    @JvmField
    internal var sInitResends: LoadHoldSource = LoadHoldSource { fromMs, toMs -> InitResends.take(fromMs, toMs) }

    @VisibleForTesting
    @JvmField
    internal var sProtection: ProtectionSource = ProtectionSource { videoId, fromMs, toMs ->
        ProtectionStatuses.take(videoId, fromMs, toMs)
    }

    @VisibleForTesting
    @JvmField
    internal var sLoadErrors: LoadHoldSource = LoadHoldSource { fromMs, toMs -> LoadErrors.take(fromMs, toMs) }

    @VisibleForTesting
    @JvmField
    internal var sRendererWaits: LoadHoldSource = LoadHoldSource { fromMs, toMs -> RendererWaits.take(fromMs, toMs) }

    @VisibleForTesting
    @JvmField
    internal var sRecorder: Recorder = Recorder { start -> save(start) }

    @VisibleForTesting
    @JvmField
    internal var sFramesRecorder: FramesRecorder = FramesRecorder { ts, frames -> saveFrames(ts, frames) }

    /**
     * The playback warm-ups of the run (see WarmUps in MediaServiceCore), for its first start
     */
    @VisibleForTesting
    @JvmField
    internal var sWarmUps: WarmUpSource = WarmUpSource { WarmUps.snapshot() }

    /**
     * The starts after the run's first that have its warm-ups too, as they are then: one still going when it was recorded (e.g. a
     * player's first preprocess, still going 95 s on when QJVVSYS7's first start gave up at 15 s) ends in a later one's (see build).
     * At most this many: one that never ends isn't in every start.
     */
    private const val MAX_WARM_UP_FOLLOW_UPS = 3
    private var sWarmUpFollowUps = 0

    /**
     * Where the device is at, for a start that never played (see DeviceCapabilities#buildStartState)
     */
    @VisibleForTesting
    @JvmField
    internal var sState: StateSource = StateSource { getState() }

    /**
     * Whether the heap holds a lot (see HeapContents#isHigh): a start says where the device is at then too, however it went (see build)
     */
    @VisibleForTesting
    @JvmField
    internal var sIsHeapHigh: HeapSource = HeapSource { HeapContents.isHigh() }

    /**
     * How the process before this one ended, for the run's first start (see AppExits#describePreviousExit)
     */
    @VisibleForTesting
    @JvmField
    internal var sPreviousExit: StateSource = StateSource { getPreviousExit() }

    /**
     * The player's last check of whether to start (see StartPlaybackCheck#describe)
     */
    @VisibleForTesting
    @JvmField
    internal var sStartCheck: TextSource = TextSource { StartPlaybackCheck.describe() }

    /**
     * The create, configure and start times of the last decoder init of a track type (see CodecInitTimes#last)
     */
    @VisibleForTesting
    @JvmField
    internal var sCodecInit: CodecInitSource = CodecInitSource { trackType -> CodecInitTimes.last(trackType) }

    /**
     * Told whether a start is going on (see #updateStartInProgress)
     */
    @VisibleForTesting
    @JvmField
    internal var sStartProgress: StartProgressSink = StartProgressSink { isInProgress -> tellStartInProgress(isInProgress) }

    /**
     * What sStartProgress was told last
     */
    private var sIsStartInProgressTold = false

    /**
     * A start replaces the one going on (see #start): not told in between
     */
    private var sIsReplacing = false

    @VisibleForTesting
    @JvmField
    internal val sPollStartCheck: Runnable = Runnable { pollStartCheck() }

    /**
     * The application's (no activity kept), for the log of the starts
     */
    @SuppressLint("StaticFieldLeak")
    private var sContext: Context? = null

    @Nullable
    private var sListener: Listener? = null
    private var sHasStarted = false

    @Nullable
    private var sTimer: Timer? = null

    /**
     * The thread the last fetch of formats runs on, and when it began there (see #onFetchRunning): set on that thread, read on the
     * main one
     */
    @Nullable
    @Volatile
    private var sFetchThread: FetchThread? = null

    /**
     * Of a queue still going, the frames of the fetch's thread told (see #describeWait)
     */
    private const val MAX_WAIT_FRAMES = 3

    /**
     * The last ones that played, by video, till their first seconds are measured (see #onFrames): when a video starts before the
     * one before is measured, the one before still is. Their time, see VideoStart#ts.
     */
    private val sPlayed = LinkedHashMap<String, Long>()
    private const val MAX_PLAYED = 4

    /**
     * The video that played last, till the app loads it again (see #onReload)
     */
    @Nullable
    private var sReloadableId: String? = null

    /**
     * The video whose start gave up (see #abandon), and when that start began: its reloads are timed, only the one that plays recorded,
     * with how many it took (QYZPW0FN: four reloads in an outage left no start, the recovery's time not known). -1 for none.
     */
    @Nullable
    private var sRecoveryId: String? = null
    private var sRecoveryFromMs = -1L
    private var sRecoveryReloads = 0

    /**
     * Of each kind of first segment (see CHUNK_STAGES) since the player was prepared, timed or not (a start is given up after 15 s):
     * it started to load, and it loaded (see #isOneTrackStuck)
     */
    private val sIsChunkStarted = BooleanArray(CHUNK_STAGES.size)
    private val sIsChunkDone = BooleanArray(CHUNK_STAGES.size)

    /**
     * When the player was prepared, in the clock's time: a load of the source before is told after it
     */
    private var sPreparedMs = -1L

    /**
     * Of the open stage's steps running (see timeOpenValue): main thread only
     */
    private var sOpenStepDepth = 0

    fun interface Clock {
        fun now(): Long
    }

    /**
     * Where the video starts and what with, at its first frame
     */
    class FirstFrame @VisibleForTesting internal constructor(
        /**
         * In ms into the video, -1 when not known
         */
        @JvmField
        internal val positionMs: Long,
        /**
         * E.g. "3840x2160 vp09 60fps"
         */
        @JvmField
        @Nullable
        internal val video: String?,
        @JvmField
        internal val videoBitrateKbps: Int,
        /**
         * The frames decoded only to reach the position, and when the first of them was, in the clock's time (-1 for none)
         */
        @JvmField
        internal val skippedFrames: Int,
        @JvmField
        internal val skipStartMs: Long
    ) {
        companion object {
            /**
             * @param format the video's, null when not known
             * @param skipStartMs [SystemClock.elapsedRealtime] of the first frame skipped, -1 for none
             */
            @JvmStatic
            fun of(positionMs: Long, format: Format?, skippedFrames: Int, skipStartMs: Long): FirstFrame {
                val bitrateKbps = if (format != null && format.bitrate > 0) format.bitrate / 1000 else -1

                return FirstFrame(positionMs, PlayerFailure.describeVideo(format), bitrateKbps, skippedFrames, skipStartMs)
            }
        }
    }

    internal fun interface EngineSource {
        fun get(): String?
    }

    internal fun interface LoadHoldSource {
        fun take(fromMs: Long, toMs: Long): List<VideoStart.Stage>
    }

    internal fun interface ProtectionSource {
        fun take(videoId: String?, fromMs: Long, toMs: Long): List<VideoStart.Stage>
    }

    internal interface FetchStageSource {
        fun take(videoId: String?): List<FetchStages.Stage>

        /**
         * The fetch going on: its stages so far, the ones still going too
         */
        fun peek(videoId: String?): List<FetchStages.Stage>
    }

    internal interface Scheduler {
        fun schedule(task: Runnable, delayMs: Long)

        fun cancel(task: Runnable)
    }

    private class HandlerScheduler : Scheduler {
        private var mHandler: Handler? = null

        override fun schedule(task: Runnable, delayMs: Long) {
            getHandler().postDelayed(task, delayMs)
        }

        override fun cancel(task: Runnable) {
            getHandler().removeCallbacks(task)
        }

        private fun getHandler(): Handler {
            val handler = mHandler

            if (handler != null) {
                return handler
            }

            val newHandler = Handler(Looper.getMainLooper())
            mHandler = newHandler

            return newHandler
        }
    }

    internal fun interface Recorder {
        fun record(start: VideoStart)
    }

    internal fun interface FramesRecorder {
        fun record(ts: Long, frames: JSONObject)
    }

    internal fun interface WarmUpSource {
        fun get(): List<WarmUps.Run>
    }

    internal fun interface StateSource {
        fun get(): JSONObject?
    }

    internal fun interface HeapSource {
        fun isHigh(): Boolean
    }

    internal fun interface TextSource {
        fun get(): String?
    }

    internal fun interface CodecInitSource {
        /**
         * @return {createMs, configureMs, startMs}, null for none
         */
        fun last(trackType: Int): LongArray?
    }

    internal fun interface StartProgressSink {
        fun set(isInProgress: Boolean)
    }

    interface Listener {
        /**
         * The user started a video
         */
        fun onStart()

        /**
         * The video plays, or never did and was given up: how long it took, and where the time went (see VideoStart#outcome)
         */
        fun onTimed(start: VideoStart)
    }

    /**
     * Of the start going on: its stages are kept in the clock's time till it ends
     */
    private class Timer(
        val videoId: String,
        val trigger: String,
        val t0: Long,
        val ts: Long,
        val isFirstOfRun: Boolean,
        val sinceProcessStartMs: Long
    ) {
        /**
         * Where it was opened from (see VideoStart#origin), null for none
         */
        @Nullable
        var origin: String? = null
        val groups = ArrayList<Group>()
        var fetchMs = -1L

        /**
         * What the threads of the tasks were busy with when the formats were asked for (see RxHelper#describeLoad), null when unknown
         */
        @Nullable
        var fetchLoad: String? = null
        var fetches = 0

        /**
         * When the player screen's engine was up (see #onEngineInitialized), -1 for none: formats there before it reach the player after
         * the main thread's messages since (see MainThreadHolds#takeFormatsWait)
         */
        var engineUpMs = -1L
        var prepareMs = -1L
        var firstFrameMs = -1L
        var playingMs = -1L

        /**
         * Since it's been ready and paused (see #onPlayerState), -1 when it isn't
         */
        var pausedMs = -1L

        /**
         * As the player was last told (see #onPlayerState), null before; the pauses and plays told as rows
         */
        @Nullable
        var playWhenReady: Boolean? = null
        var playPauses = 0

        /**
         * Since its screen has been behind another (see #onViewPaused), -1 when it isn't
         */
        var behindMs = -1L
        var modeSwitchMs = -1L

        /**
         * Of the mode switch going on: the mode asked for, and the ones the display reported (see onDisplayModeReported)
         */
        @Nullable
        var modeSwitchMode: String? = null

        /**
         * The display's mode it switched from, null when not known
         */
        @Nullable
        var modeSwitchFrom: String? = null
        val modeReports = ArrayList<String>(2)

        /**
         * Since the playback has been held by auto frame rate's pause (see #onAfrPauseStart), -1 when it isn't, and the row's detail
         */
        var afrPauseMs = -1L

        @Nullable
        var afrPauseDetail: String? = null

        /**
         * The player's last check of whether to start that said no, after its first frame (see #pollStartCheck), null for none
         */
        @Nullable
        var startCheck: String? = null

        /**
         * When the player's check said start after it said no (e.g. ready, held by the AFR pause or paused), -1 while it says no or
         * never did: the wait for the load control ended there
         */
        var startCheckEndMs = -1L

        /**
         * Of its first frame (see FirstFrame)
         */
        var positionMs = -1L

        /**
         * Where its last seek sent it, -1 for none (see #onPlaying)
         */
        var seekToMs = -1L

        @Nullable
        var video: String? = null
        var videoBitrateKbps = -1

        /**
         * Of each kind of first segment (see CHUNK_STAGES): loaded, and when it started to, -1 till then (SABR streams a response for
         * long, past the first frame)
         */
        val isChunkLoaded = BooleanArray(CHUNK_STAGES.size)
        val chunkLoadMs = LongArray(CHUNK_STAGES.size)

        /**
         * Where in the media the first segment of each kind begins, -1 for not known (an init segment's, one not asked yet): 1K88X8R9 #1,
         * a live seek's audio began 4.9 s past its target and the picture stood 4.6 s, and whether a video segment was skipped wasn't
         * known
         */
        val chunkMediaMs = LongArray(CHUNK_STAGES.size)

        /**
         * Of the init segments' loads after the first one, by track (see INIT_AGAIN_STAGES): how many, their bytes, and from the start
         * of the first to the end of the last
         */
        val initAgainLoads = IntArray(INIT_AGAIN_STAGES.size)
        val initAgainBytes = LongArray(INIT_AGAIN_STAGES.size)
        val initAgainStartMs = LongArray(INIT_AGAIN_STAGES.size)
        val initAgainEndMs = LongArray(INIT_AGAIN_STAGES.size)

        /**
         * Of each track's first init segment load, what its SABR response held (see #onInitParts), null for not known
         */
        val initFirstParts = arrayOfNulls<String>(INIT_AGAIN_STAGES.size)

        /**
         * Of the media segments' loads after the first one, by track (see MORE_CHUNK_STAGES): how many, their bytes, and from the
         * start of the first to the end of the last
         */
        val moreChunkLoads = IntArray(MORE_CHUNK_STAGES.size)
        val moreChunkBytes = LongArray(MORE_CHUNK_STAGES.size)
        val moreChunkStartMs = LongArray(MORE_CHUNK_STAGES.size)
        val moreChunkEndMs = LongArray(MORE_CHUNK_STAGES.size)
        var hasVideoDecoder = false
        var seeks = 0

        /**
         * Of the loads cancelled (see #onLoadCanceled)
         */
        var cancelledLoads = 0

        /**
         * What the resume made of its keyframe (see #onKeyframeResume), null for nothing told
         */
        @Nullable
        var keyframeResume: String? = null

        /**
         * Not playing at MAX_START_MS: timed on (see #giveUp)
         */
        var isLate = false
        var isCached = false
        var client: String? = null
        var protocol: String? = null

        /**
         * Of the player, when it was prepared
         */
        @Nullable
        var engine: String? = null

        /**
         * Of a reload: why (see VideoStart#reason)
         */
        @Nullable
        var reason: String? = null

        /**
         * A reload after a start that gave up (see sRecoveryId): recorded only if it plays
         */
        var isRecovery = false

        init {
            Arrays.fill(chunkLoadMs, -1L)
            Arrays.fill(chunkMediaMs, -1L)
        }

        fun open(name: String, detail: String?, startMs: Long): Group {
            val group = Group(name, detail, startMs)
            groups.add(group)
            return group
        }

        /**
         * The last one of the name, ended or not
         */
        fun findLast(name: String): Group? {
            for (i in groups.size - 1 downTo 0) {
                val group = groups[i]

                if (group.name == name) {
                    return group
                }
            }

            return null
        }

        fun findOpen(name: String): Group? {
            for (i in groups.size - 1 downTo 0) {
                val group = groups[i]

                if (group.endMs < 0 && group.name == name) {
                    return group
                }
            }

            return null
        }

        fun close(name: String, endMs: Long) {
            val group = findOpen(name)

            if (group != null) {
                group.endMs = endMs
            }
        }
    }

    /**
     * A stage of the start and the ones in it
     */
    private class Group(val name: String, var detail: String?, val startMs: Long) {
        var endMs = -1L
        val children = ArrayList<VideoStart.Stage>()
    }

    /**
     * For the log of the starts
     */
    @JvmStatic
    fun init(context: Context) {
        if (context != null) {
            sContext = context.applicationContext
        }

        SabrStream.setBackoffListener { backoffMs -> ServerBackoffs.onBackoff(backoffMs) }
        DefaultSabrChunkSource.setLiveHeadWaitListener(object : DefaultSabrChunkSource.LiveHeadWaitListener {
            override fun onLiveHeadWait(trackType: Int, waitMs: Long) {
                LiveHeadWaits.onWait(trackType, waitMs)
            }
        })
        SabrStream.setProtectionStatusListener { videoId, status -> ProtectionStatuses.onStatus(videoId, status) }
        RendererReadiness.setListener(object : RendererReadiness.Listener {
            override fun onReadiness(trackType: Int, isReady: Boolean) {
                RendererWaits.onReadiness(trackType, isReady)
            }
        })
        // Where a Cronet opening's time went
        CronetManager.setRequestFinishedListener { info -> Connections.onRequestFinished(info) }
        // Each /next as it went, kept with its play
        NextRequests.init()
        // Which Rx task held the main thread (see MainThreadHolds)
        MainThreadRxTasks.install()
        // When and how the run's client changed (see VideoLoaderController#describeClientReason)
        RunClient.init()
        Plays.init(context)
    }

    @JvmStatic
    fun setListener(listener: Listener?) {
        sListener = listener
    }

    /**
     * The user started the video: a start before it is given up. One going on that hasn't played is replaced.
     *
     * @param trigger see VideoStart#TRIGGER_OPEN
     */
    @JvmStatic
    fun start(videoId: String?, trigger: String) {
        start(videoId, trigger, null)
    }

    /**
     * @param origin of a video opened from a row or a grid, its kind (see VideoStart#originOf), null for none
     */
    @JvmStatic
    fun start(videoId: String?, trigger: String, origin: String?) {
        // The services aren't told the one before is over, then a start again: a poToken refresh put off would run in between
        sIsReplacing = true

        try {
            abandon(VideoStart.OUTCOME_REPLACED)
        } finally {
            sIsReplacing = false
        }

        if (videoId == null) {
            updateStartInProgress()
            return
        }

        if (sRecoveryId != null && sRecoveryId != videoId) {
            sRecoveryId = null // another video: that one's reloads are over
        }

        val now = sClock.now()
        val isFirstOfRun = !sHasStarted
        sHasStarted = true
        val processStart = sProcessStart.now()
        var t0 = now
        var actual = trigger

        if (VideoStart.TRIGGER_COLD_INTENT == trigger) {
            if (isFirstOfRun && processStart > 0 && now >= processStart && now - processStart <= MAX_COLD_START_MS) {
                t0 = processStart
            } else {
                actual = VideoStart.TRIGGER_INTENT
            }
        }

        val timer = Timer(videoId, actual, t0, sWallClock.now() - (now - t0), isFirstOfRun,
                if (processStart > 0 && t0 >= processStart) t0 - processStart else -1)
        sTimer = timer
        timer.origin = origin
        updateStartInProgress()

        if (t0 != now) {
            timer.open(STAGE_APP_START, null, t0).endMs = now
        }

        sScheduler.cancel(sGiveUp)
        sScheduler.schedule(sGiveUp, Math.max(0L, MAX_START_MS - (now - t0)))

        sListener?.onStart()
    }

    /**
     * The app loads the video that played again (see VideoLoaderController#reloadVideo and #restartEngine), e.g. the error fixer after
     * the SABR server asked it to: timed as a start of its own, how long the picture was gone and whether it came back. One still
     * starting goes on (see #onFetch). Once per time it played: a reload that doesn't play isn't timed again (an ended live stream is
     * reloaded every 30 s).
     */
    @JvmStatic
    fun onReload(videoId: String?) {
        onReload(videoId, null)
    }

    /**
     * @param reason why it's loaded again, e.g. the kind of failure the error fixer acted on (see VideoStart#reason), null when not known
     */
    @JvmStatic
    fun onReload(videoId: String?, reason: String?) {
        onReload(videoId, reason, 0L)
    }

    /**
     * @param putOffMs of an engine restart the user's keys put off (see VideoLoaderController#deferRestartForKeys), how long after it
     *                 was due it ran, 0 for none: a moment at its start says so (see STAGE_RESTART_PUT_OFF)
     */
    @JvmStatic
    fun onReload(videoId: String?, reason: String?, putOffMs: Long) {
        if (videoId == null || getTimer(videoId) != null) {
            return
        }

        val isRecovery = videoId != sReloadableId && videoId == sRecoveryId &&
                sClock.now() - sRecoveryFromMs <= MAX_RECOVERY_MS

        if (videoId != sReloadableId && !isRecovery) {
            return
        }

        sReloadableId = null
        start(videoId, VideoStart.TRIGGER_RELOAD)

        val timer = sTimer

        if (timer != null) {
            timer.reason = reason
            timer.isRecovery = isRecovery

            if (putOffMs > 0) {
                timer.open(STAGE_RESTART_PUT_OFF, "$putOffMs ms, by the user's keys", timer.t0).endMs = timer.t0
            }
        }

        if (isRecovery) {
            sRecoveryReloads++
        }
    }

    /**
     * The video waits for the player to start (see VideoLoaderController#onNewVideo)
     */
    @JvmStatic
    fun onEngineWait(videoId: String?) {
        val timer = getTimer(videoId)

        if (timer != null && timer.findOpen(STAGE_PLAYER_SCREEN) == null) {
            timer.open(STAGE_PLAYER_SCREEN, null, sClock.now())
            // What holds the main thread while it opens, told on its row (see #onEngineInitialized)
            MainThreadHolds.onScreenOpening()
        }
    }

    /**
     * Released while the video starts, it's restarted (e.g. by the error fixer). Released for good, the start is cancelled.
     */
    @JvmStatic
    fun onEngineReleased() {
        val timer = getTimer()

        if (timer != null && timer.findOpen(STAGE_PLAYER_SCREEN) == null) {
            timer.open(STAGE_ENGINE_RESTART, null, sClock.now())
        }
    }

    /**
     * The player released for a restart (see #onEngineReleased) is gone, and the next one is built: the restart's two parts are told
     * apart. CQ4YADYT #1: a 5.2 s restart, and nothing told what took it.
     */
    @JvmStatic
    fun onEngineReleaseEnded() {
        val timer = getTimer()
        val restart = timer?.findOpen(STAGE_ENGINE_RESTART)

        if (restart != null && restart.children.isEmpty()) {
            restart.children.add(VideoStart.Stage(STAGE_ENGINE_RELEASE, null, 1, restart.startMs, sClock.now()))
        }
    }

    @JvmStatic
    fun onEngineInitialized() {
        val timer = getTimer() ?: return
        val now = sClock.now()
        val screen = timer.findOpen(STAGE_PLAYER_SCREEN)
        val restart = timer.findOpen(STAGE_ENGINE_RESTART)

        if (restart != null && restart.children.size == 1) {
            restart.children.add(VideoStart.Stage(STAGE_ENGINE_BUILD, null, 1, restart.children[0].endMs, now))
        }

        if (screen != null) {
            // E.g. "held 4.6 s by Handler (android.app.ActivityThread$H) null: 159": 35T6R91C's screen took 5.1 s and 7.7 s+ at a run's
            // first video, and nothing told what held it
            screen.detail = MainThreadHolds.takeScreenHold()
            // What runs from here till the formats reach the player (see #onFormats)
            timer.engineUpMs = now
            MainThreadHolds.onFormatsWaiting()
        }

        timer.close(STAGE_PLAYER_SCREEN, now)
        timer.close(STAGE_ENGINE_RESTART, now)
    }

    private class FetchThread(val videoId: String, val thread: Thread, val startMs: Long)

    /**
     * The fetch of the video's formats began on its thread (see MediaServiceManager#getFormatInfoObserveNow), before its own stages (see
     * FetchStages#open): a long queue then says whether it waited for a thread or on it (see #getQueueDetail). Any thread: the fetch's.
     */
    @JvmStatic
    fun onFetchRunning(videoId: String?) {
        if (videoId != null) {
            sFetchThread = FetchThread(videoId, Thread.currentThread(), sClock.now())
        }
    }

    /**
     * The formats of the video are fetched (again, for a reload before it played)
     */
    @JvmStatic
    fun onFetch(videoId: String?) {
        val timer = getTimer(videoId) ?: return
        val now = sClock.now()
        val replaced = timer.findOpen(STAGE_FORMATS)

        if (replaced != null) {
            // What its fetch was at when it was replaced, its stages so far (see getFetchSoFar): 4MCWXHZB 19:26:07, a formats stage of
            // 42 s "replaced" with nothing in it, the retry then waiting 4.7 s for the lock that fetch still held
            replaced.children.addAll(getFetchSoFar(timer, now))
            replaced.endMs = now
            replaced.detail = "replaced"
        }

        timer.fetches++
        timer.fetchMs = now
        timer.fetchLoad = RxHelper.describeLoad()
        timer.open(STAGE_FORMATS, if (timer.fetches > 1) DETAIL_RETRY else null, now)
    }

    /**
     * The formats reached the player: the stages of their fetch are the start's
     *
     * @param client the one they're from, e.g. TV
     */
    @JvmStatic
    fun onFormats(videoId: String?, client: String?) {
        onFormats(videoId, client, 0L)
    }

    /**
     * @param createdTimeMs when the formats were made, on the wall clock (see MediaItemFormatInfo#getCreatedTimeMs), 0 for not known
     */
    @JvmStatic
    fun onFormats(videoId: String?, client: String?, createdTimeMs: Long) {
        val timer = getTimer(videoId)

        if (timer == null || timer.fetchMs < 0) {
            return
        }

        val now = sClock.now()
        val lastFetchEndMs = closeFormats(timer, videoId, now, null)

        // There before the player's engine was up (e.g. cached): what the main thread ran from then till they were brought, e.g. "4
        // messages before, the longest 85 ms by …"
        val formatsWait = MainThreadHolds.takeFormatsWait()
        val isBeforeEngine = timer.engineUpMs >= 0 && lastFetchEndMs >= 0 && lastFetchEndMs <= timer.engineUpMs

        if (lastFetchEndMs >= 0 && now > lastFetchEndMs) {
            timer.findLast(STAGE_FORMATS)!!.children.add(VideoStart.Stage(STAGE_TO_PLAYER, if (isBeforeEngine) formatsWait else null, 1,
                    lastFetchEndMs, now))
        }

        // Made before the fetch began: how old they are. A reload 11.5 h after a pause got formats in 13 ms with no row to say where
        // from, and the server sent it no media (S4PGCB6X #1).
        val ageMs = if (createdTimeMs > 0) sWallClock.now() - createdTimeMs else -1L

        if (ageMs - (now - timer.fetchMs) >= REUSED_MIN_MS) {
            timer.findLast(STAGE_FORMATS)!!.children.add(VideoStart.Stage(STAGE_REUSED, "made " + formatAge(ageMs) + " ago", 1, now,
                    now))
        }

        timer.client = client
        timer.open(STAGE_OPEN, null, now)
    }

    /**
     * Of a live stream's formats, or ones of a stream that was live: "live", or "ended" (see #describeLiveState). A moment of the
     * formats' stage, after #onFormats. KZQW70NM: a DVR resume 32 min behind the end waited on "live head" rows, and nothing said whether
     * the formats were still live's.
     */
    @JvmStatic
    fun onLiveState(videoId: String?, liveState: String?) {
        val timer = getTimer(videoId)

        if (timer == null || liveState == null) {
            return
        }

        val formats = timer.findLast(STAGE_FORMATS)

        if (formats != null) {
            val now = sClock.now()
            formats.children.add(VideoStart.Stage(STAGE_LIVE_STATE, liveState, 1, now, now))
        }
    }

    /**
     * Why the formats came from another client than the order's first, e.g. "moved for the video", "after TV http_403": a moment of the
     * formats' stage. Y82PWJXE's videos started on TV_SAMSUNG, whose DASH refused them, and nothing said why not on TV.
     */
    @JvmStatic
    fun onClientReason(videoId: String?, reason: String?) {
        val timer = getTimer(videoId)

        if (timer == null || reason == null) {
            return
        }

        val formats = timer.findLast(STAGE_FORMATS)

        if (formats != null) {
            val now = sClock.now()
            formats.children.add(VideoStart.Stage(STAGE_CLIENT_REASON, reason, 1, now, now))
        }
    }

    /**
     * The user was shown a notice as the video started, e.g. "poToken: TLS failed (www.google.com)" (see
     * VideoLoaderController#showPoTokenNetworkFailure): a moment. 7R8WXK5J: BotGuard's www.google.com was refused, and nothing told
     * whether the user was told so.
     */
    @JvmStatic
    fun onNotice(videoId: String?, detail: String) {
        val timer = getTimer(videoId) ?: return
        val now = sClock.now()
        timer.open(STAGE_NOTICE, detail, now).endMs = now
    }

    /**
     * The video starts no higher than a lowering for the line's speed went to (see ErrorFixerController#applyLineCap), e.g. "1080p30
     * vp9, lowered 3 min ago": a moment. 0X2AC3EJ: a capped start read as a lower format with no reason.
     */
    @JvmStatic
    fun onLineCap(videoId: String?, detail: String) {
        val timer = getTimer(videoId) ?: return
        val now = sClock.now()
        timer.open(STAGE_LINE_CAP, detail, now).endMs = now
    }

    /**
     * @param isLive the formats are a live stream's
     * @param isLiveContent they're of a stream that is or was live
     * @param wasListedLive the video was listed as live (e.g. its card)
     * @return "live", "ended" (listed live or live content, its formats not live), null for a video that was never live
     */
    @JvmStatic
    @Nullable
    fun describeLiveState(isLive: Boolean, isLiveContent: Boolean, wasListedLive: Boolean): String? {
        if (isLive) {
            return "live"
        }

        return if (isLiveContent || wasListedLive) "ended" else null
    }

    /**
     * E.g. "11h36m", "4m05s", "35s"
     */
    @VisibleForTesting
    internal fun formatAge(ageMs: Long): String {
        val seconds = ageMs / 1_000

        if (seconds < 60) {
            return "$seconds" + "s"
        }

        val minutes = seconds / 60

        if (minutes < 60) {
            return String.format(Locale.US, "%dm%02ds", minutes, seconds % 60)
        }

        return String.format(Locale.US, "%dh%02dm", minutes / 60, minutes % 60)
    }

    /**
     * Of a step's result (see timeOpenValue)
     */
    fun interface Step<T> {
        fun run(): T
    }

    /**
     * A step of the open stage (see STAGE_OPEN), on the main thread: its time is a stage in it, inside the step it runs in. On the
     * first start after a launch, open took 1374 ms (AWHPECZK NWQCGxvVVeo) with nothing to say where the main thread went.
     *
     * @param detail e.g. a controller's name, null for none
     */
    @JvmStatic
    fun timeOpenStep(name: String, detail: String?, step: Runnable) {
        timeOpenValue<Unit?>(name, detail) {
            step.run()
            null
        }
    }

    /**
     * A step of the open stage that gives a result, e.g. the media source (see timeOpenStep)
     */
    @JvmStatic
    fun <T> timeOpenValue(name: String, detail: String?, step: Step<T>): T {
        val timer = getTimer()
        val open = timer?.findOpen(STAGE_OPEN) ?: return step.run()
        val startMs = sClock.now()
        sOpenStepDepth++

        try {
            return step.run()
        } finally {
            sOpenStepDepth--
            val endMs = sClock.now()
            val depth = sOpenStepDepth + 1

            if (depth == 1 || endMs - startMs >= MIN_INNER_STEP_MS) {
                open.children.add(VideoStart.Stage(name, detail, depth, startMs, endMs))
            }
        }
    }

    /**
     * The fetch failed (see ErrorFixerController.runFormatErrorAction): the formats stage ends there with the fetch's stages, not when the
     * user leaves. No client plays it: the start ends, unplayable. Another error (e.g. no network) is fetched again (see onFetch).
     *
     * @param isUnplayable every client said it can't be played (e.g. members only)
     */
    @JvmStatic
    fun onFormatsFailed(videoId: String?, isUnplayable: Boolean) {
        val timer = getTimer(videoId)

        if (timer == null || timer.fetchMs < 0) {
            return
        }

        closeFormats(timer, videoId, sClock.now(), DETAIL_FAILED)

        if (isUnplayable) {
            abandon(VideoStart.OUTCOME_UNPLAYABLE)
        }
    }

    /**
     * The formats stage ends now, with the stages of its fetch
     *
     * @param detail of the stage, e.g. DETAIL_FAILED, null for none
     * @return when the last fetch ended, -1 when not known
     */
    private fun closeFormats(timer: Timer, videoId: String?, now: Long, detail: String?): Long {
        val formats = timer.findOpen(STAGE_FORMATS) ?: timer.open(STAGE_FORMATS, null, timer.fetchMs)
        formats.endMs = now

        if (detail != null) {
            formats.detail = detail
        }

        var firstFetchMs = -1L
        var lastFetchEndMs = -1L
        val fetched = ArrayList<FetchStages.Stage>()

        for (stage in sFetchStages.take(videoId)) {
            // Of this fetch, not of one before (e.g. the history's)
            if (stage.startMs < timer.fetchMs || stage.endMs > now) {
                continue
            }

            if (stage.depth == 0 && FETCH == stage.name) {
                firstFetchMs = if (firstFetchMs < 0) stage.startMs else Math.min(firstFetchMs, stage.startMs)
                lastFetchEndMs = Math.max(lastFetchEndMs, stage.endMs)
            } else {
                fetched.add(stage)
            }
        }

        if (firstFetchMs > timer.fetchMs) {
            formats.children.add(VideoStart.Stage(STAGE_QUEUE, getQueueDetail(timer, firstFetchMs, null), 1, timer.fetchMs,
                    firstFetchMs))
        }

        for (stage in fetched) {
            formats.children.add(VideoStart.Stage(stage.name, stage.detail, Math.max(1, stage.depth), stage.startMs, stage.endMs))
            timer.isCached = timer.isCached or ("cached" == stage.name)
        }

        return lastFetchEndMs
    }

    /**
     * The formats are of a live stream or a premiere that hasn't begun (see VideoLoaderController#isUpcoming): the start ends, with
     * nothing to play yet
     */
    @JvmStatic
    fun onUpcoming(videoId: String?) {
        if (getTimer(videoId) != null) {
            abandon(VideoStart.OUTCOME_UPCOMING)
        }
    }

    /**
     * How the formats are played, e.g. sabr (see PlayerFailure#PROTOCOL_SABR). Null for none: the video can't be played.
     */
    @JvmStatic
    fun onProtocol(protocol: String?) {
        val timer = getTimer() ?: return

        if (protocol == null) {
            abandon(VideoStart.OUTCOME_UNPLAYABLE) // It loads another one, or reloads later
            return
        }

        timer.protocol = protocol
    }

    /**
     * The player buffers the formats
     */
    @JvmStatic
    fun onPrepare() {
        onPrepare(null)
    }

    /**
     * @param engine the network engine the source's requests go over (see PlayerMediaSourceFactory#getBuiltEngine), null when not known:
     *               the one the settings give then
     */
    @JvmStatic
    fun onPrepare(engine: String?) {
        Arrays.fill(sIsChunkStarted, false)
        Arrays.fill(sIsChunkDone, false)
        sPreparedMs = sClock.now()
        val timer = getTimer() ?: return
        timer.engine = engine ?: sEngine.get()
        val now = sClock.now()
        timer.close(STAGE_OPEN, now)
        val replaced = timer.findOpen(STAGE_BUFFERING)

        if (replaced != null) {
            // What it waited for when it was replaced (e.g. reloaded by the error fixer): a segment that never came
            replaced.children.addAll(getBufferingExtras(timer, now))
            replaced.endMs = now
            replaced.detail = "replaced"
        }

        timer.open(STAGE_BUFFERING, null, now)
        timer.prepareMs = now
        timer.firstFrameMs = -1
        timer.playingMs = -1

        // A late one's pause is over with its player: given up at its minute again (see #onPlayerState)
        if (timer.isLate && timer.pausedMs >= 0) {
            sScheduler.cancel(sGiveUp)
            sScheduler.schedule(sGiveUp, Math.max(0L, MAX_RECORDED_MS - (now - timer.t0)))
        }

        timer.pausedMs = -1
        timer.positionMs = -1
        timer.video = null
        timer.videoBitrateKbps = -1
        Arrays.fill(timer.isChunkLoaded, false)
        Arrays.fill(timer.chunkLoadMs, -1L)
        Arrays.fill(timer.chunkMediaMs, -1L)
        Arrays.fill(timer.initAgainLoads, 0)
        Arrays.fill(timer.initAgainBytes, 0L)
        Arrays.fill(timer.initFirstParts, null)
        Arrays.fill(timer.moreChunkLoads, 0)
        Arrays.fill(timer.moreChunkBytes, 0L)
        timer.hasVideoDecoder = false
        timer.keyframeResume = null
        timer.startCheck = null
        timer.startCheckEndMs = -1
        sScheduler.cancel(sPollStartCheck)
    }

    /**
     * A segment starts loading, in the clock's time
     *
     * @param isInit its initialization (the format's header), not its media
     */
    @JvmStatic
    fun onLoadStarted(isInit: Boolean, isVideo: Boolean, isAudio: Boolean, startMs: Long) {
        onLoadStarted(isInit, isVideo, isAudio, startMs, -1L)
    }

    /**
     * @param mediaStartMs where in the media the segment begins, -1 for not known
     */
    @JvmStatic
    fun onLoadStarted(isInit: Boolean, isVideo: Boolean, isAudio: Boolean, startMs: Long, mediaStartMs: Long) {
        val timer = getTimer()
        val chunk = chunkOf(isInit, isVideo, isAudio)

        if (chunk >= 0 && startMs >= sPreparedMs) {
            // An init asked for again before its track's first segment came isn't loaded, whatever the load before it said: SABR's
            // server answered that one with no init segment, only its other parts (and often a wait), and the chunk source asks
            // again. V6Q9HA5D #3: the audio's init was "done" in 37 ms with under 500 bytes and asked again for 11 s more while the
            // video's first chunk had loaded at 100 Mbps, so the track wasn't seen as stuck (see #isOneTrackStuck), and the start
            // waited for a network that was there, 2m33s. Not one asked again later (e.g. another format's): the track had loaded.
            if (isInit && sIsChunkStarted[chunk] && !sIsChunkDone[chunkOf(false, isVideo, isAudio)]) {
                sIsChunkDone[chunk] = false
            }

            sIsChunkStarted[chunk] = true
        }

        if (timer == null || chunk < 0 || timer.prepareMs < 0 || startMs < timer.prepareMs) {
            return
        }

        if (timer.chunkLoadMs[chunk] < 0) {
            timer.chunkLoadMs[chunk] = startMs
            timer.chunkMediaMs[chunk] = if (isInit || isSabr(timer)) -1 else mediaStartMs
        }
    }

    /**
     * A segment loaded, in the clock's time
     *
     * @param isInit its initialization (the format's header), not its media
     */
    @JvmStatic
    fun onLoad(isInit: Boolean, isVideo: Boolean, isAudio: Boolean, startMs: Long, endMs: Long, bytes: Long) {
        onLoad(isInit, isVideo, isAudio, startMs, endMs, bytes, -1L)
    }

    /**
     * @param mediaStartMs where in the media the segment begins, -1 for not known: told on the first one's row, e.g. "162 KB, from
     *                     9:07:05.0"
     */
    @JvmStatic
    fun onLoad(isInit: Boolean, isVideo: Boolean, isAudio: Boolean, startMs: Long, endMs: Long, bytes: Long,
               mediaStartMs: Long) {
        onLoad(isInit, isVideo, isAudio, startMs, endMs, bytes, mediaStartMs, false)
    }

    /**
     * @param isSegmentStart mediaStartMs is where its segment began as the server said (SABR's media header, see SabrSegmentTimes), not
     *                       its chunk's start, which SABR guesses when it's asked for
     */
    @JvmStatic
    fun onLoad(isInit: Boolean, isVideo: Boolean, isAudio: Boolean, startMs: Long, endMs: Long, bytes: Long,
               mediaStartMs: Long, isSegmentStart: Boolean) {
        val timer = getTimer()
        val chunk = chunkOf(isInit, isVideo, isAudio)

        if (chunk >= 0 && startMs >= sPreparedMs) {
            sIsChunkDone[chunk] = true
        }

        if (timer == null || chunk < 0 || timer.prepareMs < 0 || startMs < timer.prepareMs) {
            return
        }

        if (timer.isChunkLoaded[chunk]) {
            if (isInit) {
                addInitAgain(timer, chunk, startMs, endMs, bytes)
            } else {
                // After the init segments in CHUNK_STAGES: the video's, then the audio's
                addMoreChunk(timer, chunk - INIT_AGAIN_STAGES.size, startMs, endMs, bytes)
            }

            return
        }

        timer.isChunkLoaded[chunk] = true
        val mediaMs = if (!isInit && (isSegmentStart || !isSabr(timer)) && mediaStartMs >= 0) mediaStartMs else timer.chunkMediaMs[chunk]
        addToBuffering(timer, CHUNK_STAGES[chunk], withMediaStart(formatBytes(bytes), mediaMs), startMs, endMs)
    }

    /**
     * Its segments' times are guesses when asked for: SABR's server picks the segment, and a chunk's time is the end of the one before
     * (a video's first is 0:00 whatever the position, a live stream's the time asked for, see DefaultSabrChunkSource). The emulator's
     * resume at 10:52 had its first chunks "from 0:00.0". A loaded one's is its media header's (see SabrSegmentTimes).
     */
    private fun isSabr(timer: Timer): Boolean {
        return PlayerFailure.PROTOCOL_SABR == timer.protocol
    }

    /**
     * E.g. "162 KB, from 9:07:05.0", "still loading, from 0:20.0": where in the media a first segment begins, when it's known
     *
     * @param mediaMs -1 for not known
     */
    private fun withMediaStart(detail: String, mediaMs: Long): String {
        return if (mediaMs >= 0) detail + ", from " + formatPositionTenths(mediaMs) else detail
    }

    /**
     * What a SABR init request's response held (see SabrInitParts), told with its load before #onLoad: kept for the track's first one,
     * shown when its init is asked for again (PB228QS1: six starts asked each init 2-3 times after 1 KB answers, and nothing said what
     * those held)
     */
    @JvmStatic
    fun onInitParts(isVideo: Boolean, isAudio: Boolean, parts: String?) {
        val timer = getTimer()
        val chunk = chunkOf(true, isVideo, isAudio)

        if (timer == null || chunk < 0 || parts == null || timer.prepareMs < 0 || timer.isChunkLoaded[chunk]
                || timer.initFirstParts[chunk] != null) {
            return
        }

        timer.initFirstParts[chunk] = parts
    }

    /**
     * A segment's load was cancelled (e.g. by a seek), in the clock's time: a row of its own, from when it was asked for, with the
     * bytes it got. It left nothing before (2M1DY5CD -BwLZBMKW4g: no load from 0.96 s to a jump to the live position at 1.76 s, then
     * the first chunks took 2.3-2.6 s on new connections, as loads cut off mid-response do).
     *
     * @param isInit its initialization (the format's header), not its media
     */
    @JvmStatic
    fun onLoadCanceled(isInit: Boolean, isVideo: Boolean, isAudio: Boolean, startMs: Long, endMs: Long, bytes: Long) {
        val timer = getTimer()
        val chunk = chunkOf(isInit, isVideo, isAudio)

        if (timer == null || chunk < 0 || timer.prepareMs < 0 || startMs < timer.prepareMs) {
            return
        }

        // Its kind's first not loaded yet: the next one's load is the one still loading (see getBufferingExtras)
        if (!timer.isChunkLoaded[chunk]) {
            timer.chunkLoadMs[chunk] = -1
            timer.chunkMediaMs[chunk] = -1
        }

        if (timer.cancelledLoads++ < MAX_CANCELLED_LOADS) {
            val load = (if (isVideo) "video " else "audio ") + (if (isInit) Connections.LOAD_INIT_CHUNK else Connections.LOAD_CHUNK)
            addToBuffering(timer, STAGE_LOAD_CANCELLED, load + ", " + formatBytes(bytes), startMs, endMs)
        }
    }

    /**
     * A media segment's load after the first one of its track (see MORE_CHUNK_STAGES)
     *
     * @param track of the segment, in MORE_CHUNK_STAGES
     */
    private fun addMoreChunk(timer: Timer, track: Int, startMs: Long, endMs: Long, bytes: Long) {
        if (timer.moreChunkLoads[track]++ == 0) {
            timer.moreChunkStartMs[track] = startMs
            timer.moreChunkEndMs[track] = endMs
        } else {
            timer.moreChunkStartMs[track] = Math.min(timer.moreChunkStartMs[track], startMs)
            timer.moreChunkEndMs[track] = Math.max(timer.moreChunkEndMs[track], endMs)
        }

        timer.moreChunkBytes[track] += Math.max(bytes, 0L)
    }

    /**
     * An init segment's load after the first one of its track (see INIT_AGAIN_STAGES)
     *
     * @param chunk of the init segment, in CHUNK_STAGES
     */
    private fun addInitAgain(timer: Timer, chunk: Int, startMs: Long, endMs: Long, bytes: Long) {
        if (timer.initAgainLoads[chunk]++ == 0) {
            timer.initAgainStartMs[chunk] = startMs
            timer.initAgainEndMs[chunk] = endMs
        } else {
            timer.initAgainStartMs[chunk] = Math.min(timer.initAgainStartMs[chunk], startMs)
            timer.initAgainEndMs[chunk] = Math.max(timer.initAgainEndMs[chunk], endMs)
        }

        timer.initAgainBytes[chunk] += Math.max(bytes, 0L)
    }

    /**
     * Since the player was prepared, one track's first segment came and the other's started to load and never did: a request that
     * hangs, not formats that can't be played (see ErrorFixerController#onLongBuffering)
     */
    @JvmStatic
    fun isOneTrackStuck(): Boolean {
        return isTrackStuck(true) && sIsChunkDone[chunkOf(false, false, true)] ||
                isTrackStuck(false) && sIsChunkDone[chunkOf(false, true, false)]
    }

    private fun isTrackStuck(isVideo: Boolean): Boolean {
        val init = chunkOf(true, isVideo, !isVideo)
        val media = chunkOf(false, isVideo, !isVideo)

        return sIsChunkStarted[init] && !sIsChunkDone[init] || sIsChunkStarted[media] && !sIsChunkDone[media]
    }

    /**
     * Its index in CHUNK_STAGES, -1 for one not timed (e.g. a subtitle's)
     */
    private fun chunkOf(isInit: Boolean, isVideo: Boolean, isAudio: Boolean): Int {
        if (isVideo) {
            return if (isInit) 0 else 2
        }

        if (isAudio) {
            return if (isInit) 1 else 3
        }

        return -1
    }

    /**
     * Its decoder took that long to get ready, till now
     */
    @JvmStatic
    fun onDecoder(isVideo: Boolean, name: String, initializationMs: Long) {
        val timer = getTimer() ?: return

        if (timer.prepareMs < 0 || !isVideo || timer.hasVideoDecoder) {
            return
        }

        val now = sClock.now()
        timer.hasVideoDecoder = true
        addToBuffering(timer, STAGE_VIDEO_DECODER, describeDecoder(name, initializationMs),
                Math.max(timer.prepareMs, now - Math.max(0L, initializationMs)), now)
    }

    /**
     * E.g. "OMX.amlogic.vp9.decoder.awesome2, create 36 ms, configure 512 ms, start 12 ms": which of its calls the init waited for (see
     * CodecInitTimes). It took 0.56-1.9 s on 40 of 77 starts of one box, and its one figure didn't say (Q9Z128AF, MGVXCBXR). The name
     * alone when the split isn't this init's (another one was made since).
     */
    @Nullable
    private fun describeDecoder(name: String?, initializationMs: Long): String? {
        val split = try {
            sCodecInit.last(C.TRACK_TYPE_VIDEO)
        } catch (e: RuntimeException) {
            return name // diagnostics only
        }

        if (split == null || split.size != 3 || Math.abs(split[0] + split[1] + split[2] - initializationMs) > 1L) {
            return name
        }

        val times = String.format(Locale.US, "create %d ms, configure %d ms, start %d ms", split[0], split[1], split[2])

        return if (name != null) name + ", " + times else times
    }

    /**
     * The display switches to the video's refresh rate: the playback waits for it (see AutoFrameRateController)
     */
    @JvmStatic
    fun onModeSwitchStart() {
        val timer = getTimer()

        if (timer != null && timer.modeSwitchMs < 0) {
            timer.modeSwitchMs = sClock.now()
            timer.modeSwitchMode = null
            timer.modeSwitchFrom = null
            timer.modeReports.clear()
        }
    }

    /**
     * The mode the display is asked for, e.g. "3840x2160@48.0"
     */
    @JvmStatic
    fun onModeSwitchRequested(mode: String?) {
        onModeSwitchRequested(mode, null)
    }

    /**
     * @param fromMode the display's mode before it, e.g. "3840x2160@60.00": a 60.00 to 59.94 frame rate correction is told from a
     *                 resolution's switch (FBBFGHVH: three "to 3840x2160@59.94" rows of 1.65-1.81 s, from what not said). Null when not
     *                 known.
     */
    @JvmStatic
    fun onModeSwitchRequested(mode: String?, fromMode: String?) {
        val timer = getTimer()

        if (timer != null && timer.modeSwitchMs >= 0) {
            timer.modeSwitchMode = mode
            timer.modeSwitchFrom = fromMode
        }
    }

    /**
     * The display told of a change, e.g. "3840x2160@48.0 id 7" (see UhdHelper): the one asked for or not. A switch only ended by its
     * timeout said nothing of why (DBRPJG76: 12 holds of 5.5 s).
     */
    @JvmStatic
    fun onDisplayModeReported(mode: String, isExpected: Boolean) {
        val timer = getTimer()

        if (timer != null && timer.modeSwitchMs >= 0 && timer.modeReports.size < MAX_MODE_REPORTS) {
            timer.modeReports.add("display said " + mode + (if (isExpected) "" else ", not it"))
        }
    }

    /**
     * Auto frame rate's pause setting holds the playback (see AutoFrameRateController#savePlayback): the start waits for it
     *
     * @param pauseMs of the setting
     */
    @JvmStatic
    fun onAfrPauseStart(pauseMs: Long) {
        val timer = getTimer()

        if (timer != null && timer.afrPauseMs < 0) {
            timer.afrPauseMs = sClock.now()
            timer.afrPauseDetail = String.format(Locale.US, "setting %.2f s", pauseMs / 1_000f)
        }
    }

    /**
     * Auto frame rate's pause let the playback go (see AutoFrameRateController#restorePlayback)
     *
     * @param how e.g. "after the mode switch", null for not told
     */
    @JvmStatic
    fun onAfrPauseEnd(how: String?) {
        val timer = getTimer()

        if (timer == null || timer.afrPauseMs < 0) {
            return
        }

        addToBuffering(timer, STAGE_AFR_PAUSE, if (how != null) timer.afrPauseDetail + ", " + how else timer.afrPauseDetail,
                timer.afrPauseMs, sClock.now())
        timer.afrPauseMs = -1
    }

    /**
     * @param how e.g. MODE_SWITCH_REPORTED, MODE_SWITCH_TIMED_OUT
     */
    @JvmStatic
    fun onModeSwitchEnd(how: String?) {
        val timer = getTimer()

        if (timer == null || timer.modeSwitchMs < 0) {
            return
        }

        addToBuffering(timer, STAGE_MODE_SWITCH, describeModeSwitch(timer, how), timer.modeSwitchMs, sClock.now())
        timer.modeSwitchMs = -1
    }

    /**
     * E.g. "to 3840x2160@48.0, timed out, display said 3840x2160@48.0 id 9, not it", null for nothing known
     */
    @Nullable
    private fun describeModeSwitch(timer: Timer, how: String?): String? {
        val parts = ArrayList<String>(timer.modeReports.size + 2)

        if (timer.modeSwitchFrom != null) {
            parts.add("from " + timer.modeSwitchFrom)
        }

        if (timer.modeSwitchMode != null) {
            parts.add("to " + timer.modeSwitchMode)
        }

        if (how != null) {
            parts.add(how)
        }

        parts.addAll(timer.modeReports)

        return if (parts.isEmpty()) null else TextUtils.join(", ", parts)
    }

    /**
     * The playback is sent elsewhere while it starts (e.g. back to 0:00 from a resume at its end, then skipped ahead): what its first
     * frame waited for is the last one's
     */
    @JvmStatic
    fun onSeek(positionMs: Long) {
        onSeek(positionMs, -1L, -1L)
    }

    /**
     * Of a live stream, where it was and where the live end is: its jump to the live position is made when it's within 1 s of it (see
     * VideoStateController#isLiveEnd). 2M1DY5CD -BwLZBMKW4g jumped there at 1.76 s, 15 s behind it since 0.74 s, by what wasn't known.
     *
     * @param fromMs where it was, -1 for not told
     * @param liveEndMs where the live stream's window ends, -1 for not told (e.g. not live)
     */
    @JvmStatic
    fun onSeek(positionMs: Long, fromMs: Long, liveEndMs: Long) {
        onSeek(positionMs, fromMs, liveEndMs, C.TIME_UNSET)
    }

    /**
     * @param windowEndAgoMs of a live stream, how long before now its window ends as the player has it (its manifest's), C.TIME_UNSET
     *                       for not told: a window made of formats fetched long ago ends that long ago (DPR56WAW #2: formats of 19m48s
     *                       before, a 26.8 s start, and nothing told where its window was)
     */
    @JvmStatic
    fun onSeek(positionMs: Long, fromMs: Long, liveEndMs: Long, windowEndAgoMs: Long) {
        val timer = getTimer() ?: return

        // Till it's recorded, its first frame or not (a tunneled one plays before it): the play's own seeks are kept from then (see
        // Plays#onSeek)
        if (timer.prepareMs < 0) {
            return
        }

        // Sent elsewhere, its decoder's way to the position is another's
        timer.keyframeResume = null
        timer.seekToMs = positionMs

        if (timer.seeks >= MAX_SEEKS) {
            return
        }

        val now = sClock.now()
        timer.seeks++
        // What sent it there (0J159Z0Z: the tunneled resumes that froze had one seek, the ones that played two, made by what wasn't known)
        val caller = describeSeekCaller(Thread.currentThread().stackTrace)
        val detail = describeSeek(positionMs, fromMs, liveEndMs, windowEndAgoMs)
        addToBuffering(timer, STAGE_SEEK, if (caller != null) detail + ", " + caller else detail, now, now)
    }

    /**
     * E.g. "to 9:11, live end 9:12, window end 19m48s ago" (see #describeSeek(long, long, long))
     */
    @VisibleForTesting
    internal fun describeSeek(positionMs: Long, fromMs: Long, liveEndMs: Long, windowEndAgoMs: Long): String {
        val result = describeSeek(positionMs, fromMs, liveEndMs)

        if (windowEndAgoMs == C.TIME_UNSET) {
            return result
        }

        return result + ", window end " + (if (windowEndAgoMs >= 0) formatAge(windowEndAgoMs) + " ago" else "in " + formatAge(-windowEndAgoMs))
    }

    /**
     * E.g. "to 0:30", "to 9:11, from 9:10, 850 ms before the live end", "to 9:11, live end 9:12". From 0:00, where a player that hasn't
     * gone anywhere in the window is (a start's restore), the distance is the place it's sent's: "to 23:59:45, 15000 ms before the live
     * end, from 0:00". The from's was the window's length (KpUfCFic_XY in NBFFQG45: "86400054 ms before the live end").
     */
    @VisibleForTesting
    internal fun describeSeek(positionMs: Long, fromMs: Long, liveEndMs: Long): String {
        val result = StringBuilder("to ").append(VideoStart.formatPosition(positionMs))

        if (liveEndMs >= 0 && fromMs == 0L && positionMs > 0) {
            appendToLiveEnd(result, liveEndMs - positionMs)
            result.append(", from ").append(VideoStart.formatPosition(fromMs))

            return result.toString()
        }

        if (fromMs >= 0) {
            result.append(", from ").append(VideoStart.formatPosition(fromMs))
        }

        if (liveEndMs >= 0 && fromMs >= 0) {
            appendToLiveEnd(result, liveEndMs - fromMs)
        } else if (liveEndMs >= 0) {
            result.append(", live end ").append(VideoStart.formatPosition(liveEndMs))
        }

        return result.toString()
    }

    private fun appendToLiveEnd(result: StringBuilder, toEndMs: Long) {
        result.append(", ").append(Math.abs(toEndMs)).append(if (toEndMs >= 0) " ms before the live end" else " ms past the live end")
    }

    /**
     * What the resume made of the keyframe before its position (e.g. KEYFRAME_GONE_BACK, see ExoPlayerController#maybeResumeFromKeyframe):
     * said after the frames on its "to the position" row. The last told counts.
     */
    @JvmStatic
    fun onKeyframeResume(decision: String) {
        val timer = getTimer()

        if (timer != null && timer.prepareMs >= 0 && timer.firstFrameMs < 0) {
            timer.keyframeResume = decision
        }
    }

    /**
     * E.g. "not worth going back, 380 ms to go": the decoder gets to the position sooner than going back costs, as it was estimated
     * (see KeyframeResume)
     *
     * @param isAfterAudio decided again once the audio came in (see KEYFRAME_AUDIO_LOADING)
     */
    @JvmStatic
    fun describeKeyframeNotWorthIt(remainingMs: Long, isAfterAudio: Boolean): String {
        return describeKeyframeDecision(KEYFRAME_NOT_WORTH_IT + ", " + remainingMs + " ms to go", isAfterAudio)
    }

    /**
     * E.g. "decoder there already", "after the audio, gone back to the keyframe"
     *
     * @param isAfterAudio decided again once the audio came in (see KEYFRAME_AUDIO_LOADING)
     */
    @JvmStatic
    fun describeKeyframeDecision(decision: String, isAfterAudio: Boolean): String {
        return if (isAfterAudio) KEYFRAME_AFTER_AUDIO + ", " + decision else decision
    }

    /**
     * A resume not gone back to, decided again once the time it was told left was up (see KeyframeResume#getRecheckDelayMs): the
     * decision before, then the new one, e.g. "not worth going back, 408 ms to go; re-checked: gone back to the keyframe". An Amlogic
     * box's AV1 decoder took 1.3 s where 408 ms was told (NBFFQG45 G1hi8wvhDjk).
     *
     * @param before the decision it was made after, null for none
     */
    @JvmStatic
    fun describeKeyframeRecheck(before: String?, decision: String): String {
        val recheck = KEYFRAME_RECHECKED + ": " + decision

        return if (before != null) before + "; " + recheck else recheck
    }

    /**
     * Of a start's seek, the app's code that made it: the first of the app's frames past the ones that pass it on (e.g.
     * "VideoStateController.restoreState, resume", "ExoPlayerController.maybeResumeFromKeyframe"), null when none is the app's (e.g. a
     * test's)
     */
    @JvmStatic
    @Nullable
    fun describeSeekCaller(stack: Array<StackTraceElement>): String? {
        var isResume = false

        for (frame in stack) {
            val className = frame.className
            val method = frame.methodName

            if (!className.startsWith(APP_PACKAGE) || className.startsWith(VideoStarts::class.java.name)) {
                continue
            }

            var simpleName = className.substring(className.lastIndexOf('.') + 1)
            val inner = simpleName.indexOf('$')
            simpleName = if (inner > 0) simpleName.substring(0, inner) else simpleName

            if (simpleName.endsWith("Test")) {
                return null
            }

            if (SEEK_PASS_THROUGHS.contains(method) || method.startsWith("lambda$")) {
                isResume = isResume or ("setResumePositionMs" == method)
                continue
            }

            return simpleName + "." + method + (if (isResume) ", resume" else "")
        }

        return if (isResume) "resume" else null
    }

    @JvmStatic
    fun onFirstFrame() {
        onFirstFrame(null)
    }

    /**
     * @param frame where it starts and what with, null when not known
     */
    @JvmStatic
    fun onFirstFrame(frame: FirstFrame?) {
        val timer = getTimer() ?: return

        if (timer.prepareMs < 0 || timer.firstFrameMs >= 0) {
            return
        }

        timer.firstFrameMs = sClock.now()

        if (frame != null) {
            timer.positionMs = frame.positionMs
            timer.video = frame.video
            timer.videoBitrateKbps = frame.videoBitrateKbps

            // No init of its own: a start's decoder took 0.56-1.9 s on Q9Z128AF and MGVXCBXR, and one kept takes none
            if (!timer.hasVideoDecoder && frame.video != null) {
                addToBuffering(timer, STAGE_DECODER_KEPT, null, timer.firstFrameMs, timer.firstFrameMs)
            }

            // Of this source: the renderer counts since its position was set. Gone back to the keyframe, it has none: its seek says so.
            if (frame.skippedFrames > 0 && frame.skipStartMs >= timer.prepareMs) {
                val frames = frame.skippedFrames.toString() + " frames"
                addToBuffering(timer, STAGE_TO_POSITION, if (timer.keyframeResume != null) frames + ", " + timer.keyframeResume else frames,
                        frame.skipStartMs, timer.firstFrameMs)
            }
        }

        maybeFinish(timer, true)

        // Not playing at its first frame: what the player's check to start says while it waits (see STAGE_START_CHECK)
        if (sTimer === timer && timer.playingMs < 0) {
            sScheduler.cancel(sPollStartCheck)
            sScheduler.schedule(sPollStartCheck, START_CHECK_POLL_MS)
        }
    }

    /**
     * While the start waits with its first frame up: the player's last check of whether to start, kept when it said no
     */
    private fun pollStartCheck() {
        val timer = sTimer ?: return

        if (timer.firstFrameMs < 0 || timer.playingMs >= 0) {
            return
        }

        val text = readCheckText()
        val check = toNoStart(text)

        if (check != null) {
            timer.startCheck = check
            timer.startCheckEndMs = -1
        } else if (text != null && text.startsWith("start") && timer.startCheck != null && timer.startCheckEndMs < 0) {
            // It may start now: what it waits on from here isn't the load control (e.g. the AFR pause)
            timer.startCheckEndMs = sClock.now()
        }

        sScheduler.schedule(sPollStartCheck, START_CHECK_POLL_MS)
    }

    /**
     * The player's last check of whether to start, when it said no, without how long ago it was, e.g. "no start: buffered 1.20 s of
     * 2.50 s needed, loading, not ready: video". Null for none.
     */
    @Nullable
    private fun readStartCheck(): String? {
        return toNoStart(readCheckText())
    }

    /**
     * The player's last check of whether to start, as it tells it (see StartPlaybackCheck#describe), null for none
     */
    @Nullable
    private fun readCheckText(): String? {
        try {
            return sStartCheck.get()
        } catch (e: RuntimeException) {
            return null // diagnostics only
        }
    }

    /**
     * Of the check's text (see #readCheckText), when it said no: without how long ago it was. Null otherwise.
     */
    @Nullable
    private fun toNoStart(check: String?): String? {
        if (check == null || !check.startsWith("no start")) {
            return null
        }

        val ago = check.lastIndexOf(", ")

        return if (check.endsWith(" ago") && ago > 0) check.substring(0, ago) else check
    }

    /**
     * The player's state changed: ready and paused (by the user, or prepared so) still when its time is up, the start is paused, not
     * stuck (see #giveUp). Before #onPlaying.
     *
     * @param isReady it can play from where it is (ExoPlayer's STATE_READY)
     */
    @JvmStatic
    fun onPlayerState(isReady: Boolean, playWhenReady: Boolean) {
        val timer = getTimer() ?: return

        if (timer.prepareMs < 0) {
            return
        }

        // The user's pause or play while it starts, ready or not: a start held by a pause is told from one no timer saw (6Z4EERJW: ~27 s
        // not ready after a scrub, no stall recorded, and nothing said whether it was paused)
        if (timer.playWhenReady != null && timer.playWhenReady != playWhenReady && timer.playPauses < MAX_PLAY_PAUSES) {
            val now = sClock.now()
            timer.playPauses++
            addToBuffering(timer, if (playWhenReady) STAGE_PLAY else STAGE_PAUSE, if (isReady) null else "not ready", now, now)
        }

        timer.playWhenReady = playWhenReady

        if (!isReady || playWhenReady) {
            // A late one's pause is over: given up at its minute again, not at the pause's end (see below)
            if (timer.isLate && timer.pausedMs >= 0) {
                sScheduler.cancel(sGiveUp)
                sScheduler.schedule(sGiveUp, Math.max(0L, MAX_RECORDED_MS - (sClock.now() - timer.t0)))
            }

            timer.pausedMs = -1
        } else if (timer.pausedMs < 0) {
            timer.pausedMs = sClock.now()

            // Past its 15 s (see #giveUp): still paused a while after, paused from now, as it would have been then. Else a play long
            // after would count the pause as start time, and a leave would read as never ready.
            if (timer.isLate) {
                sScheduler.cancel(sGiveUp)
                sScheduler.schedule(sGiveUp, LATE_PAUSED_MS)
            }
        }
    }

    /**
     * The player is ready and plays
     *
     * @param hasSurface the video is shown: with none, no frame is
     */
    @JvmStatic
    fun onPlaying(hasSurface: Boolean) {
        onPlaying(hasSurface, -1L)
    }

    /**
     * @param positionMs where it plays from, -1 for not known
     */
    @JvmStatic
    fun onPlaying(hasSurface: Boolean, positionMs: Long) {
        val timer = getTimer() ?: return

        if (timer.prepareMs < 0) {
            return
        }

        if (timer.playingMs < 0) {
            val now = sClock.now()
            timer.playingMs = now

            // Not where its seek sent it: a track's samples from before the position were played, or a live one's moved (KR3PR5X5 #1)
            if (positionMs >= 0 && timer.seekToMs >= 0 && Math.abs(positionMs - timer.seekToMs) >= POSITION_MOVED_MIN_MS) {
                addToBuffering(timer, STAGE_POSITION_MOVED, describePositionMoved(positionMs, timer.seekToMs), now, now)
            }
        }

        maybeFinish(timer, hasSurface)
    }

    /**
     * E.g. "played from 22:10.4, 7.6 s before the seek's 22:18.0"
     */
    internal fun describePositionMoved(positionMs: Long, seekToMs: Long): String {
        val movedMs = positionMs - seekToMs

        return String.format(Locale.US, "played from %s, %.1f s %s the seek's %s", formatPositionTenths(positionMs),
                Math.abs(movedMs) / 1_000f, if (movedMs < 0) "before" else "after", formatPositionTenths(seekToMs))
    }

    /**
     * E.g. "22:10.4", "1:02:03.5"
     */
    private fun formatPositionTenths(positionMs: Long): String {
        return VideoStart.formatPosition(positionMs) + "." + positionMs % 1_000 / 100
    }

    /**
     * How the first seconds of a video that played went, or what it played of them when it was left sooner: added to its start, which
     * says nothing of them (it ends at the first frame)
     */
    @JvmStatic
    fun onFrames(frames: PlaybackHealth.StartFrames) {
        val videoId = frames.videoId
        val ts = if (videoId != null) sPlayed.remove(videoId) else null

        if (ts == null) {
            return
        }

        val result = JSONObject()

        try {
            result.put("playedMs", frames.playedMs)
            // A 50 fps video's first 10 s at 1.5x are 75 frames a second: its drops are of that rate (0HCC641V)
            result.put("speed", java.lang.Double.parseDouble(java.lang.Float.toString(PlaybackSpeed.get())))
            result.put("rendered", frames.renderedFrames)
            result.put("dropped", frames.droppedFrames)
            result.put("droppedToKeyframes", frames.droppedToKeyframes)
            result.put("longestFrozenMs", frames.longestFrozenMs)

            // Whether the picture waited on an audio timestamp that didn't advance, and for how long: below what's a failure too
            val audio = frames.audioClock

            if (audio != null) {
                result.put("audioTimestampState", audio.timestampState)
                result.put("audioFramesMismatches", audio.framesMismatches)
                result.put("audioClockMismatches", audio.clockMismatches)
                result.put("audioHoldReleases", audio.holdReleases)
                result.put("audioLongestHoldMs", audio.longestHoldMs)

                if (audio.holdSkips >= 0) {
                    result.put("audioHoldSkips", audio.holdSkips)
                }
            }
        } catch (e: JSONException) {
            throw IllegalStateException(e)
        }

        sFramesRecorder.record(ts, result)
    }

    /**
     * Forgotten, not recorded: it wasn't the user's (e.g. a crash's restore)
     */
    @JvmStatic
    fun cancel() {
        val timer = sTimer

        if (timer != null) {
            Log.d(TAG, String.format("Video start cancelled: %s", timer.videoId))
        }

        sTimer = null
        sScheduler.cancel(sGiveUp)
        sScheduler.cancel(sPollStartCheck)
        updateStartInProgress()
    }

    /**
     * The player's screen went behind another while the video starts (not a dialog of its own, nor PIP, see
     * VideoStartController#onViewPaused): left, unless it's back within VIEW_PAUSED_MS, as of when it went. A remote's start into a
     * process just begun was recorded as left at 2.2 s, and the video played on to its end: the next start of that process, 15.6 min
     * later, was the autoplay of a video prefetched while it played (0HCC641V gN3LBlDbUjs). Its screen came up, was behind something
     * for a moment as the app came up, and the start was over for good.
     */
    @JvmStatic
    fun onViewPaused() {
        val timer = sTimer

        if (timer == null || timer.behindMs >= 0) {
            return
        }

        timer.behindMs = sClock.now()
        sScheduler.cancel(sLeaveBehind)
        sScheduler.schedule(sLeaveBehind, VIEW_PAUSED_MS)
    }

    /**
     * The player's screen is in front again: its start goes on, the time behind as a row of its own
     */
    @JvmStatic
    fun onViewResumed() {
        sScheduler.cancel(sLeaveBehind)
        val timer = sTimer

        if (timer == null || timer.behindMs < 0) {
            return
        }

        timer.open(STAGE_SCREEN_BEHIND, null, timer.behindMs).endMs = sClock.now()
        timer.behindMs = -1
    }

    private fun leaveBehind() {
        val timer = sTimer

        if (timer != null && timer.behindMs >= 0) {
            abandon(VideoStart.OUTCOME_LEFT, timer.behindMs)
        }
    }

    /**
     * The start going on never played: it's recorded as it is, with why (see VideoStart#OUTCOME_LEFT), unless it was left at once
     */
    @JvmStatic
    fun abandon(outcome: String) {
        val timer = sTimer
        // Left with its screen behind another (e.g. the player closed there): as of when it went. The app's own verdicts (unplayable,
        // upcoming) and another video's start are as of now.
        val atMs = if (timer != null && timer.behindMs >= 0 && VideoStart.OUTCOME_LEFT == outcome) timer.behindMs else -1L
        abandon(outcome, atMs)
    }

    /**
     * @param atMs when it was left, in the clock's time (e.g. when its screen went behind another, see #onViewPaused), -1 for now
     */
    private fun abandon(outcome: String, atMs: Long) {
        val timer = sTimer ?: return
        sTimer = null
        sScheduler.cancel(sGiveUp)
        sScheduler.cancel(sLeaveBehind)
        sScheduler.cancel(sPollStartCheck)
        updateStartInProgress()
        val now = if (atMs >= 0) atMs else sClock.now()

        // A reload after a start that gave up, that didn't play either: counted, not recorded (see #onReload)
        if (timer.isRecovery) {
            Log.d(TAG, String.format("Recovery reload %s after %d ms: %s", outcome, now - timer.t0, timer.videoId))
            return
        }

        // Unplayable (or not begun) is the app's own outcome, not the user skipping it
        if (now - timer.t0 < MIN_ABANDONED_MS && !Helpers.equalsAny(outcome, VideoStart.OUTCOME_UNPLAYABLE, VideoStart.OUTCOME_UPCOMING)) {
            Log.d(TAG, String.format("Video start %s after %d ms: %s", outcome, now - timer.t0, timer.videoId))
            return
        }

        // Ready and paused when it was left: paused, timed till it was ready, as it would have been then (see #onPlayerState). Not
        // finished as a play: the player is closing. Before its 15 s too: ZDE2XT95's two Shorts opened by "next" showed their first frame
        // at 1.4 s with 32-36 s buffered and were left at 4.7 s and 9.7 s, recorded as never played, as if they were stuck.
        val isPaused = timer.pausedMs >= 0 && Helpers.equalsAny(outcome, VideoStart.OUTCOME_LEFT, VideoStart.OUTCOME_REPLACED)
        record(if (isPaused) build(timer, Math.max(timer.pausedMs, timer.firstFrameMs), VideoStart.OUTCOME_PAUSED)
        else build(timer, now, outcome))

        if (VideoStart.OUTCOME_GAVE_UP == outcome) {
            // Its reloads are timed till one plays (see #onReload)
            sRecoveryId = timer.videoId
            sRecoveryFromMs = timer.t0
            sRecoveryReloads = 0
        }
    }

    /**
     * A video starts: from the user's action till it plays, is left or given up (see MAX_RECORDED_MS)
     */
    @JvmStatic
    fun isStartInProgress(): Boolean {
        return getTimer() != null
    }

    /**
     * The services are told whether a start is going on, each time that changes, whatever its outcome: a TV poToken refresh falling due
     * meanwhile waits for its end (see ServiceManager#setStartInProgress). One built its WebView on the main thread 4 s into a start
     * (Q9Z128AF #1).
     */
    private fun updateStartInProgress() {
        val isInProgress = sTimer != null

        if (sIsReplacing || isInProgress == sIsStartInProgressTold) {
            return
        }

        sIsStartInProgressTold = isInProgress

        try {
            sStartProgress.set(isInProgress)
        } catch (e: RuntimeException) {
            Log.e(TAG, String.format("Can't tell the start: %s", e.message))
        }
    }

    private fun tellStartInProgress(isInProgress: Boolean) {
        YouTubeServiceManager.instance().setStartInProgress(isInProgress)
    }

    /**
     * The start going on, as it is now: what it's waiting for. Null with none.
     */
    @JvmStatic
    @Nullable
    fun snapshot(): VideoStart? {
        val timer = getTimer()

        return if (timer != null) build(timer, sClock.now(), VideoStart.OUTCOME_WAITING) else null
    }

    private fun maybeFinish(timer: Timer, hasSurface: Boolean) {
        if (timer.playingMs < 0 || (timer.firstFrameMs < 0 && hasSurface)) {
            return
        }

        finish(timer, Math.max(timer.playingMs, timer.firstFrameMs), VideoStart.OUTCOME_PLAYED)
    }

    /**
     * Not playing 15 s after the user's action: recorded as paused if it's been ready and paused since (by the user, or started so),
     * timed till it was ready. A paused start was recorded as given up, as if it were stuck: one that showed its first frame with 54 s
     * buffered, then played 97 s once the user played it. Otherwise it's late: timed on till it plays or is left, given up at
     * MAX_RECORDED_MS.
     */
    private fun giveUp() {
        val timer = sTimer ?: return

        if (timer.pausedMs >= 0) {
            finish(timer, Math.max(timer.pausedMs, timer.firstFrameMs), VideoStart.OUTCOME_PAUSED)
            return
        }

        val leftMs = MAX_RECORDED_MS - (sClock.now() - timer.t0)

        if (leftMs > 0) {
            timer.isLate = true
            sScheduler.cancel(sGiveUp)
            sScheduler.schedule(sGiveUp, leftMs)
            return
        }

        // Its screen behind another before its time was up (see #onViewPaused): the user left it then, it didn't give up
        abandon(if (timer.behindMs >= 0) VideoStart.OUTCOME_LEFT else VideoStart.OUTCOME_GAVE_UP)
    }

    /**
     * It got ready (see VideoStart#isReady): the video plays from it, its first seconds are added to it once they're played
     */
    private fun finish(timer: Timer, endMs: Long, outcome: String) {
        sTimer = null
        sScheduler.cancel(sGiveUp)
        sScheduler.cancel(sLeaveBehind)
        sScheduler.cancel(sPollStartCheck)
        updateStartInProgress()
        sReloadableId = timer.videoId

        if (timer.isRecovery) {
            // E.g. "reload 4 since a start gave up 67 s before it"
            timer.open(STAGE_RECOVERY, "reload " + sRecoveryReloads + " since a start gave up " + (timer.t0 - sRecoveryFromMs) / 1_000
                    + " s before it", timer.t0).endMs = timer.t0
        }

        if (timer.videoId == sRecoveryId) {
            sRecoveryId = null
        }
        // The same video again: its new start
        sPlayed.remove(timer.videoId)
        sPlayed[timer.videoId] = timer.ts

        val oldest = sPlayed.keys.iterator()

        while (sPlayed.size > MAX_PLAYED) {
            oldest.next()
            oldest.remove()
        }

        record(build(timer, endMs, outcome))
        // After it's recorded: how its play goes on from here is added to it (see Plays)
        Plays.onStarted(timer.videoId, timer.ts, VideoStart.OUTCOME_PLAYED == outcome)
    }

    private fun record(start: VideoStart) {
        logGraph(StartGraphText.render(start))
        sRecorder.record(start)

        sListener?.onTimed(start)
    }

    /**
     * In entries under the size logcat cuts them at, whole lines each
     */
    private fun logGraph(graph: String) {
        val entry = StringBuilder()

        for (line in graph.split("\n")) {
            if (entry.length > 0 && entry.length + line.length + 1 > MAX_LOG_ENTRY) {
                Log.i(LOG_TAG, entry.toString())
                entry.setLength(0)
            }

            if (entry.length > 0) {
                entry.append('\n')
            }

            entry.append(line)
        }

        if (entry.length > 0) {
            Log.i(LOG_TAG, entry.toString())
        }
    }

    /**
     * The timer isn't changed: a start going on is built again each time it's looked at (see #snapshot)
     *
     * @param endMs when it played, or was given up or looked at
     */
    private fun build(timer: Timer, endMs: Long, outcome: String): VideoStart {
        // Ready to play (played, or paused then): its stages ended by then
        val isReady = VideoStart.OUTCOME_PLAYED == outcome || VideoStart.OUTCOME_PAUSED == outcome
        val isLookedAt = VideoStart.OUTCOME_WAITING == outcome
        val stages = ArrayList<VideoStart.Stage>()
        val groups = ArrayList(timer.groups)
        Collections.sort(groups, Comparator<Group> { a, b -> a.startMs.compareTo(b.startMs) })
        val byStart = Comparator<VideoStart.Stage> { a, b ->
            if (a.startMs != b.startMs) a.startMs.compareTo(b.startMs) else a.depth.compareTo(b.depth)
        }
        val buffering = timer.findOpen(STAGE_BUFFERING)
        val formats = timer.findOpen(STAGE_FORMATS)
        val bufferingExtras = getBufferingExtras(timer, endMs)

        if (buffering == null) {
            // E.g. a display mode switch before the player buffers: rows of their own
            for (extra in bufferingExtras) {
                val group = Group(extra.name, extra.detail, extra.startMs)
                group.endMs = extra.endMs
                groups.add(group)
            }

            Collections.sort(groups, Comparator<Group> { a, b -> a.startMs.compareTo(b.startMs) })
        }

        for (group in groups) {
            val isOpen = group.endMs < 0

            // Begun after the record's end, e.g. the engine released by leaving a late start recorded paused at its pause (see #abandon):
            // not of it
            if (group.startMs > endMs) {
                continue
            }

            // Leaving the player released its engine: no restart
            if (isOpen && STAGE_ENGINE_RESTART == group.name && VideoStart.OUTCOME_LEFT == outcome) {
                continue
            }

            val groupEndMs = if (isOpen) endMs else group.endMs
            // Not played, it hadn't ended
            val detail = if (isOpen && !isReady) (if (group.detail != null) group.detail + ", " + DETAIL_GOING else DETAIL_GOING)
            else group.detail
            stages.add(VideoStart.Stage(group.name, detail, 0, group.startMs - timer.t0, groupEndMs - timer.t0))
            val children = ArrayList(group.children)

            if (group === buffering) {
                children.addAll(bufferingExtras)
            } else if (group === formats) {
                children.addAll(getFetchSoFar(timer, endMs))
            }

            Collections.sort(children, byStart) // stable: a fetch's stages keep their order

            for (child in children) {
                // Too short to see, unless it's a moment, or how a poToken was got at once (e.g. none, see PoTokenGate#getPoToken)
                if (child.getDurationMs() < 1 && child.getCategory() != VideoStart.Category.MARK
                        && child.getCategory() != VideoStart.Category.POTOKEN) {
                    continue
                }

                stages.add(VideoStart.Stage(child.name, child.detail, child.depth, child.startMs - timer.t0, child.endMs - timer.t0))
            }
        }

        if (timer.firstFrameMs >= 0) {
            val frameMs = timer.firstFrameMs - timer.t0
            stages.add(VideoStart.Stage(STAGE_FIRST_FRAME, null, 0, frameMs, frameMs))
        }

        // Whether the run's first video found ready what the warm-up was to get ready, or the warm-up never ran. Still going then, when
        // it ended is in the next starts'.
        val isWarmUpFollowUp = !timer.isFirstOfRun && sWarmUpFollowUps > 0
        val warmUps = if ((timer.isFirstOfRun || isWarmUpFollowUp) && !isLookedAt) buildWarmUps(timer, endMs) else null

        if (warmUps != null) {
            sWarmUpFollowUps = if (!hasOpen(warmUps)) 0 else if (timer.isFirstOfRun) MAX_WARM_UP_FOLLOW_UPS else sWarmUpFollowUps - 1
        }
        // E.g. starved of memory: of one that never played, and of a slow one that played (see STATE_PLAYED_MIN_MS). And of any one
        // while the heap holds a lot, with what it holds (see HeapContents): KZT4NKF7's heap went from 277 to 374 of 384 MB over a
        // video that played with no failure, and only the stalls before and after it said so. The starts of a process date it.
        val isSlowPlayed = VideoStart.OUTCOME_PLAYED == outcome && endMs - timer.t0 >= STATE_PLAYED_MIN_MS
        val state = if (!isLookedAt && (!isReady || isSlowPlayed || sIsHeapHigh.isHigh())) sState.get() else null
        // The run's first: how the process before ended (A82ZMX0Z's process restarted three times, 13-34 s after the user left a video,
        // and nothing said why)
        val previousExit = if (timer.isFirstOfRun && !isLookedAt) getPreviousExitSafely() else null

        val start = VideoStart(timer.ts, timer.videoId, timer.trigger, timer.isFirstOfRun, timer.sinceProcessStartMs,
                timer.client, timer.protocol, timer.engine, timer.isCached, outcome, endMs - timer.t0, stages, timer.positionMs, timer.video,
                timer.videoBitrateKbps, warmUps, state, timer.reason, previousExit)
        start.origin = timer.origin

        return start
    }

    @Nullable
    private fun getPreviousExitSafely(): JSONObject? {
        try {
            return sPreviousExit.get()
        } catch (e: RuntimeException) {
            Log.e(TAG, String.format("Can't read the previous exit: %s", e.message))
            return null
        }
    }

    /**
     * The warm-ups that began before the start's end: as they are now, a step that ended after it too
     */
    private fun buildWarmUps(timer: Timer, endMs: Long): List<VideoStart.WarmUp> {
        val result = ArrayList<VideoStart.WarmUp>()

        try {
            for (run in sWarmUps.get()) {
                if (run.startMs > endMs) {
                    continue
                }

                val steps = ArrayList<VideoStart.WarmUpStep>()

                for (step in run.steps) {
                    steps.add(VideoStart.WarmUpStep(step.name, step.startMs - timer.t0,
                            if (step.isOpen) VideoStart.WarmUp.OPEN else step.endMs - timer.t0, step.result, step.detail))
                }

                result.add(VideoStart.WarmUp(run.startMs - timer.t0, if (run.isOpen) VideoStart.WarmUp.OPEN else run.endMs - timer.t0,
                        steps))
            }
        } catch (e: RuntimeException) {
            // Recorded without them
            Log.e(TAG, String.format("Can't read the warm-ups: %s", e.message))
        }

        return result
    }

    private fun hasOpen(warmUps: List<VideoStart.WarmUp>): Boolean {
        for (warmUp in warmUps) {
            if (warmUp.isOpen()) {
                return true
            }

            for (step in warmUp.steps) {
                if (step.isOpen()) {
                    return true
                }
            }
        }

        return false
    }

    @Nullable
    private fun getState(): JSONObject? {
        val context = sContext

        return if (context != null) DeviceCapabilities.buildStartState(context) else null
    }

    @Nullable
    private fun getPreviousExit(): JSONObject? {
        val context = sContext

        return if (context != null) AppExits.describePreviousExit(context) else null
    }

    /**
     * What the buffering waits for at the time, not ended yet: the first segments still loading, a display mode switch, the player
     * holding its loading back
     */
    private fun getBufferingExtras(timer: Timer, endMs: Long): List<VideoStart.Stage> {
        val result = ArrayList<VideoStart.Stage>()

        for (chunk in CHUNK_STAGES.indices) {
            // Still loading: it played from what had come, or it's what doesn't come
            if (!timer.isChunkLoaded[chunk] && timer.chunkLoadMs[chunk] >= 0) {
                result.add(VideoStart.Stage(CHUNK_STAGES[chunk], withMediaStart(DETAIL_LOADING, timer.chunkMediaMs[chunk]), 1,
                        timer.chunkLoadMs[chunk], endMs))
            }
        }

        for (chunk in INIT_AGAIN_STAGES.indices) {
            // Asked again: the first one's answer had no init segment, or the format changed
            if (timer.initAgainLoads[chunk] > 0) {
                var detail = String.format(Locale.US, "%d more, %s", timer.initAgainLoads[chunk],
                        formatBytes(timer.initAgainBytes[chunk]))

                // What the first answer held instead of the init segment (see SabrInitParts), e.g. "the first held 35:120 42:60"
                if (timer.initFirstParts[chunk] != null) {
                    detail += ", the first held " + timer.initFirstParts[chunk]
                }

                result.add(VideoStart.Stage(INIT_AGAIN_STAGES[chunk], detail, 1, timer.initAgainStartMs[chunk],
                        Math.min(timer.initAgainEndMs[chunk], endMs)))
            }
        }

        if (timer.modeSwitchMs >= 0) {
            result.add(VideoStart.Stage(STAGE_MODE_SWITCH, DETAIL_GOING, 1, timer.modeSwitchMs, endMs))
        }

        if (timer.afrPauseMs >= 0) {
            result.add(VideoStart.Stage(STAGE_AFR_PAUSE, timer.afrPauseDetail + ", " + DETAIL_GOING, 1, timer.afrPauseMs, endMs))
        }

        if (timer.prepareMs >= 0) {
            // The player didn't load (e.g. its buffer was full): what a segment asked for late waited for
            result.addAll(sLoadHolds.take(timer.prepareMs, endMs))
            // A new connection to the server, and each request's wait for the answer: without a long one, a slow segment is slow to
            // come
            result.addAll(sConnections.take(timer.prepareMs, endMs))
            // A wait asked for by the server and not waited: what's asked for in it may be answered late
            result.addAll(sBackoffs.take(timer.prepareMs, endMs))
            // A live stream at its head: the next segment wasn't there yet, and its request waits
            result.addAll(sLiveHeadWaits.take(timer.prepareMs, endMs))
            // An init or a request after a seek sent again: its first try's wait, and where the second went
            result.addAll(sInitResends.take(timer.prepareMs, endMs))
            // Whether the server took the poToken: past its grace period, it sends no media with one it hasn't
            result.addAll(sProtection.take(timer.videoId, timer.prepareMs, endMs))
            // A load that failed: the player waits before it tries again, a gap with no row of its own
            result.addAll(sLoadErrors.take(timer.prepareMs, endMs))
        }

        // Its first frame was shown and it didn't play: what it waited on from there
        if (timer.firstFrameMs >= 0 && endMs - timer.firstFrameMs >= AFTER_FRAME_MIN_MS) {
            for (track in MORE_CHUNK_STAGES.indices) {
                if (timer.moreChunkLoads[track] > 0 && timer.moreChunkStartMs[track] < endMs) {
                    val detail = String.format(Locale.US, "%d, %s", timer.moreChunkLoads[track],
                            formatBytes(timer.moreChunkBytes[track]))
                    result.add(VideoStart.Stage(MORE_CHUNK_STAGES[track], detail, 1, timer.moreChunkStartMs[track],
                            Math.min(timer.moreChunkEndMs[track], endMs)))
                }
            }

            // The renderer that couldn't play from where it was: the player is ready only once both can
            result.addAll(sRendererWaits.take(timer.firstFrameMs, endMs))

            // What the player's check to start said while it waited (see STAGE_START_CHECK): looked at now too, for one not playing yet
            var startCheck: String? = if (timer.playingMs < 0) readStartCheck() else null
            // Said no till now, or till it said start
            val startCheckEndMs = if (startCheck != null || timer.startCheckEndMs < 0) endMs else Math.min(timer.startCheckEndMs, endMs)
            startCheck = startCheck ?: timer.startCheck

            if (startCheck != null && startCheckEndMs > timer.firstFrameMs) {
                result.add(VideoStart.Stage(STAGE_START_CHECK, startCheck, 1, timer.firstFrameMs, startCheckEndMs))
            }
        }

        return result
    }

    /**
     * Of the fetch of the formats going on: its stages so far, the ones still going up to now. Before it runs, it waits in the queue.
     */
    private fun getFetchSoFar(timer: Timer, endMs: Long): List<VideoStart.Stage> {
        val result = ArrayList<VideoStart.Stage>()
        var fetchStartMs = -1L

        for (stage in sFetchStages.peek(timer.videoId)) {
            // Of this fetch, not of one before (e.g. the history's)
            if (stage.startMs < timer.fetchMs) {
                continue
            }

            if (stage.depth == 0 && FETCH == stage.name) {
                fetchStartMs = if (fetchStartMs < 0) stage.startMs else Math.min(fetchStartMs, stage.startMs)
            } else if (stage.isOpen) {
                // What it's at too, e.g. the lock wait's holder, the warm-up's stage it waits through (C4JB8CZX)
                val stageDetail = stage.detail
                val detail = if (stageDetail != null) stageDetail + ", " + DETAIL_GOING else DETAIL_GOING
                result.add(VideoStart.Stage(stage.name, detail, Math.max(1, stage.depth), stage.startMs, endMs))
            } else {
                result.add(VideoStart.Stage(stage.name, stage.detail, Math.max(1, stage.depth), stage.startMs, stage.endMs))
            }
        }

        if (timer.fetchMs >= 0) {
            val queueEndMs = if (fetchStartMs >= 0) fetchStartMs else endMs

            if (queueEndMs > timer.fetchMs) {
                result.add(VideoStart.Stage(STAGE_QUEUE, getQueueDetail(timer, queueEndMs, if (fetchStartMs >= 0) null else DETAIL_GOING), 1,
                        timer.fetchMs, queueEndMs))
            }
        }

        return result
    }

    /**
     * Of a long wait for the fetch to begin, what the threads of the tasks were busy with when the formats were asked for: a video
     * opened as the app started waited 7.4-13.4 s and nothing told for what (CGHFJ3BZ). Then when the fetch's own thread began, and
     * of one still going, where that thread waits (see #describeWait): the fetch runs on a thread of its own, which the pool's load says
     * nothing of. N888ND4C: a reload sat 21.9 s with "pool 1 of 1 busy, 0 queued, 0 now, still going", nothing told for what.
     */
    @Nullable
    private fun getQueueDetail(timer: Timer, queueEndMs: Long, detail: String?): String? {
        if (queueEndMs - timer.fetchMs < QUEUE_LOAD_MS) {
            return detail
        }

        val result = StringBuilder()

        if (timer.fetchLoad != null) {
            result.append(timer.fetchLoad)
        }

        val fetchThread = sFetchThread
        val isGoing = DETAIL_GOING == detail

        if (fetchThread != null && fetchThread.videoId == timer.videoId && fetchThread.startMs >= timer.fetchMs
                && fetchThread.startMs <= queueEndMs) {
            appendPart(result, "on its thread at " + (fetchThread.startMs - timer.fetchMs) + " ms")

            // Still waiting, on its thread: where
            if (isGoing) {
                appendPart(result, describeWait(fetchThread.thread))
            }
        } else if (isGoing) {
            appendPart(result, "no thread yet")
        }

        appendPart(result, detail)

        return if (result.length > 0) result.toString() else null
    }

    private fun appendPart(result: StringBuilder, part: String?) {
        if (part != null) {
            result.append(if (result.length > 0) ", " else "").append(part)
        }
    }

    /**
     * Where the thread is, e.g. "BLOCKED in FetchStages.begin < FormatInfoWrapper.getFormatInfo": its state, then its first frames of
     * the app and the services, innermost first. Null for one that ended.
     */
    @VisibleForTesting
    @Nullable
    internal fun describeWait(thread: Thread): String? {
        val state = thread.state

        if (state == Thread.State.TERMINATED) {
            return null
        }

        val frames = StringBuilder()
        var count = 0

        for (frame in thread.stackTrace) {
            val className = frame.className

            if (!className.startsWith("com.campsite1191.cove.") || className == VideoStarts::class.java.name
                    || className.startsWith(VideoStarts::class.java.name + "$")) {
                continue
            }

            var simpleName = className.substring(className.lastIndexOf('.') + 1)
            val inner = simpleName.indexOf('$')
            simpleName = if (inner > 0) simpleName.substring(0, inner) else simpleName
            frames.append(if (count > 0) " < " else "").append(simpleName).append('.').append(frame.methodName)

            if (++count >= MAX_WAIT_FRAMES) {
                break
            }
        }

        return if (count > 0) "$state in $frames" else state.toString()
    }

    private fun addToBuffering(timer: Timer, name: String, detail: String?, startMs: Long, endMs: Long) {
        val buffering = timer.findOpen(STAGE_BUFFERING)

        if (buffering != null) {
            buffering.children.add(VideoStart.Stage(name, detail, 1, startMs, endMs))
        } else {
            timer.open(name, detail, startMs).endMs = endMs
        }
    }

    /**
     * The start going on. One that's run too long is late or given up (see #giveUp), its give-up not run yet (e.g. the main thread busy).
     */
    @Nullable
    private fun getTimer(): Timer? {
        val timer = sTimer

        if (timer != null && sClock.now() - timer.t0 > (if (timer.isLate) MAX_RECORDED_MS else MAX_START_MS)) {
            giveUp()
            return if (sTimer === timer) timer else null
        }

        return timer
    }

    /**
     * The start going on, if it's the video's: none for a video with no ID
     */
    @Nullable
    private fun getTimer(videoId: String?): Timer? {
        val timer = getTimer()

        return if (timer != null && videoId != null && videoId == timer.videoId) timer else null
    }

    /**
     * E.g. 2.1 MB, 640 KB
     */
    @JvmStatic
    fun formatBytes(bytes: Long): String {
        if (bytes >= 1_000_000) {
            return String.format(Locale.US, "%.1f MB", bytes / 1_000_000f)
        }

        return String.format(Locale.US, "%d KB", Math.round(bytes / 1_000f))
    }

    private fun save(start: VideoStart) {
        val context = sContext

        if (context != null) {
            VideoStartLog.instance(context).record(start)
        }
    }

    private fun saveFrames(ts: Long, frames: JSONObject) {
        val context = sContext

        if (context != null) {
            VideoStartLog.instance(context).addFrames(ts, frames)
        }
    }

    /**
     * Prepared, the player has its engine: Cronet's is made by then
     */
    @Nullable
    private fun getEffectiveEngine(): String? {
        val context = sContext ?: return null

        try {
            return Utils.getEffectiveNetworkEngine(context)
        } catch (e: RuntimeException) {
            // Cronet couldn't be checked: recorded without it
            return null
        }
    }

    /**
     * Of the app's process, now. -1 when not known.
     */
    @JvmStatic
    fun getSinceProcessStartMs(): Long {
        val processStart = sProcessStart.now()
        val now = sClock.now()

        return if (processStart > 0 && now >= processStart) now - processStart else -1L
    }

    @VisibleForTesting
    internal fun resetForTesting() {
        sTimer = null
        sFetchThread = null
        sOpenStepDepth = 0
        sPlayed.clear()
        Plays.resetForTesting()
        sReloadableId = null
        sRecoveryId = null
        sRecoveryFromMs = -1
        sRecoveryReloads = 0
        Arrays.fill(sIsChunkStarted, false)
        Arrays.fill(sIsChunkDone, false)
        sPreparedMs = -1
        sEngine = EngineSource { getEffectiveEngine() }
        sHasStarted = false
        sListener = null
        sClock = Clock { SystemClock.elapsedRealtime() }
        sWallClock = Clock { System.currentTimeMillis() }
        sProcessStart = Clock { Process.getStartElapsedRealtime() }
        sFetchStages = object : FetchStageSource {
            override fun take(videoId: String?): List<FetchStages.Stage> {
                return FetchStages.take(videoId)
            }

            override fun peek(videoId: String?): List<FetchStages.Stage> {
                return FetchStages.peek(videoId)
            }
        }
        sScheduler = HandlerScheduler()
        sLoadHolds = LoadHoldSource { fromMs, toMs -> LoadHolds.take(fromMs, toMs) }
        sConnections = LoadHoldSource { fromMs, toMs -> Connections.take(fromMs, toMs) }
        sBackoffs = LoadHoldSource { fromMs, toMs -> ServerBackoffs.take(fromMs, toMs) }
        sLiveHeadWaits = LoadHoldSource { fromMs, toMs -> LiveHeadWaits.take(fromMs, toMs) }
        sInitResends = LoadHoldSource { fromMs, toMs -> InitResends.take(fromMs, toMs) }
        sProtection = ProtectionSource { videoId, fromMs, toMs -> ProtectionStatuses.take(videoId, fromMs, toMs) }
        sLoadErrors = LoadHoldSource { fromMs, toMs -> LoadErrors.take(fromMs, toMs) }
        sRendererWaits = LoadHoldSource { fromMs, toMs -> RendererWaits.take(fromMs, toMs) }
        sRecorder = Recorder { start -> save(start) }
        sFramesRecorder = FramesRecorder { ts, frames -> saveFrames(ts, frames) }
        sWarmUps = WarmUpSource { WarmUps.snapshot() }
        sWarmUpFollowUps = 0
        sState = StateSource { getState() }
        sIsHeapHigh = HeapSource { HeapContents.isHigh() }
        sPreviousExit = StateSource { getPreviousExit() }
        sStartCheck = TextSource { StartPlaybackCheck.describe() }
        sCodecInit = CodecInitSource { trackType -> CodecInitTimes.last(trackType) }
        sStartProgress = StartProgressSink { isInProgress -> tellStartInProgress(isInProgress) }
        sIsStartInProgressTold = false
        sIsReplacing = false
    }
}
