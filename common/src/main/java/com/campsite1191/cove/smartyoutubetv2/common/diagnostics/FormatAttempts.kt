package com.campsite1191.cove.smartyoutubetv2.common.diagnostics

import android.annotation.SuppressLint
import android.content.Context

import androidx.annotation.VisibleForTesting
import androidx.media3.common.Format

import com.campsite1191.cove.mediaserviceinterfaces.data.MediaFormat
import com.campsite1191.cove.sharedutils.helpers.Helpers
import com.campsite1191.cove.smartyoutubetv2.common.exoplayer.selector.FormatItem
import com.campsite1191.cove.smartyoutubetv2.common.prefs.PlayerData
import com.campsite1191.cove.youtubeapi.videoinfo.V2.ClientAttempts

import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

import java.util.ArrayDeque
import java.util.ArrayList
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.regex.Pattern

/**
 * The video and audio formats the player tried for the video playing, in order, and whether each worked, video and audio apart.
 * A failure of the video gets the ones tried so far (see PlayerFailure#record). When the video is left, the ones tried and found
 * out about after its last failure are recorded too, so that its failures end with the last one tried, whether it played or not
 * (see PlayerFailureLog#readAll). Used on the main thread.
 */
object FormatAttempts {
        /**
         * Played: the video rendered a frame, the audio's clock moved on while playing
         */
        const val STATUS_WORKED = "worked"
        /**
         * An error of the stream (its decoder, renderer or segments)
         */
        const val STATUS_FAILED = "failed"
        /**
         * Neither: e.g. the whole player failed before it played (a 403), or it's just started
         */
        const val STATUS_UNKNOWN = "unknown"
        /**
         * Of the counts only (see #countPlayback): audio failed for a silence from its start (see #onAudioSilent), counted apart from a
         * stream's failure. P9TR7YGS: 1351 of ~2900 plays "audio failed" on a Shield whose recorded failures were silent intros, so the
         * counts couldn't say whether a format's audio failed there.
         */
        const val STATUS_SILENT = "silent"
        /**
         * Why an attempt began: the video's first formats
         */
        internal const val REASON_FIRST = "first"
        /**
         * A card's preview (the embedded player), not the video's player: P48M563T's "640x360 avc1 30fps, first, played 0ms/4s" was a
         * muted preview, listed as the video's first attempt
         */
        internal const val REASON_PREVIEW = "preview"
        /**
         * Other formats than the last attempt's (e.g. another quality, or a fallback)
         */
        internal const val REASON_FORMATS_CHANGED = "formats_changed"
        /**
         * The same formats again, after the last attempt failed or a failure of the video was recorded (e.g. a stall)
         */
        internal const val REASON_AFTER_FAILURE = "after_failure"
        /**
         * Other formats the user picked in the player's quality menu (see #onSelected): a change with nothing before it read as a fallback
         * of the app's, or a guess (0HCC641V #1, #2: AV1 to AVC 1080p50 at 0:45 and 0:20, no failure nor command before either)
         */
        const val REASON_USER_SELECTED = "user_selected"
        /**
         * Another codec the app picked for the playback speed: the one playing dropped frames at its rate on other videos (see
         * ErrorFixerController#applySpeedCodec)
         */
        const val REASON_SPEED_CODEC = "speed_codec"
        /**
         * A smaller size the app picked for the playback speed: every codec of the size playing had dropped frames at its rate on other
         * videos (see ErrorFixerController#applySpeedCodec)
         */
        const val REASON_SPEED_QUALITY = "speed_quality"
        /**
         * The display's size the app picked: a bigger one dropped frames (see ErrorFixerController#applyDisplaySizeLowering)
         */
        const val REASON_DISPLAY_SIZE = "display_size"
        /**
         * A lower format the app picked in the player that plays, for stalls or frame drops (see ErrorFixerController#setLowerFormat): not
         * the user's pick of a moment before, whose reason it read as within SELECTED_REASON_MS (0MN3HFCF #2)
         */
        const val REASON_LOWERED = "lowered"
        /**
         * A higher format the app picked in the player that plays, back toward the one a lowering for the line's speed went down from, the
         * line keeping up with it again (see ErrorFixerController#checkRaise)
         */
        const val REASON_RAISED = "raised"
        /**
         * A reason told before the tracks change (see #onSelected) is theirs this long: a pick of the formats playing changes nothing
         */
        private const val SELECTED_REASON_MS = 10_000L
        /**
         * Of the requested one: no format like it was tried
         */
        const val STATUS_NOT_ATTEMPTED = "not_attempted"
        /**
         * The last one is replaced past it: it's the one that matters most
         */
        @VisibleForTesting
        internal const val MAX_ATTEMPTS = 20
        private const val AUTO = "auto"
        /**
         * E.g. 1920x1080 vp09 30fps, 3840x2160 vp09 hdr 60fps (see PlayerFailure#describeVideo)
         */
        private val VIDEO: Pattern = Pattern.compile("^(\\d+)x(\\d+) (\\S+)( hdr)?(?: (\\d+)fps)?\$")
        private var sVideoId: String? = null
        private var sClient: String? = null
        private var sProtocol: String? = null
        private var sSessionStart = 0L
        /**
         * The application's (no activity kept), for the counts of how the formats played (see #count)
         */
        @SuppressLint("StaticFieldLeak")
        private var sContext: Context? = null
        /**
         * Played this long, or failed, to be counted
         */
        private const val COUNTED_PLAYED_MS = 10_000L
        private val sAttempts = ArrayList<Attempt>()
        /**
         * The video failed (see #snapshot)
         */
        private var sHasFailed = false
        /**
         * Since the video last failed, it tried another one, found out whether one worked, or played or stalled again: the failure's
         * formats are written again at the end (see #end)
         */
        private var sIsChangedSinceFailure = false
        /**
         * The one tried last failed: the same one again is another attempt
         */
        private var sIsLastFailed = false

        /**
         * Of the stream: past it the list is cut
         */
        private const val MAX_OFFERED = 30
        /**
         * Buffering this soon after a seek is the seek's, not a stall
         */
        private const val SEEK_BUFFERING_MS = 2_000L
        @VisibleForTesting
        @JvmField
        internal var sClock: Clock = Clock { System.currentTimeMillis() }
        private const val RECENT_LOADS_MS = 30_000L
        /**
         * A load in flight counts toward the throughput once it's been going this long (see #getRecentThroughputKbps): before, its wait for
         * an answer is most of its time
         */
        private const val MIN_IN_FLIGHT_MS = 2_000L
        /**
         * Of the video segments loaded in the last RECENT_LOADS_MS, at least this much of the video: fewer say too little of its bitrate
         * there (see getRecentVideoKbps)
         */
        private const val MIN_RECENT_VIDEO_MS = 4_000L
        /**
         * Slower than the format plays by this much or more: far too slow for it (see #isFarTooSlow)
         */
        private const val FAR_TOO_SLOW_RATIO = 4
        /**
         * A format that played this long on loads that came this many times faster than it plays, all in all, isn't on a line too slow
         * for it (see #isSlowedAfterLongPlay)
         */
        private const val LONG_PLAY_MS = 10 * 60_000L
        private const val LONG_PLAY_FAST_RATIO = 3
        /**
         * Of #isFastOverLongPlay: how many times faster than the format's average bitrate its loads came over its long play
         */
        private const val LONG_PLAY_FAST_ENOUGH_RATIO = 1.5f
        /**
         * Of #isFastOverLongPlay: a shorter play, this long or more, on loads this many times faster than the format's average bitrate, its
         * own or the ones of the responses before a crawl cut (see #onCrawlCut). KQTV8EAX #1-#2: 4K crawled after 90 s and 3.5 min on a line
         * proven at 36 and 52 Mbps (2 and 1.9 times its bitrate, the attempt's own 1.8 times in #2), lowered for the rest of the video.
         */
        private const val SHORT_PLAY_MS = 60_000L
        private const val SHORT_PLAY_FAST_RATIO = 1.75f
        /**
         * Buffering, a load in flight with no byte for this long has stopped (see #isLoadStopped)
         */
        @VisibleForTesting
        internal const val STOPPED_LOAD_MS = 2_000L
        /**
         * Buffering, no load in flight and none finished for this long: the loads have stopped (see #isLoadStopped)
         */
        @VisibleForTesting
        internal const val NO_LOAD_MS = 5_000L
        /**
         * Of an attempt: a server more is a redirect or another reload
         */
        @VisibleForTesting
        internal const val MAX_HOSTS = 4
        /**
         * The servers the video's segments were asked of, in the order first asked: a server's number is its place + 1. Of the video, not
         * of an attempt: the reload's server is told apart from the one before's. Only their numbers are recorded, not their names.
         */
        private val sHosts = ArrayList<String>()
        /**
         * The servers of the video left (see #reset), till the next one asks its first: a start that never played is written up once it's
         * left, after its video ended here, and its connections were told with no server number (FE3H8Z7Z: two starts left after init
         * chunks timed out 2-3 times, 7FK3424J's live ones), so whether their retries left the first server wasn't known
         */
        private val sLeftHosts = ArrayList<String>()
        /**
         * Of the video's formats (see #onFormatsMade), 0 for not known
         */
        private var sFormatsCreatedMs = 0L
        private var sFormatsAskedMs = 0L
        /**
         * The numbers of the servers asked since the player was prepared with its source (see #onPrepare), and that source's: an attempt
         * is made when its tracks are known, after the first requests (see #onTracks)
         */
        private var sSourceHosts: MutableList<Int> = ArrayList()
        private var sSource = 0L
        private val sOfferedVideo = LinkedHashSet<String>()
        private val sOfferedAudio = LinkedHashSet<String>()
        private var sLastSeekMs = -1L
        /**
         * Another for each format tried (see #getAttemptId)
         */
        private var sAttemptId = 0L
        /**
         * Of the video, whatever the formats: its last stretch of playing, from when (-1 till it played) to when (-1 while it goes on), and
         * how long it hadn't played before it (-1 when it's the first)
         */
        private var sStretchStart = -1L
        private var sStretchEnd = -1L
        private var sStoppedBeforeMs = -1L
        /**
         * Of the formats the stream played was made of, by their id (the itag): their average bitrate, from their size and length (see
         * #onFormats). The stream's, the Format's, is YouTube's "bitrate", nearer the peak: 104.7 Mbps for a 4K60 format the connection
         * kept up with at 52.6 Mbps (CX17FXZW #15). Read on the loads' threads too (see #getFormatAverageKbps).
         */
        private val sAverageKbps: MutableMap<String, Int> = ConcurrentHashMap()
        /**
         * The responses ended for crawling lately, oldest first (see #onCrawlCut): a stall's (see #addStallDetails)
         */
        private val sCrawlCuts = ArrayDeque<CrawlCut>()
        /**
         * A stall tells the crawling responses ended this long before it (see #addStallDetails)
         */
        private const val CRAWL_CUTS_TOLD_MS = 2 * 60_000L
        private const val MAX_CRAWL_CUTS_KEPT = 8
        /**
         * A crawl cut's load of the video (see #onCrawlCut): the responses before it tell the line's speed against the video's bitrate
         */
        const val LOAD_VIDEO_CHUNK = "video chunk"
        /**
         * Why the next other formats are played (see #onSelected), and when it was told: null for none
         */
        private var sSelectedReason: String? = null
        /**
         * The attempt switched from by the last one's tracks (see #onTracks), null for none: what the formats left had done (see #getLeft)
         */
        private var sLeftAttempt: Attempt? = null
        private var sSelectedAt = 0L
        /**
         * Since when the player buffers to play (see #onBuffering), -1 while it doesn't (playing, paused, stopped): see #isLoadStopped
         */
        private var sBufferingSince = -1L
        /**
         * When a segment last finished loading, with media or not (see #onLoad), and when the source was last prepared: -1 for not since
         * the video began
         */
        private var sLastLoadEndMs = -1L
        /**
         * How many segments of a track brought media, of any video, since the app began (see #getMediaLoads)
         */
        private var sMediaLoads = 0L
        private var sPreparedMs = -1L
        /**
         * The decoders the player has (see #onDecoder), and the codec family of the formats they were made for (e.g. "avc", "opus"): the
         * player keeps them from one source to the next (see ExoPlayerController#resetPlayerState), and a kept one decodes the next attempt
         * of its family without being told again. Null for none.
         */
        private var sVideoDecoderInUse: String? = null
        private var sVideoDecoderFamily: String? = null
        private var sAudioDecoderInUse: String? = null
        private var sAudioDecoderFamily: String? = null

    internal fun interface Clock {
        fun now(): Long
    }

    private class Attempt(video: String?, audio: String?, client: String?, protocol: String?) {
        /**
         * As the player's tracks told it (see #onTracks), null when they didn't: what tells another attempt from this one
         */
        val trackVideo: String? = video
        /**
         * The one reported: the tracks', else the video decoder's input (see #onVideoFormat)
         */
        var video: String? = video
        val audio: String? = audio
        /**
         * Where its formats are from and how they're played, when it was tried (see #onSource): after a switch, another client's
         */
        val client: String? = client
        val protocol: String? = protocol
        /**
         * Of the video format, as the stream gives it: -1 when it doesn't
         */
        var videoBitrateKbps = -1
        /**
         * Of the video format, from its size and length (see #onFormats): -1 when not known. What the throughput is to keep up with.
         */
        var videoAverageKbps = -1
        var videoStatus: String = FormatAttempts.STATUS_UNKNOWN
        var audioStatus: String = FormatAttempts.STATUS_UNKNOWN
        var videoDecoder: String? = null
        var audioDecoder: String? = null
        var droppedFrames = 0
        var playedMs = 0L
        /**
         * Reported silent (see PlaybackHealth#KIND_AUDIO_SILENT), how long it had played when the sound came back: -1 for one that
         * wasn't, or whose sound didn't come back
         */
        var soundBackMs = -1L
        /**
         * Its audio was marked failed for a silence from its start (see #onAudioSilent): its sound coming back takes the mark back
         */
        var isAudioFailedSilent = false
        var stalls = 0
        var stallMs = 0L
        /**
         * Paused in a stall (see #onPausedInBuffering): played again while it still buffers, the stall goes on, it isn't another
         */
        var isStallPaused = false
        var loadedBytes = 0L
        var loadMs = 0L
        /**
         * Finished in the last RECENT_LOADS_MS, oldest first: {when, bytes, load time}
         */
        val recentLoads = ArrayDeque<LongArray>()
        /**
         * The video's segments of them whose place in the video is known: {when, bytes, ms of the video}
         */
        val recentVideoLoads = ArrayDeque<LongArray>()
        /**
         * Of each track's last load that brought media (see #onLoad): when it finished and where it ends in the video
         */
        var videoLoadedAt = -1L
        var audioLoadedAt = -1L
        var videoLoadedToMs = -1L
        var audioLoadedToMs = -1L
        /**
         * Of each track, the loads that brought no media since its last one that did: a SABR live stream's head waits (see #onLoad)
         */
        var videoHeadWaits = 0
        var audioHeadWaits = 0
        var hasPlayed = false
        var isVideoRendered = false
        /**
         * Counted for good: done with (see #count)
         */
        var isCounted = false
        /**
         * Counted so far while it played on (see #countSoFar): how long it had played, and its statuses then. -1 till it's counted.
         */
        var countedMs = -1L
        var countedVideoStatus: String? = null
        var countedAudioStatus: String? = null
        var playingSince = -1L
        /**
         * How long it played at each speed (see PlaybackSpeed): the drops of a 50 fps format at 1.5x are 75 frames a second's
         */
        val speeds = SpeedTimes()
        var stallSince = -1L
        /**
         * Of its stalls that ended, the longest (see #endStall)
         */
        var longestStallMs = 0L
        /**
         * Of its stalls that ended with no stall failure of their own (see #onStallFailure), the longest: a stall's report goes by it
         * (see PlaybackHealth#LONG_STALL_MS)
         */
        var longestUnfailedStallMs = 0L
        /**
         * Its stall going on got a failure of its own: the long buffering's (see #onStallFailure)
         */
        var isStallFailed = false
        /**
         * The numbers of the servers its segments were asked of (see sHosts)
         */
        val hosts = ArrayList<Int>()
        /**
         * Its requests are its source's (see sSource) from when its tracks were known
         */
        var source = -1L
        /**
         * Why it began (see REASON_FIRST)
         */
        var reason = FormatAttempts.REASON_FIRST
        /**
         * Its responses ended for crawling (see #onCrawlCut)
         */
        var crawlCuts = 0

        fun isSameFormats(other: Attempt): Boolean {
            return Helpers.equals(trackVideo, other.trackVideo) && Helpers.equals(audio, other.audio)
        }
    }

    /**
     * A response ended for crawling (see #onCrawlCut)
     */
    private class CrawlCut(atMs: Long, load: String?, kbps: Long, provenKbps: Long, server: Int, sessionRenewal: String?) {
        val atMs: Long = atMs
        val load: String? = load
        val kbps: Long = kbps
        val provenKbps: Long = provenKbps
        /**
         * Of its server, as an attempt's hosts: -1 when not known
         */
        val server: Int = server
        /**
         * What it did of the stream's session, e.g. "asked" (see CrawlCutDataSource#SESSION_RENEWAL_ASKED), null for nothing
         */
        val sessionRenewal: String? = sessionRenewal
    }

    /**
     * The same video again (a reload after a failure) goes on with its attempts
     */
    @JvmStatic
    fun onNewVideo(context: Context, videoId: String?) {
        if (videoId == null || videoId == sVideoId) {
            return
        }

        end(context)

        sContext = context.applicationContext
        sVideoId = videoId
        sSessionStart = PlayerFailureLog.instance(context).now()
    }

    /**
     * The player selected these for the video
     */
    @JvmStatic
    fun onTracks(video: FormatItem?, audio: FormatItem?) {
        onTracks(video, audio, false)
    }

    /**
     * @param isPreview of a card's preview, the embedded player (see #REASON_PREVIEW)
     */
    @JvmStatic
    fun onTracks(video: FormatItem?, audio: FormatItem?, isPreview: Boolean) {
        if (sVideoId == null) {
            return
        }

        val attempt = Attempt(PlayerFailure.describeVideo(video), PlayerFailure.describeAudio(audio), sClient, sProtocol)
        attempt.videoBitrateKbps = getBitrateKbps(video)
        attempt.videoAverageKbps = getAverageKbps(video)
        val last = getLast()

        if (last != null && last.isSameFormats(attempt) && !sIsLastFailed) {
            // Goes on, in this source too (e.g. the engine restarted)
            useSource(last)
            sLeftAttempt = null
            return
        }

        useSource(attempt)
        // Its decoders, when the player kept the ones of its codecs: it isn't told of them again (see #onDecoder)
        attempt.videoDecoder = getKeptDecoder(true, attempt.video)
        attempt.audioDecoder = getKeptDecoder(false, attempt.audio)

        if (last != null) {
            // The user's pick in the quality menu, the formats that failed too: theirs, a play of its own, not a retry of the app's
            // (ZZ56RGVF #4, #5: VP9 720p60 picked again after its drops read as after_failure)
            val selected = takeSelectedReason()
            attempt.reason = selected ?: if (last.isSameFormats(attempt)) REASON_AFTER_FAILURE else REASON_FORMATS_CHANGED
        }

        if (isPreview) {
            attempt.reason = REASON_PREVIEW
        }

        sLeftAttempt = last

        // Switched while playing (e.g. another quality): this one plays from now
        val isPlaying = last != null && last.playingSince >= 0
        stopTimers(last)
        count(last)

        if (last != null && REASON_AFTER_FAILURE == attempt.reason && last.countedMs >= 0) {
            // The same formats again after it failed (e.g. a restart, in a loop of them): the play it goes on with, not another. Each
            // restart was a play whose sound failed (FARAJV5R: 885 of 997 plays of vp9 720p24 + mp4a). Its time and how it ends count.
            attempt.countedMs = 0
            attempt.countedVideoStatus = last.countedVideoStatus
            attempt.countedAudioStatus = last.countedAudioStatus
        }

        if (isPlaying) {
            attempt.playingSince = sClock.now()
        }

        if (sAttempts.size >= MAX_ATTEMPTS) {
            sAttempts[sAttempts.size - 1] = attempt
        } else {
            sAttempts.add(attempt)
        }

        sAttemptId++

        sIsLastFailed = false
        sIsChangedSinceFailure = true
    }

    /**
     * The attempt just switched from, as the last tracks told (see #onTracks), and why the one after it began: null when none was left
     * (the video's first formats, or the same ones going on)
     */
    @JvmStatic
    fun getLeft(): Left? {
        val left = sLeftAttempt
        val last = getLast()

        if (left == null || last == null || left === last) {
            return null
        }

        return Left(left.droppedFrames, left.playedMs, last.reason)
    }

    /**
     * Of the attempt just switched from (see #getLeft)
     */
    class Left internal constructor(droppedFrames: Int, playedMs: Long, nextReason: String) {
        @JvmField
        val droppedFrames: Int = droppedFrames
        /**
         * In real time, whatever the speed
         */
        @JvmField
        val playedMs: Long = playedMs
        /**
         * Of the attempt that followed it, e.g. REASON_USER_SELECTED
         */
        @JvmField
        val nextReason: String = nextReason
    }

    /**
     * Other formats are asked for, for this reason (see REASON_USER_SELECTED, REASON_SPEED_CODEC): the next attempt's, when its tracks
     * change within SELECTED_REASON_MS
     */
    @JvmStatic
    fun onSelected(reason: String) {
        sSelectedReason = reason
        sSelectedAt = sClock.now()
    }

    /**
     * The reason told for the next other formats (see #onSelected), null when none was within SELECTED_REASON_MS
     */
    private fun takeSelectedReason(): String? {
        val reason = if (sSelectedReason != null && sClock.now() - sSelectedAt <= SELECTED_REASON_MS) sSelectedReason else null
        sSelectedReason = null

        return reason
    }

    /**
     * The player's speed changes (see PlaybackSpeed#onChanged): the time played till now was at the speed before
     */
    @JvmStatic
    internal fun onSpeedChanged() {
        val last = getLast()

        if (last != null && last.playingSince >= 0) {
            val now = sClock.now()
            addPlayed(last, now - last.playingSince)
            last.playingSince = now
        }
    }

    /**
     * Played this long at the speed it plays at now (see #onSpeedChanged)
     */
    private fun addPlayed(attempt: Attempt, playedMs: Long) {
        attempt.playedMs += playedMs
        attempt.speeds.add(PlaybackSpeed.get(), playedMs)
    }

    /**
     * The player was prepared with a source of the video (e.g. again, by a reload): its requests are of the attempt its tracks make
     */
    @JvmStatic
    fun onPrepare() {
        sSource++
        sSourceHosts = ArrayList()
        sPreparedMs = sClock.now()
    }

    /**
     * A segment of the video is asked of the server (see Uri#getHost)
     */
    @JvmStatic
    fun onRequest(host: String?) {
        if (sVideoId == null || host == null) {
            return
        }

        var index = sHosts.indexOf(host)

        if (index < 0) {
            // The video asks its own now: the left one's are another video's
            sLeftHosts.clear()
            sHosts.add(host)
            index = sHosts.size - 1
        }

        addHost(sSourceHosts, index + 1)
        val last = getLast()

        if (last != null && last.source == sSource) {
            addHost(last.hosts, index + 1)
        }
    }

    /**
     * A media response of the video crawled, and was ended where it got to for the rest to be asked for again (see the app's
     * CrawlCutDataSource). On the player's thread.
     *
     * @param load e.g. "video chunk"
     * @param kbps how fast it came over its last seconds
     * @param provenKbps how fast the responses before it came
     * @param host its server's
     * @param sessionRenewal what it did of the SABR stream's session: "asked" (a new one asked for, its next host having crawled too),
     *                       "moved" (its rest asked with the one swapped in since it was asked), null for nothing
     */
    @JvmStatic
    fun onCrawlCut(load: String?, kbps: Long, provenKbps: Long, host: String?, sessionRenewal: String?) {
        if (sVideoId == null) {
            return
        }

        val last = getLast()

        if (last != null) {
            last.crawlCuts++
        }

        sCrawlCuts.addLast(CrawlCut(sClock.now(), load, kbps, provenKbps, getHostNumber(host), sessionRenewal))

        while (sCrawlCuts.size > MAX_CRAWL_CUTS_KEPT) {
            sCrawlCuts.removeFirst()
        }
    }

    /**
     * Of the format the stream was made from, by its id (the itag): its average bitrate (see #onFormats), -1 when not known. On any thread.
     */
    @JvmStatic
    fun getFormatAverageKbps(id: String?): Int {
        val averageKbps = if (id != null) sAverageKbps[id] else null

        return averageKbps ?: -1
    }

    /**
     * The number of a server among the ones the video's segments were asked of (see sHosts), -1 for another (e.g. not asked yet).
     * On the player's thread, as the requests are.
     */
    @JvmStatic
    fun getHostNumber(host: String?): Int {
        if (host == null) {
            return -1
        }

        var index = sHosts.indexOf(host)

        if (index < 0 && sHosts.isEmpty()) {
            index = sLeftHosts.indexOf(host)
        }

        return if (index >= 0) index + 1 else -1
    }

    private fun useSource(attempt: Attempt) {
        attempt.source = sSource

        for (host in sSourceHosts) {
            addHost(attempt.hosts, host)
        }
    }

    private fun addHost(hosts: MutableList<Int>, host: Int) {
        if (!hosts.contains(host) && hosts.size < MAX_HOSTS) {
            hosts.add(host)
        }
    }

    /**
     * The tracks the stream has, to see whether the requested one was there
     */
    @JvmStatic
    fun onOffered(video: List<FormatItem?>?, audio: List<FormatItem?>?) {
        if (sVideoId == null) {
            return
        }

        addOffered(sOfferedVideo, video, true)
        addOffered(sOfferedAudio, audio, false)
    }

    /**
     * The decoder that took the stream of the one tried last (or failed to)
     */
    @JvmStatic
    fun onDecoder(isVideo: Boolean, name: String?) {
        val last = getLast()

        if (name == null) {
            return
        }

        // The player's, whatever the attempt: of formats not known (no attempt yet), it's given to none (see #getKeptDecoder)
        if (isVideo) {
            sVideoDecoderInUse = name
            sVideoDecoderFamily = if (last != null) getFamily(true, last.video) else null
        } else {
            sAudioDecoderInUse = name
            sAudioDecoderFamily = if (last != null) getFamily(false, last.audio) else null
        }

        if (last == null) {
            return
        }

        if (isVideo) {
            last.videoDecoder = name
        } else {
            last.audioDecoder = name
        }
    }

    /**
     * The player's decoders were released (see ExoPlayerController#releasePlayer): the next attempt's are made anew, and told
     */
    @JvmStatic
    fun onDecodersReleased() {
        sVideoDecoderInUse = null
        sVideoDecoderFamily = null
        sAudioDecoderInUse = null
        sAudioDecoderFamily = null
    }

    /**
     * The decoder the player has for the format's codec family (see #onDecoder): a decoder is kept only for a format of its own codec
     * (see MediaCodecRenderer#canKeepCodec), one that isn't is replaced and told. Null for none.
     */
    private fun getKeptDecoder(isVideo: Boolean, format: String?): String? {
        val family = getFamily(isVideo, format)
        val inUse = if (isVideo) sVideoDecoderInUse else sAudioDecoderInUse

        return if (family != null && family == (if (isVideo) sVideoDecoderFamily else sAudioDecoderFamily)) inUse else null
    }

    /**
     * E.g. "avc" of "1920x1080 avc1 30fps", "opus" of "opus 160k": null when unknown
     */
    private fun getFamily(isVideo: Boolean, format: String?): String? {
        if (format == null) {
            return null
        }

        if (!isVideo) {
            return getCodecFamily(format.split(" ")[0])
        }

        val matcher = VIDEO.matcher(format)

        return if (matcher.matches()) getCodecFamily(matcher.group(3)) else null
    }

    /**
     * The format the video decoder was given: the one tried last's, when the player's tracks didn't tell it (C4JB8CZX: a VISIONOS DASH
     * play recorded "video -" next to its VP9 decoder, and 3 plays counted as "- + mp4a")
     */
    @JvmStatic
    fun onVideoFormat(format: Format?) {
        val last = getLast()

        if (last == null || last.video != null || format == null) {
            return
        }

        last.video = PlayerFailure.describeVideo(format)

        if (last.videoDecoder == null) {
            last.videoDecoder = getKeptDecoder(true, last.video)
        } else if (last.videoDecoder == sVideoDecoderInUse && sVideoDecoderFamily == null) {
            // Made before its format was known (see #onDecoder)
            sVideoDecoderFamily = getFamily(true, last.video)
        }

        if (last.videoBitrateKbps <= 0 && format.bitrate > 0) {
            last.videoBitrateKbps = format.bitrate / 1_000
        }
    }

    @JvmStatic
    fun onDroppedFrames(count: Int) {
        val last = getLast()

        if (last != null) {
            last.droppedFrames += count
        }
    }

    /**
     * A segment loaded: the throughput of the one tried last
     */
    @JvmStatic
    fun onLoad(bytes: Long, durationMs: Long) {
        val last = getLast()

        if (last != null && bytes > 0 && durationMs >= 0) {
            last.loadedBytes += bytes
            last.loadMs += durationMs
            val now = sClock.now()
            last.recentLoads.addLast(longArrayOf(now, bytes, durationMs))

            while (now - last.recentLoads.peekFirst()[0] > RECENT_LOADS_MS) {
                last.recentLoads.removeFirst()
            }
        }
    }

    /**
     * @param mediaEndMs where the segment ends in the video, negative when unknown
     */
    @JvmStatic
    fun onLoad(bytes: Long, durationMs: Long, isVideo: Boolean, isAudio: Boolean, mediaEndMs: Long) {
        onLoad(bytes, durationMs, isVideo, isAudio, -1L, mediaEndMs)
    }

    /**
     * @param mediaStartMs where the segment starts in the video, negative when unknown
     * @param mediaEndMs where it ends, negative when unknown
     */
    @JvmStatic
    fun onLoad(bytes: Long, durationMs: Long, isVideo: Boolean, isAudio: Boolean, mediaStartMs: Long, mediaEndMs: Long) {
        onLoad(bytes, durationMs, isVideo, isAudio, mediaStartMs, mediaEndMs, true)
    }

    /**
     * @param mediaStartMs where the segment starts in the video, negative when unknown
     * @param mediaEndMs where it ends, negative when unknown
     * @param hasMedia it brought media. A SABR answer with none (a live stream's head wait, see
     * DefaultSabrChunkSource#maybeWaitForLiveSegment) has only the bounds its request guessed: it's counted apart, the track's last load
     * stays the last one that brought some. 6BX0H5B1 kdzde6WEifE read "loaded 5000 ahead" on both tracks with 0 video input buffers;
     * T9ZRj_81DDk 5049-5070 ahead, its audio renderer not ready for 2 min.
     */
    @JvmStatic
    fun onLoad(bytes: Long, durationMs: Long, isVideo: Boolean, isAudio: Boolean, mediaStartMs: Long, mediaEndMs: Long,
               hasMedia: Boolean) {
        onLoad(bytes, durationMs)

        // Not a subtitle's: the buffer doesn't wait for them (see #isLoadStopped)
        if (isVideo || isAudio) {
            sLastLoadEndMs = sClock.now()
        }

        if ((isVideo || isAudio) && hasMedia && bytes > 0) {
            sMediaLoads++
        }

        val last = getLast()

        if (last == null) {
            return
        }

        if (!hasMedia) {
            if (isVideo) {
                last.videoHeadWaits++
            } else if (isAudio) {
                last.audioHeadWaits++
            }

            return
        }

        if (isVideo) {
            val now = sClock.now()
            last.videoLoadedAt = now
            last.videoLoadedToMs = mediaEndMs
            last.videoHeadWaits = 0

            if (bytes > 0 && mediaStartMs >= 0 && mediaEndMs > mediaStartMs) {
                last.recentVideoLoads.addLast(longArrayOf(now, bytes, mediaEndMs - mediaStartMs))

                while (now - last.recentVideoLoads.peekFirst()[0] > RECENT_LOADS_MS) {
                    last.recentVideoLoads.removeFirst()
                }
            }
        } else if (isAudio) {
            last.audioLoadedAt = sClock.now()
            last.audioLoadedToMs = mediaEndMs
            last.audioHeadWaits = 0
        }
    }

    /**
     * What a long stall (see ErrorFixerController#onLongBuffering) came from: which track ran out, and whether the connection is too slow
     * for the format or its request hangs. Of the format tried. A health "stalls" failure and a source's engine error have them too (see
     * ErrorFixerController#onHealthFailure, #addSourceErrorDetails).
     */
    @JvmStatic
    fun addStallDetails(failure: PlayerFailure, positionMs: Long) {
        val last = getLast()

        if (last == null) {
            return
        }

        val now = sClock.now()
        val throughputKbps = getRecentThroughputKbps(last, now)

        // Where the last segment loaded of each track ends, past the position: not what's buffered, a segment loaded before a seek
        // ends wherever it did (negative behind it). The player's buffer is its own detail (see ErrorFixerController#onLongBuffering).
        failure.detail("videoLoadedAheadMs", if (last.videoLoadedToMs >= 0) last.videoLoadedToMs - positionMs else null)
            .detail("audioLoadedAheadMs", if (last.audioLoadedToMs >= 0) last.audioLoadedToMs - positionMs else null)
            .detail("videoLoadAgoMs", if (last.videoLoadedAt >= 0) now - last.videoLoadedAt else null)
            .detail("audioLoadAgoMs", if (last.audioLoadedAt >= 0) now - last.audioLoadedAt else null)
            .detail("recentThroughputKbps", if (throughputKbps >= 0) throughputKbps else null)
            .detail("videoBitrateKbps", if (last.videoBitrateKbps > 0) last.videoBitrateKbps else null)
            .detail("videoAverageBitrateKbps", if (last.videoAverageKbps > 0) last.videoAverageKbps else null)
        val recentVideoKbps = getRecentVideoKbps(last, now)
        failure.detail("recentVideoBitrateKbps", if (recentVideoKbps > 0) recentVideoKbps else null)
        // The loads it waits for: trickling in, or stopped (see LoadsInFlight)
        failure.detail("loadsInFlight", LoadsInFlight.describe())
        failure.detail("loadStopped", isLoadStopped())

        // Since each track's last load with media, the answers that brought none: the live head stands, and the "loaded ahead" above is
        // of the last media, not of a guess (see #onLoad)
        if (last.videoHeadWaits > 0) {
            failure.detail("videoHeadWaits", last.videoHeadWaits)
        }

        if (last.audioHeadWaits > 0) {
            failure.detail("audioHeadWaits", last.audioHeadWaits)
        }

        // A crawl ended lately: its rest was asked for again, and the stall came all the same
        val crawlCuts = describeCrawlCuts(now)

        if (crawlCuts != null) {
            failure.detail("crawlCuts", crawlCuts)
        }
    }

    /**
     * The responses ended for crawling in the last CRAWL_CUTS_TOLD_MS, oldest first, as {load, agoMs, kbps, provenKbps, server}: null for
     * none
     */
    private fun describeCrawlCuts(now: Long): JSONArray? {
        val result = JSONArray()

        try {
            for (cut in sCrawlCuts) {
                if (now - cut.atMs > CRAWL_CUTS_TOLD_MS) {
                    continue
                }

                val item = JSONObject()
                item.put("load", nullable(cut.load))
                item.put("agoMs", Math.max(0L, now - cut.atMs))
                item.put("kbps", cut.kbps)
                item.put("provenKbps", cut.provenKbps)
                item.put("server", if (cut.server > 0) cut.server else JSONObject.NULL)

                if (cut.sessionRenewal != null) {
                    item.put("sessionRenewal", cut.sessionRenewal)
                }

                result.put(item)
            }
        } catch (e: JSONException) {
            throw IllegalStateException(e)
        }

        return if (result.length() > 0) result else null
    }

    /**
     * Buffering, the loads have stopped: the load in flight has had no byte for STOPPED_LOAD_MS or more (one with none yet, since it was
     * made), or no load is in flight and none finished for NO_LOAD_MS or more. A connection that stopped answering, not one too slow for
     * the format: a lower quality stalls the same way, another connection may not (see ErrorFixerController#isConnectionTooSlow).
     * VDQAHNWA #1 (the audio's last load 43 s old, every opening timed out for the next 50 s), J987Q2G7 #2 and 6BX0H5B1 #7 (neither
     * track loaded for 18 s) were lowered for a dead link. With a load of each track in flight, either one that stopped is the one the
     * buffer waits for. The subtitles' aren't waited for.
     */
    @JvmStatic
    fun isLoadStopped(): Boolean {
        if (sBufferingSince < 0) {
            return false
        }

        val loads = LoadsInFlight.describe()
        var isInFlight = false

        if (loads != null) {
            for (i in 0 until loads.length()) {
                val load = loads.optJSONObject(i) ?: continue

                if (load.optString("load", "").startsWith("subtitle")) {
                    continue
                }

                isInFlight = true
                val noByteMs = if (load.isNull("byteAgoMs")) load.optLong("ms", 0) else load.optLong("byteAgoMs", 0)

                if (noByteMs >= STOPPED_LOAD_MS) {
                    return true
                }
            }
        }

        if (isInFlight) {
            return false
        }

        // While it buffers, of this source: a load finished before either isn't the one waited for
        val fromMs = Math.max(sLastLoadEndMs, Math.max(sBufferingSince, sPreparedMs))

        return sClock.now() - fromMs >= NO_LOAD_MS
    }

    /**
     * The segments of the format tried came faster than it plays, as far as the last 30 s tell: a stall then is the connection that
     * stops answering, not one too slow for the format (see ErrorFixerController#runLongBufferingAction). False when unknown.
     */
    @JvmStatic
    fun isFastEnough(): Boolean {
        val last = getLast() ?: return false
        val neededKbps = getNeededKbps(last)

        if (neededKbps <= 0) {
            return false
        }

        val throughputKbps = getRecentThroughputKbps(last, sClock.now())

        return throughputKbps >= neededKbps.toLong()
    }

    /**
     * The segments of the format tried came slower than it plays, as far as the last 30 s tell: a lower one may keep up (see
     * ErrorFixerController#onHealthFailure). False when unknown, e.g. no segment came in the last 30 s: a connection that stops
     * answering isn't one too slow for the format. False while the loads have stopped (see #isLoadStopped), for the same reason: what
     * came before they did doesn't tell.
     */
    @JvmStatic
    fun isTooSlow(): Boolean {
        if (isLoadStopped()) {
            return false
        }

        val last = getLast() ?: return false
        val neededKbps = getNeededKbps(last)

        if (neededKbps <= 0) {
            return false
        }

        val throughputKbps = getRecentThroughputKbps(last, sClock.now())

        return throughputKbps >= 0 && throughputKbps < neededKbps.toLong()
    }

    /**
     * The segments of the format tried came FAR_TOO_SLOW_RATIO times slower than it plays or more, as far as the last 30 s tell: a request
     * that seems to hang is more likely one that crawls (see ErrorFixerController#runLongBufferingAction). RK5CCPXB #1: a 4K60 start's
     * first video chunk was still loading at 15.4 s on 1.1 Mbps of a 26.5 Mbps format, reloaded as a stuck load, which loaded the same
     * way. False when unknown.
     */
    @JvmStatic
    fun isFarTooSlow(): Boolean {
        val last = getLast() ?: return false
        val neededKbps = getNeededKbps(last)

        if (neededKbps <= 0) {
            return false
        }

        val throughputKbps = getRecentThroughputKbps(last, sClock.now())

        return throughputKbps >= 0 && throughputKbps * FAR_TOO_SLOW_RATIO < neededKbps.toLong()
    }

    /**
     * The format tried stalls now: it had played, and its buffering isn't a seek's (see #onBuffering)
     */
    @JvmStatic
    fun isStalling(): Boolean {
        val last = getLast()

        return last != null && last.stallSince >= 0
    }

    /**
     * The format tried's segments came slower than it plays lately, as far as the last 30 s tell (a load in flight counts), after a
     * response of its video crawled and was cut (see CrawlCutDataSource) in the last CRAWL_CUTS_TOLD_MS, the responses before that one
     * having come LONG_PLAY_FAST_ENOUGH_RATIO times faster than the format plays or more: the line proved fast, and its loads crawl, a
     * connection's or a session's (see ErrorFixerController#applyStallStartCrawlReload, #isCrawlAfterFastPlay). Unlike
     * #isFastOverLongPlay, after any time played.
     * KQTV8EAX #1: 1m30s into a 17.0 Mbps 4K, cuts at 5.3 and 1.9 Mbps after responses at 36.4 Mbps; #2: 3m32s into a 26.4 Mbps 4K60,
     * cuts at 5.5 and 1.85 Mbps after 49-52 Mbps. False when unknown.
     */
    @JvmStatic
    fun isCrawlOnFastLine(): Boolean {
        val last = getLast() ?: return false
        val neededKbps = getNeededKbps(last)

        if (neededKbps <= 0) {
            return false
        }

        val now = sClock.now()
        val throughputKbps = getRecentThroughputKbps(last, now)

        if (throughputKbps < 0 || throughputKbps >= neededKbps.toLong()) {
            return false
        }

        for (cut in sCrawlCuts) {
            if (now - cut.atMs <= CRAWL_CUTS_TOLD_MS && LOAD_VIDEO_CHUNK == cut.load
                && cut.provenKbps.toFloat() >= neededKbps * LONG_PLAY_FAST_ENOUGH_RATIO) {
                return true
            }
        }

        return false
    }

    /**
     * The format tried has played LONG_PLAY_MS or more, and its segments came LONG_PLAY_FAST_RATIO times faster than it plays or more
     * over all of that: slower than it plays now (see #isTooSlow), the stream slowed, not the line (see
     * ErrorFixerController#onHealthFailure). AQ20EQG9 #1, QC3559PG #1-#2: 25.5 and 21 Mbps over 45 min and 2.5 h of a 4.3 Mbps
     * format, then 1.4 and 3.8 Mbps. False when unknown.
     */
    @JvmStatic
    fun isSlowedAfterLongPlay(): Boolean {
        val last = getLast() ?: return false
        val neededKbps = getNeededKbps(last)

        if (neededKbps <= 0 || last.loadMs <= 0 || getPlayedMs() < LONG_PLAY_MS) {
            return false
        }

        return last.loadedBytes * 8 / last.loadMs >= neededKbps.toLong() * LONG_PLAY_FAST_RATIO
    }

    /**
     * The format tried has played LONG_PLAY_MS or more, its segments coming LONG_PLAY_FAST_ENOUGH_RATIO times faster than its average
     * bitrate or more over all of that, at the playback's speed: a load that crawls now is one connection's, not the line's (see
     * ErrorFixerController#isCrawlAfterFastPlay). P7RH14PQ #1: 43.6 Mbps over 13m28s of an 18.6 Mbps 4K, then one load at 240 kbps,
     * lowered to 360p; the user put 4K back and it played at 17 Mbps. 8PPXEJY1 #2: 7.9 Mbps of a 1.8 Mbps 1080p, then one load of
     * 2.67 MB in 15.5 s, lowered to 360p, which loaded at 14.8 Mbps. Unlike #isSlowedAfterLongPlay, not against the recent segments'
     * bitrate, which a crawl's few segments make. A shorter play, of SHORT_PLAY_MS or more, on loads SHORT_PLAY_FAST_RATIO times faster,
     * the attempt's or the ones before a recent crawl cut (KQTV8EAX #1-#2). False when unknown.
     */
    @JvmStatic
    fun isFastOverLongPlay(): Boolean {
        val last = getLast()
        val playedMs = getPlayedMs()

        if (last == null || playedMs < SHORT_PLAY_MS) {
            return false
        }

        val averageKbps = if (last.videoAverageKbps > 0) last.videoAverageKbps else last.videoBitrateKbps
        val speed = PlaybackSpeed.get()
        val neededKbps = averageKbps * (if (speed > 0) speed else 1f)
        val attemptKbps = if (last.loadMs > 0) last.loadedBytes * 8 / last.loadMs else -1L

        if (averageKbps <= 0) {
            return false
        }

        if (playedMs >= LONG_PLAY_MS && attemptKbps.toFloat() >= neededKbps * LONG_PLAY_FAST_ENOUGH_RATIO) {
            return true
        }

        return Math.max(attemptKbps, getRecentProvenKbps(sClock.now())).toFloat() >= neededKbps * SHORT_PLAY_FAST_RATIO
    }

    /**
     * How fast the responses before the crawl cuts of the last CRAWL_CUTS_TOLD_MS came, the most of them: -1 for none
     */
    private fun getRecentProvenKbps(now: Long): Long {
        var result = -1L

        for (cut in sCrawlCuts) {
            if (now - cut.atMs <= CRAWL_CUTS_TOLD_MS && cut.provenKbps > result) {
                result = cut.provenKbps
            }
        }

        return result
    }

    /**
     * How many segments of a track brought media so far, of any video: one more since a moment means the player loaded media since
     * (see ErrorFixerController#applySabrProtocolErrorAction)
     */
    @JvmStatic
    fun getMediaLoads(): Long {
        return sMediaLoads
    }

    /**
     * The bitrate of a video the connection keeps up with, at the playback's speed, as far as the last 30 s of the format tried tell (see
     * ErrorFixerController#lowerVideoQualityToThroughput): -1 when unknown
     */
    @JvmStatic
    fun getKeptUpKbps(): Long {
        val last = getLast()
        val throughputKbps = if (last != null) getRecentThroughputKbps(last, sClock.now()) else -1L
        val speed = PlaybackSpeed.get()

        return if (throughputKbps > 0) Math.round(throughputKbps / (if (speed > 0) speed else 1f)).toLong() else -1L
    }

    /**
     * What the throughput is to keep up with to play the attempt's video: its average bitrate, or the stream's when not known; the
     * bitrate of its segments loaded lately when that's higher, the part being played needing more than the video does on average.
     * H6ZWKZTQ #1: a 4K60 format of 45.3 Mbps on average (198.8 Mbps the stream's, a high-bitrate one) stalled 4 times in 2 minutes
     * at 55.5 Mbps, with no fix: faster than its average, not than what it played then. -1 when none is known.
     * <p>
     * Times the playback's speed: the video is played that much faster than its bitrates are of. N52TDY3Z #4: VP9 1080p50 at ~1.6x stalled
     * on 4.8 Mbps against a 2.8 Mbps average, taken as fast enough, and reloaded twice instead of lowered (2 more stalls of 21.6 s).
     */
    private fun getNeededKbps(attempt: Attempt?): Int {
        if (attempt == null) {
            return -1
        }

        val neededKbps = if (attempt.videoAverageKbps > 0) attempt.videoAverageKbps else attempt.videoBitrateKbps
        val recentKbps = getRecentVideoKbps(attempt, sClock.now())
        val mediaKbps = if (recentKbps > neededKbps) recentKbps else neededKbps.toLong()

        return if (mediaKbps > 0) Math.round(mediaKbps * PlaybackSpeed.get()) else mediaKbps.toInt()
    }

    /**
     * Of the video segments that finished loading in the last RECENT_LOADS_MS, their bitrate: their bytes over the length of the video
     * they hold. -1 for less than MIN_RECENT_VIDEO_MS of it.
     */
    private fun getRecentVideoKbps(attempt: Attempt, now: Long): Long {
        var bytes = 0L
        var mediaMs = 0L

        for (load in attempt.recentVideoLoads) {
            if (now - load[0] <= RECENT_LOADS_MS) {
                bytes += load[1]
                mediaMs += load[2]
            }
        }

        return if (mediaMs >= MIN_RECENT_VIDEO_MS) bytes * 8 / mediaMs else -1L
    }

    /**
     * Of the segments that finished loading in the last RECENT_LOADS_MS, while they loaded, and of the loads in flight for
     * MIN_IN_FLIGHT_MS or more, since they were made (see LoadsInFlight): -1 for none. A load that crawls is the connection's speed
     * before it ends: Q3NEV0RP #2, a 4K30 at 28 Mbps stalled with a video chunk 41 s in flight at 0.75 Mbps and none finished lately,
     * so the speed wasn't known, and the reload loaded the same 4K the same way; KWF356ZZ #4-#6, chunks 20 s in at 1.5-2.7 Mbps of a
     * 17.7 Mbps 4K, were taken for a client that hangs. The subtitles' aren't counted.
     */
    private fun getRecentThroughputKbps(attempt: Attempt, now: Long): Long {
        var bytes = 0L
        var loadMs = 0L

        for (load in attempt.recentLoads) {
            if (now - load[0] <= RECENT_LOADS_MS) {
                bytes += load[1]
                loadMs += load[2]
            }
        }

        val inFlight = LoadsInFlight.describe()

        if (inFlight != null) {
            for (i in 0 until inFlight.length()) {
                val load = inFlight.optJSONObject(i) ?: continue
                val ms = load.optLong("ms", 0)
                val name = load.optString("load", "")

                // A segment's, not a manifest's nor the subtitles'
                if (ms < MIN_IN_FLIGHT_MS || !name.endsWith(Connections.LOAD_CHUNK)
                    || name.startsWith(Connections.TRACK_SUBTITLE)) {
                    continue
                }

                bytes += load.optLong("bytes", 0)
                loadMs += ms
            }
        }

        return if (loadMs > 0) bytes * 8 / loadMs else -1L
    }

    /**
     * Playing, or not anymore (paused, buffering, failed)
     */
    @JvmStatic
    fun onPlaying(isPlaying: Boolean) {
        val now = sClock.now()
        onStretch(isPlaying, now)
        // Not buffering either way (see #onBuffering)
        sBufferingSince = -1
        val last = getLast()

        if (last == null) {
            return
        }

        if (isPlaying) {
            last.isStallPaused = false

            if (last.stallSince >= 0) {
                endStall(last, now)
            }

            if (last.playingSince < 0) {
                last.playingSince = now
                // Its time played goes on
                sIsChangedSinceFailure = true
            }

            last.hasPlayed = true
        } else if (last.playingSince >= 0) {
            addPlayed(last, now - last.playingSince)
            last.playingSince = -1
            sIsChangedSinceFailure = true
        }
    }

    private fun onStretch(isPlaying: Boolean, now: Long) {
        if (sVideoId == null) {
            return
        }

        val isGoingOn = sStretchStart >= 0 && sStretchEnd < 0

        if (isPlaying && !isGoingOn) {
            sStoppedBeforeMs = if (sStretchEnd >= 0) now - sStretchEnd else -1
            sStretchStart = now
            sStretchEnd = -1
        } else if (!isPlaying && isGoingOn) {
            sStretchEnd = now
        }
    }

    /**
     * For a failure of the video: {"forMs": its last stretch of playing so far, "stoppedForMs": since it ended (null while it goes on),
     * "stoppedBeforeMs": how long it hadn't played before it (null when it's the first)}. A failure right after a long pause has a
     * short stretch and a long stop before it. Null when another video is playing, or it hasn't played.
     */
    @JvmStatic
    fun getPlaying(videoId: String?): JSONObject? {
        if (videoId == null || videoId != sVideoId || sStretchStart < 0) {
            return null
        }

        val now = sClock.now()
        val result = JSONObject()

        try {
            result.put("forMs", (if (sStretchEnd >= 0) sStretchEnd else now) - sStretchStart)
            result.put("stoppedForMs", if (sStretchEnd >= 0) now - sStretchEnd else JSONObject.NULL)
            result.put("stoppedBeforeMs", if (sStoppedBeforeMs >= 0) sStoppedBeforeMs else JSONObject.NULL)
        } catch (e: JSONException) {
            throw IllegalStateException(e)
        }

        return result
    }

    /**
     * Paused: a stall going on ends here, the wait after it is the pause's. One paused while it buffered was a stall till it played
     * again, a long one (see PlaybackHealth#LONG_STALL_MS) that the user made.
     */
    @JvmStatic
    fun onPaused() {
        onPlaying(false)
        val last = getLast()

        if (last == null) {
            return
        }

        // Ready: a stall paused in before is over
        last.isStallPaused = false

        if (last.stallSince >= 0) {
            endStall(last, sClock.now())
        }
    }

    /**
     * Paused while it buffered (playWhenReady went false, see ExoPlayerController#onPlayerStateChanged): a stall going on ends here, the
     * wait after it is the pause's, as one paused when ready (see #onPaused). ExoPlayer tells no pause in its buffering state to the
     * controllers (see ErrorFixerController#onLongBuffering): RFH1606Q #100's attempt read 3 stalls of 209 s against its failure's
     * 10.5 s, the third counted on through a pause for about 200 s. Played again while it still buffers, the stall goes on (see
     * #onBuffering).
     */
    @JvmStatic
    fun onPausedInBuffering() {
        onPlaying(false)
        val last = getLast()

        if (last != null && last.stallSince >= 0) {
            endStall(last, sClock.now())
            last.isStallPaused = true
        }
    }

    /**
     * Waiting for data: a stall once it has played, unless it's a seek's
     */
    @JvmStatic
    fun onBuffering() {
        val now = sClock.now()
        val bufferingSince = sBufferingSince
        onPlaying(false)
        // Since it began, if it goes on (e.g. told again)
        sBufferingSince = if (bufferingSince >= 0) bufferingSince else now
        val last = getLast()

        if (last == null) {
            return
        }

        // Played again in the stall it was paused in (see #onPausedInBuffering): the same one goes on
        if (last.isStallPaused && last.stallSince < 0) {
            last.isStallPaused = false
            last.stallSince = now
            sIsChangedSinceFailure = true
            return
        }

        if (!last.hasPlayed || last.stallSince >= 0 || (sLastSeekMs >= 0 && now - sLastSeekMs < SEEK_BUFFERING_MS)) {
            return
        }

        last.stalls++
        last.stallSince = now
        sIsChangedSinceFailure = true
    }

    @JvmStatic
    fun onSeek() {
        sLastSeekMs = sClock.now()
        val last = getLast()

        if (last == null) {
            return
        }

        // Its buffering, if any, isn't a stall, nor the one paused in before it
        last.isStallPaused = false

        if (last.stallSince >= 0) {
            endStall(last, sLastSeekMs)
        }
    }

    /**
     * Its stall ended now (it played, the user seeked, or it was left)
     */
    private fun endStall(attempt: Attempt, now: Long) {
        val stallMs = now - attempt.stallSince
        attempt.stallMs += stallMs
        attempt.longestStallMs = Math.max(attempt.longestStallMs, stallMs)

        if (!attempt.isStallFailed) {
            attempt.longestUnfailedStallMs = Math.max(attempt.longestUnfailedStallMs, stallMs)
        }

        attempt.isStallFailed = false
        attempt.stallSince = -1
    }

    /**
     * The stall going on got a failure of its own (the long buffering's, see ErrorFixerController#onLongBuffering): once it ends, it isn't
     * reported again as a long one (see #getLongestUnfailedStallMs). 0A4V80D1 #2: a 21.7 s stall, a stall failure at its 20 s, and a
     * "stalls" one 1.7 s later for the same stall, once it played again.
     */
    @JvmStatic
    fun onStallFailure() {
        val last = getLast()

        if (last != null && last.stallSince >= 0) {
            last.isStallFailed = true
        }
    }

    /**
     * The video rendered a frame of the one tried last
     */
    @JvmStatic
    fun onVideoRendered() {
        val last = getLast()

        if (last != null) {
            last.isVideoRendered = true
        }

        setStatus(true, STATUS_WORKED)
    }

    /**
     * Of the format tried now: another one, another ID (see PlaybackHealth)
     */
    @JvmStatic
    fun getAttemptId(): Long {
        return sAttemptId
    }

    /**
     * A frame of the format tried now was shown
     */
    @JvmStatic
    fun isVideoRendered(): Boolean {
        val last = getLast()

        return last != null && last.isVideoRendered
    }

    @JvmStatic
    fun getStalls(): Int {
        val last = getLast()

        return last?.stalls ?: 0
    }

    /**
     * Of the format tried, its longest stall that ended: one that's still going isn't over yet (see BufferingDetector)
     */
    @JvmStatic
    fun getLongestStallMs(): Long {
        val last = getLast()

        return last?.longestStallMs ?: 0L
    }

    /**
     * As getLongestStallMs, of the stalls that ended with no failure of their own (see #onStallFailure)
     */
    @JvmStatic
    fun getLongestUnfailedStallMs(): Long {
        val last = getLast()

        return last?.longestUnfailedStallMs ?: 0L
    }

    /**
     * Of the one tried last, up to now
     */
    @JvmStatic
    fun getStallMs(): Long {
        val last = getLast()

        return if (last != null) last.stallMs + (if (last.stallSince >= 0) sClock.now() - last.stallSince else 0L) else 0L
    }

    /**
     * Of the one tried last, up to now
     */
    @JvmStatic
    fun getPlayedMs(): Long {
        val last = getLast()

        return if (last != null) last.playedMs + (if (last.playingSince >= 0) sClock.now() - last.playingSince else 0L) else 0L
    }

    /**
     * The formats the player's stream is made of (e.g. the adaptive ones of SABR or DASH), null for none: their average bitrates, by
     * itag. A format's id in the stream is its itag (see SabrManifestBuilder, YouTubeMPDBuilder#createRepresentationId).
     */
    @JvmStatic
    fun onFormats(formats: List<MediaFormat?>?) {
        sAverageKbps.clear()

        if (formats == null) {
            return
        }

        for (format in formats) {
            if (format == null) {
                continue
            }

            val bytes = Helpers.parseLong(format.clen)
            val durationMs = format.approxDurationMs

            // Bytes per ms * 8 is kbit/s
            if (bytes > 0 && durationMs > 0) {
                sAverageKbps[format.iTag] = (bytes * 8 / durationMs).toInt()
            }
        }
    }

    /**
     * When the video's formats were made and when the load asked for them, on the wall clock, 0 for not known: made before they were asked
     * for, they were cached or prefetched (see #addRefusedPreviewDetails)
     */
    @JvmStatic
    fun onFormatsMade(createdMs: Long, askedMs: Long) {
        sFormatsCreatedMs = createdMs
        sFormatsAskedMs = askedMs
    }

    /**
     * A card's preview refused with HTTP 401 or 403: how old its formats were (formatsAgeMs), whether they were made before the load asked
     * for them (formatsReused: cached or prefetched), and each client's answer of their fetch. 3FE9JHPQ: every preview on TV_SAMSUNG's
     * DASH was refused, one video's formats then reused by the player were refused too (#8, #9), and nothing told why.
     */
    @JvmStatic
    fun addRefusedPreviewDetails(failure: PlayerFailure, videoId: String?) {
        if (sFormatsCreatedMs > 0) {
            failure.detail("formatsAgeMs", Math.max(0L, System.currentTimeMillis() - sFormatsCreatedMs))

            if (sFormatsAskedMs > 0) {
                failure.detail("formatsReused", sFormatsCreatedMs < sFormatsAskedMs)
            }
        }

        if (videoId != null) {
            failure.clientAttempts(ClientAttempts.get(videoId))
        }
    }

    /**
     * Where the formats of the video are from, and how they're played (see PlayerFailure#source)
     */
    @JvmStatic
    fun onSource(client: String?, protocol: String?) {
        sClient = client
        sProtocol = protocol
    }

    @JvmStatic
    fun getClient(): String? {
        return sClient
    }

    @JvmStatic
    fun getProtocol(): String? {
        return sProtocol
    }

    /**
     * The sound of the one tried last came back after it was reported silent (see PlaybackHealth#takeSoundBackMs): a silent intro
     * comes back in seconds, a silence that lasts till another format is tried doesn't. The silence was the video's: an audio marked
     * failed for it worked (MKEAJE1M #1: a card's preview silent for 16.7 s, its sound back at 24 s, read "opus 116k [failed]" and
     * counted an audio failure).
     *
     * @param playedMs how long it had played then
     */
    @JvmStatic
    fun onSoundBack(playedMs: Long) {
        val last = getLast()

        if (last == null || last.audio == null || last.soundBackMs >= 0) {
            return
        }

        last.soundBackMs = playedMs
        sIsChangedSinceFailure = true

        if (last.isAudioFailedSilent) {
            last.isAudioFailedSilent = false
            setStatus(false, STATUS_WORKED)
        }
    }

    /**
     * The audio's clock moved on while it played (it's the player's clock): its sound is output
     */
    @JvmStatic
    fun onAudioPlayed() {
        setStatus(false, STATUS_WORKED)
    }

    /**
     * An error of the stream of the one tried last
     */
    @JvmStatic
    fun onStreamFailed(isVideo: Boolean) {
        setStatus(isVideo, STATUS_FAILED)
        sIsLastFailed = true

        // Failed for another reason, its sound coming back doesn't take this back
        val last = getLast()

        if (!isVideo && last != null) {
            last.isAudioFailedSilent = false
        }
    }

    /**
     * The audio of the one tried last was silent for all it played (see PlaybackHealth#isSilentFromStart): failed as the stream's, unless
     * its sound comes back (see #onSoundBack), the video's silence then
     */
    @JvmStatic
    fun onAudioSilent() {
        val last = getLast()
        // Failed before for another reason (e.g. its segments): that stands, whatever its sound does
        val wasFailed = last != null && STATUS_FAILED == last.audioStatus
        onStreamFailed(false)

        if (last != null && last.audio != null && !wasFailed) {
            last.isAudioFailedSilent = true
        }
    }

    /**
     * Written now what end() would write, and the video goes on: the app goes to the background, where it may be killed
     *
     * @param isNow before it returns: the app is about to die (a crash)
     */
    @JvmStatic
    fun flush(context: Context, isNow: Boolean) {
        countSoFar(getLast())

        val videoId = sVideoId

        if (videoId != null && sHasFailed && isChangedSinceFailure()) {
            PlayerFailureLog.instance(context).recordFormats(videoId, sSessionStart, toJson(context), isNow)
            sIsChangedSinceFailure = false
        }
    }

    /**
     * Of the video playing, null when none is
     */
    @JvmStatic
    fun getVideoId(): String? {
        return sVideoId
    }

    /**
     * The video is left (another one, or the player is closed)
     */
    @JvmStatic
    fun end(context: Context) {
        val videoId = sVideoId

        if (videoId != null && sHasFailed && isChangedSinceFailure()) {
            PlayerFailureLog.instance(context).recordFormats(videoId, sSessionStart, toJson(context), false)
        }

        reset()
    }

    /**
     * Changed since the failure (see #sIsChangedSinceFailure), or it plays or stalls still: its time has gone on (see #toJson)
     */
    private fun isChangedSinceFailure(): Boolean {
        val last = getLast()

        return sIsChangedSinceFailure || (last != null && (last.playingSince >= 0 || last.stallSince >= 0))
    }

    /**
     * For a failure of the video: the formats asked for in the settings, the ones tried so far and the last one, with whether each
     * worked. Null when another video is playing.
     */
    @JvmStatic
    fun snapshot(context: Context, videoId: String?): JSONObject? {
        if (videoId == null || videoId != sVideoId) {
            return null
        }

        sHasFailed = true
        sIsChangedSinceFailure = false
        sIsLastFailed = true

        return toJson(context)
    }

    @VisibleForTesting
    @JvmStatic
    internal fun resetForTesting() {
        sContext = null // nothing counted
        reset()
        sLeftHosts.clear()
        onDecodersReleased()
        sPreparedMs = -1
    }

    private fun reset() {
        stopTimers(getLast())
        count(getLast())
        sOfferedVideo.clear()
        sOfferedAudio.clear()
        sLastSeekMs = -1
        sAttemptId++
        sVideoId = null
        sStretchStart = -1
        sStretchEnd = -1
        sStoppedBeforeMs = -1
        sClient = null
        sFormatsCreatedMs = 0
        sFormatsAskedMs = 0
        sProtocol = null
        sAttempts.clear()
        sLeftAttempt = null

        if (!sHosts.isEmpty()) {
            sLeftHosts.clear()
            sLeftHosts.addAll(sHosts)
        }

        sHosts.clear()
        sSourceHosts = ArrayList()
        sCrawlCuts.clear()
        sHasFailed = false
        sIsChangedSinceFailure = false
        sIsLastFailed = false
        sSelectedReason = null
        sBufferingSince = -1
        sLastLoadEndMs = -1
    }

    private fun setStatus(isVideo: Boolean, status: String) {
        val last = getLast()

        if (last == null || (if (isVideo) last.video else last.audio) == null) {
            return
        }

        val current = if (isVideo) last.videoStatus else last.audioStatus

        if (status == current) {
            return
        }

        if (isVideo) {
            last.videoStatus = status
        } else {
            last.audioStatus = status
        }

        sIsChangedSinceFailure = true
    }

    /**
     * A format tried is done with: how it played is counted (see PlayerFailureLog#countPlayback), what's left of it when it was
     * counted so far (see #countSoFar). Not one switched from right away.
     */
    private fun count(attempt: Attempt?) {
        if (attempt == null || sContext == null || attempt.isCounted) {
            return
        }

        if (countPlayed(attempt, attempt.playedMs)) {
            attempt.isCounted = true
        }
    }

    /**
     * The one playing, in the background, where the app may be killed: how it played up to now is counted, the rest when it's done
     * with (see #count). Before, a video left to the background and killed there was never counted (AWHPECZK: ZJMM3fSIykY).
     */
    private fun countSoFar(attempt: Attempt?) {
        if (attempt == null || sContext == null || attempt.isCounted) {
            return
        }

        countPlayed(attempt, attempt.playedMs + (if (attempt.playingSince >= 0) sClock.now() - attempt.playingSince else 0L))
    }

    /**
     * Not known yet (e.g. a retry that goes on with the play before, see onTracks): what was counted stands
     */
    private fun known(status: String, counted: String?): String? {
        return if (STATUS_UNKNOWN == status && counted != null) counted else status
    }

    /**
     * What it played since it was last counted, once it played long enough or failed: a play the first time, then the time added and
     * its statuses' change
     *
     * @return whether it's counted (now or before)
     */
    private fun countPlayed(attempt: Attempt, playedMs: Long): Boolean {
        val videoStatus = if (attempt.video != null) known(attempt.videoStatus, attempt.countedVideoStatus) else null
        var audioStatus = if (attempt.audio != null) known(attempt.audioStatus, attempt.countedAudioStatus) else null

        // A silence from its start: counted as such, not as the stream's failure (see #STATUS_SILENT)
        if (STATUS_FAILED == audioStatus && attempt.isAudioFailedSilent) {
            audioStatus = STATUS_SILENT
        }

        val isFirst = attempt.countedMs < 0
        val hasFailed = STATUS_FAILED == attempt.videoStatus || STATUS_FAILED == attempt.audioStatus

        if (isFirst && playedMs < COUNTED_PLAYED_MS && !hasFailed) {
            return false
        }

        val addedMs = playedMs - Math.max(attempt.countedMs, 0L)
        val videoWorked = PlayerFailureLog.`is`(videoStatus, STATUS_WORKED) - PlayerFailureLog.`is`(attempt.countedVideoStatus, STATUS_WORKED)
        val videoFailed = PlayerFailureLog.`is`(videoStatus, STATUS_FAILED) - PlayerFailureLog.`is`(attempt.countedVideoStatus, STATUS_FAILED)
        val audioWorked = PlayerFailureLog.`is`(audioStatus, STATUS_WORKED) - PlayerFailureLog.`is`(attempt.countedAudioStatus, STATUS_WORKED)
        val audioFailed = PlayerFailureLog.`is`(audioStatus, STATUS_FAILED) - PlayerFailureLog.`is`(attempt.countedAudioStatus, STATUS_FAILED)
        val audioSilent = PlayerFailureLog.`is`(audioStatus, STATUS_SILENT) - PlayerFailureLog.`is`(attempt.countedAudioStatus, STATUS_SILENT)
        attempt.countedMs = playedMs
        attempt.countedVideoStatus = videoStatus
        attempt.countedAudioStatus = audioStatus

        if (!isFirst && addedMs == 0L && videoWorked == 0 && videoFailed == 0 && audioWorked == 0 && audioFailed == 0
            && audioSilent == 0) {
            return true // nothing new
        }

        try {
            PlayerFailureLog.instance(sContext!!).countPlayback(getStatsVideo(attempt.video), getStatsAudio(attempt.audio),
                if (isFirst) 1 else 0, addedMs, videoWorked, videoFailed, audioWorked, audioFailed, audioSilent)
        } catch (e: RuntimeException) {
            // Not counted
        }

        return true
    }

    /**
     * E.g. "vp9 1080p30" of "1920x1080 vp09 30fps": the codec, the shorter side and the frame rate. "vp9 hdr 2160p60" of
     * "3840x2160 vp09 hdr 60fps".
     */
    @VisibleForTesting
    @JvmStatic
    internal fun getStatsVideo(video: String?): String? {
        if (video == null) {
            return null
        }

        val matcher = VIDEO.matcher(video)

        if (!matcher.matches()) {
            return video
        }

        val side = Math.min(Integer.parseInt(matcher.group(1)), Integer.parseInt(matcher.group(2)))
        val hdr = if (matcher.group(4) != null) " hdr" else ""
        val fps = matcher.group(5) ?: ""

        return getCodecFamily(matcher.group(3)) + hdr + " " + side + "p" + fps
    }

    /**
     * E.g. "opus" of "opus 160k"
     */
    @VisibleForTesting
    @JvmStatic
    internal fun getStatsAudio(audio: String?): String? {
        return if (audio != null) getCodecFamily(audio.split(" ")[0]) else null
    }

    private fun stopTimers(attempt: Attempt?) {
        if (attempt == null) {
            return
        }

        val now = sClock.now()

        if (attempt.playingSince >= 0) {
            addPlayed(attempt, now - attempt.playingSince)
            attempt.playingSince = -1
        }

        if (attempt.stallSince >= 0) {
            endStall(attempt, now)
        }
    }

    private fun addOffered(offered: MutableSet<String>, formats: List<FormatItem?>?, isVideo: Boolean) {
        if (formats == null) {
            return
        }

        for (format in formats) {
            val description = if (isVideo) PlayerFailure.describeVideo(format) else PlayerFailure.describeAudio(format)

            if (description != null && offered.size < MAX_OFFERED) {
                offered.add(description)
            }
        }
    }

    private fun getLast(): Attempt? {
        return if (sAttempts.isEmpty()) null else sAttempts[sAttempts.size - 1]
    }

    /**
     * {"requested": {…}, "attempted": [{…}, …], "final": {…}}
     */
    private fun toJson(context: Context): JSONObject {
        val playerData = PlayerData.instance(context)
        val requestedVideo = PlayerFailure.describeVideo(playerData.getFormat(FormatItem.TYPE_VIDEO))
        val requestedAudio = PlayerFailure.describeAudio(playerData.getFormat(FormatItem.TYPE_AUDIO))
        val result = JSONObject()

        try {
            // Not set (auto): whatever the player picks
            val requested = JSONObject()
            requested.put("video", requestedVideo ?: AUTO)
            requested.put("videoStatus", getRequestedStatus(requestedVideo, true))
            requested.put("audio", requestedAudio ?: AUTO)
            requested.put("audioStatus", getRequestedStatus(requestedAudio, false))
            result.put("requested", requested)

            val attempted = JSONArray()

            for (attempt in sAttempts) {
                attempted.put(toJson(attempt))
            }

            result.put("attempted", attempted)

            val last = getLast()
            result.put("final", if (last != null) toJson(last) else JSONObject.NULL)

            val offered = JSONObject()
            offered.put("video", JSONArray(sOfferedVideo))
            offered.put("audio", JSONArray(sOfferedAudio))
            result.put("offered", offered)
        } catch (e: JSONException) {
            throw IllegalStateException(e)
        }

        return result
    }

    private fun getBitrateKbps(item: FormatItem?): Int {
        val format = item?.track?.format
        val bitrate = format?.bitrate ?: -1

        return if (bitrate > 0) bitrate / 1000 else -1
    }

    /**
     * Of the format the stream was made from (see #onFormats): -1 when not known, e.g. an HLS one
     */
    private fun getAverageKbps(item: FormatItem?): Int {
        val id = item?.track?.format?.id

        return getFormatAverageKbps(id)
    }

    @Throws(JSONException::class)
    private fun toJson(attempt: Attempt): JSONObject {
        val result = JSONObject()
        val now = sClock.now()
        // Still going: up to now
        val playedMs = attempt.playedMs + (if (attempt.playingSince >= 0) now - attempt.playingSince else 0L)
        val stallMs = attempt.stallMs + (if (attempt.stallSince >= 0) now - attempt.stallSince else 0L)

        result.put("video", nullable(attempt.video))
        result.put("videoStatus", if (attempt.video != null) attempt.videoStatus else JSONObject.NULL)
        result.put("videoDecoder", nullable(attempt.videoDecoder))
        result.put("audio", nullable(attempt.audio))
        result.put("audioStatus", if (attempt.audio != null) attempt.audioStatus else JSONObject.NULL)
        result.put("audioDecoder", nullable(attempt.audioDecoder))
        result.put("droppedFrames", attempt.droppedFrames)
        result.put("playedMs", playedMs)
        result.put("speeds", attempt.speeds.toJson(if (attempt.playingSince >= 0) now - attempt.playingSince else 0L))

        if (attempt.soundBackMs >= 0) {
            result.put("soundBackMs", attempt.soundBackMs)
        }

        result.put("stalls", attempt.stalls)
        result.put("stallMs", stallMs)
        // Bits per millisecond are kilobits per second
        result.put("throughputKbps", if (attempt.loadMs > 0) attempt.loadedBytes * 8 / attempt.loadMs else JSONObject.NULL)
        result.put("videoBitrateKbps", if (attempt.videoBitrateKbps > 0) attempt.videoBitrateKbps else JSONObject.NULL)
        result.put("hosts", JSONArray(attempt.hosts))

        if (attempt.crawlCuts > 0) {
            result.put("crawlCuts", attempt.crawlCuts)
        }

        result.put("client", nullable(attempt.client))
        result.put("protocol", nullable(attempt.protocol))
        result.put("reason", attempt.reason)

        return result
    }

    /**
     * Of the first one tried like it (the same size, codec and frame rate; for audio, the codec). Not set: the first one tried.
     */
    private fun getRequestedStatus(requested: String?, isVideo: Boolean): String {
        for (attempt in sAttempts) {
            val tried = if (isVideo) attempt.video else attempt.audio

            if (tried != null && (requested == null || (if (isVideo) isSameVideo(requested, tried) else isSameAudio(requested, tried)))) {
                return if (isVideo) attempt.videoStatus else attempt.audioStatus
            }
        }

        return STATUS_NOT_ATTEMPTED
    }

    /**
     * The longer side (1920 of 1920x800 or 1080x1920 is 1080p), the codec, HDR or not, and the frame rate (when both have one)
     */
    @VisibleForTesting
    @JvmStatic
    internal fun isSameVideo(requested: String, tried: String): Boolean {
        val a = VIDEO.matcher(requested)
        val b = VIDEO.matcher(tried)

        if (!a.matches() || !b.matches()) {
            return requested == tried
        }

        val sideA = Math.max(Integer.parseInt(a.group(1)), Integer.parseInt(a.group(2)))
        val sideB = Math.max(Integer.parseInt(b.group(1)), Integer.parseInt(b.group(2)))
        val isSameHdr = (a.group(4) != null) == (b.group(4) != null)
        val isSameFps = a.group(5) == null || b.group(5) == null
            || Math.abs(Integer.parseInt(a.group(5)) - Integer.parseInt(b.group(5))) <= 1

        return sideA == sideB && getCodecFamily(a.group(3)) == getCodecFamily(b.group(3)) && isSameHdr && isSameFps
    }

    /**
     * The codec: "opus 160k" is opus
     */
    @VisibleForTesting
    @JvmStatic
    internal fun isSameAudio(requested: String, tried: String): Boolean {
        return getCodecFamily(requested.split(" ")[0]) == getCodecFamily(tried.split(" ")[0])
    }

    /**
     * vp09 and vp9 are vp9, avc1 and avc are avc…
     */
    private fun getCodecFamily(codec: String): String {
        val result = codec.lowercase(Locale.ROOT)

        return when (result) {
            "vp09" -> "vp9"

            "avc1", "avc3" -> "avc"

            "av01" -> "av1"

            "hev1", "hvc1" -> "hevc"

            else -> result
        }
    }

    private fun nullable(value: Any?): Any {
        return value ?: JSONObject.NULL
    }
}
