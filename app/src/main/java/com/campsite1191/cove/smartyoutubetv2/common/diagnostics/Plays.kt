package com.campsite1191.cove.smartyoutubetv2.common.diagnostics

import android.annotation.SuppressLint
import android.content.Context
import android.os.SystemClock

import androidx.annotation.VisibleForTesting

import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

import java.util.ArrayDeque
import java.util.HashSet
import java.util.LinkedHashMap

/**
 * How a video's play went on from its start (see VideoStarts): how long it played, each time it was paused and what asked for it, and
 * how it ended. Kept with its start (see VideoStartLog#addPlay), failure or not. A video "stopping at random" was a pause from the
 * media session about every 64.5 s, each played on by the user (QYZPW0FN: six in 13 minutes, known only because a failure that
 * followed had the player's last commands); with no failure, five plays that ended 10 to 381 s in recorded nothing of it (6EZTNXBF).
 * Used on the main thread.
 */
object Plays {
    /**
     * The video reached its end, and wasn't played again since (see #onEnded)
     */
    const val END_ENDED = "ended"

    /**
     * The player was closed
     */
    const val END_LEFT = "left"

    /**
     * Another video was loaded in the player
     */
    const val END_REPLACED = "replaced"

    /**
     * The video started again (a reload timed as a start of its own, or opened again): what went on is with that start
     */
    const val END_RESTARTED = "restarted"

    /**
     * The player's screen went behind another (the app sent to the background, a dialog over it, the screen it was opened from when
     * the player is kept), and it wasn't seen playing since: e.g. the app was closed there
     */
    const val END_BACKGROUND = "background"

    /**
     * A load of the video's metadata (YouTube's /next, which says what plays next, see SuggestionsController#loadSuggestions): the one
     * asked as the video loads
     */
    const val METADATA_START = "start"

    /**
     * Asked again after a failed load (see SuggestionsController#METADATA_RETRY_MS)
     */
    const val METADATA_RETRY = "retry"

    /**
     * Asked again by the end of the video, which waited for it (see VideoLoaderController#waitMetadataSync)
     */
    const val METADATA_END = "end"

    /**
     * Asked again by the Next button, which waited for it
     */
    const val METADATA_NEXT = "next"

    /**
     * Another load, e.g. of a video skipped (see VideoLoaderController#skipMembersVideo)
     */
    const val METADATA_OTHER = "other"
    const val METADATA_OK = "ok"
    const val METADATA_FAILED = "failed"

    /**
     * Dropped before it answered: another video, the player closed or its engine released, another load of it
     */
    const val METADATA_CANCELLED = "cancelled"

    /**
     * The next video was waited for (see #onNextWait): it opened once the metadata said what it is
     */
    const val NEXT_WAIT_OPENED = "opened"

    /**
     * The next video was waited for: the user was told it can't be loaded, the player stays at the video
     */
    const val NEXT_WAIT_GAVE_UP = "gave_up"

    /**
     * The next video was waited for: the metadata loaded, and nothing plays next (e.g. its suggestions hidden). The player stays at the
     * video.
     */
    const val NEXT_WAIT_NONE = "none"

    /**
     * The next video was waited for: the metadata never came (asked again till none was due), and the card after the video in the row it
     * was opened from opened instead (see VideoLoaderController#pollNextVideo)
     */
    const val NEXT_WAIT_ROW = "row"

    /**
     * A load of the video's comments (see CommentsController): the panel's first page
     */
    const val COMMENTS_OPEN = "open"

    /**
     * The next page, as the panel is scrolled down
     */
    const val COMMENTS_MORE = "more"

    /**
     * The first page of a comment's replies
     */
    const val COMMENTS_REPLIES = "replies"

    /**
     * Asked again after a failed load (see CommentsController#COMMENTS_RETRY_MS)
     */
    const val COMMENTS_RETRY = "retry"

    /**
     * It answered, with comments
     */
    const val COMMENTS_OK = "ok"

    /**
     * It answered, with no comment: the panel says there's nothing there. Why is the answer's (see CommentGroup#getEmptyReason).
     */
    const val COMMENTS_EMPTY = "empty"
    const val COMMENTS_FAILED = "failed"

    /**
     * Dropped before it answered: the panel closed, another page asked, the player's engine released
     */
    const val COMMENTS_CANCELLED = "cancelled"

    /**
     * The last ones are kept one by one: how many there were is in the count
     */
    internal const val MAX_METADATA_LOADS = 10

    /**
     * The last ones are kept one by one: how many there were is in the count
     */
    internal const val MAX_COMMENTS_LOADS = 10

    /**
     * The last ones are kept, the failures before the others: how many there were is in the count
     */
    internal const val MAX_NEXT_REQUESTS = 20

    /**
     * The last ones are kept one by one: how many there were is in the counts
     */
    internal const val MAX_PAUSES = 20

    /**
     * The last ones are kept one by one: how many there were is in the count
     */
    internal const val MAX_SEEKS = 10

    /**
     * The last ones are kept one by one: how many there were is in the count
     */
    internal const val MAX_REMAKES = 5

    /**
     * Why the player was let go before it was made again (see #onPlayerRemade): its screen stopped (the TV off or switched to another
     * input, the home screen), paused (Android 6 and older), or the engine restarted (a fix of the app's)
     */
    const val REMADE_SCREEN_STOPPED = "screen stopped"
    const val REMADE_SCREEN_PAUSED = "screen paused"
    const val REMADE_ENGINE_RESTART = "engine restart"

    @VisibleForTesting
    @JvmField
    internal var sClock: VideoStarts.Clock = VideoStarts.Clock { SystemClock.elapsedRealtime() }

    @VisibleForTesting
    @JvmField
    internal var sWallClock: VideoStarts.Clock = VideoStarts.Clock { System.currentTimeMillis() }

    @VisibleForTesting
    @JvmField
    internal var sWriter: Writer = Writer { startTs, play -> save(startTs, play) }

    /**
     * The application's (no activity kept), for the log of the starts
     */
    @SuppressLint("StaticFieldLeak")
    private var sContext: Context? = null

    /**
     * The one going on, null for none: no start played, or its play ended
     */
    private var sPlay: Play? = null

    /**
     * The player made again while its video was away (see #onPlayerRemade), the last MAX_REMAKES, and the video: kept with its play
     * once it's seen playing again, the one an engine restart's reload begins too, not when another video plays instead (the player
     * screen left with the home key, then another video opened)
     */
    private val sPendingRemakes = ArrayDeque<Remake>()
    private var sPendingRemakeVideoId: String? = null

    /**
     * The player's screen is behind another, or the app in the background (see #onViewPaused, #onViewResumed)
     */
    @Volatile
    private var sIsViewPaused = false

    /**
     * The loads of the metadata of a video before its play began: it's asked as the video loads, before its start is ready (see
     * #onStarted)
     */
    private var sPendingMetadata: Metadata? = null

    /**
     * Of how many videos at most the /next requests before their play began are kept (see sPendingNext)
     */
    private const val MAX_PENDING_NEXT_VIDEOS = 3

    /**
     * The /next requests of videos before their play began (a video's metadata's, asked as it loads), by video: kept for its play
     * (see #onStarted). Another video's (e.g. a card's channels) doesn't take its place.
     */
    private val sPendingNext = object : LinkedHashMap<String, NextLog>() {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, NextLog>): Boolean {
            return size > MAX_PENDING_NEXT_VIDEOS
        }
    }

    internal fun interface Writer {
        /**
         * @param startTs of the start it's the play of (see VideoStart#ts)
         */
        fun write(startTs: Long, play: JSONObject)
    }

    private class Pause(
        /**
         * Wall clock
         */
        val ts: Long,
        /**
         * In the clock's time
         */
        val timeMs: Long,
        val positionMs: Long,
        val source: String,
        val sender: String?
    ) {
        /**
         * -1 while it's paused
         */
        var resumedAfterMs = -1L
        var resumedBy: String? = null
    }

    private class Remake(
        /**
         * Wall clock
         */
        val ts: Long,
        val why: String,
        /**
         * How long it was without a player
         */
        val goneMs: Long,
        val positionMs: Long
    )

    private class Seek(
        /**
         * Wall clock
         */
        val ts: Long,
        /**
         * Where to
         */
        val positionMs: Long,
        val source: String,
        /**
         * The app's code that sent it (see VideoStarts#describeSeekCaller), null when not known
         */
        val caller: String?
    )

    private class MetadataLoad(
        /**
         * Wall clock
         */
        val ts: Long,
        /**
         * In the clock's time
         */
        val timeMs: Long,
        val trigger: String
    ) {
        /**
         * -1 while it goes on
         */
        var ms = -1L
        /**
         * One of the METADATA_ results, null while it goes on
         */
        var result: String? = null
        var error: String? = null
    }

    /**
     * The loads of a video's metadata (see #onMetadataAsked). The end of a video that never went on to the next one (the last frame up,
     * "Please wait while data is loading…", Next doing nothing) had none of it recorded: its one load had failed on a proxy, and was
     * never asked again (YFYMBQ6A, electriceel#157).
     */
    private class Metadata(val videoId: String) {
        var count = 0
        val loads = ArrayDeque<MetadataLoad>()

        fun going(): MetadataLoad? {
            val last = loads.peekLast()

            return if (last != null && last.result == null) last else null
        }
    }

    private class CommentsLoad(
        /**
         * Wall clock
         */
        val ts: Long,
        /**
         * In the clock's time
         */
        val timeMs: Long,
        val trigger: String
    ) {
        /**
         * -1 while it goes on
         */
        var ms = -1L
        /**
         * One of the COMMENTS_ results, null while it goes on
         */
        var result: String? = null
        /**
         * The comments it brought, -1 for none told
         */
        var count = -1
        /**
         * Of an empty answer, what it lacked (see CommentGroup#getEmptyReason)
         */
        var empty: String? = null
        var error: String? = null
    }

    /**
     * The loads of a video's comments (see #onCommentsAsked). The panel said "Oops! Nothing here" over "130 comments" while YouTube's
     * /next refused the app (NBFFQG45): nothing of it was recorded.
     */
    private class Comments {
        var count = 0
        val loads = ArrayDeque<CommentsLoad>()

        fun going(): CommentsLoad? {
            val last = loads.peekLast()

            return if (last != null && last.result == null) last else null
        }
    }

    /**
     * The /next requests of a video (see NextRequests)
     */
    private class NextLog(val videoId: String) {
        var count = 0
        val requests = ArrayDeque<NextRequests.Request>()

        /**
         * Over MAX_NEXT_REQUESTS, the oldest that didn't fail goes, or the oldest when all failed
         */
        fun add(request: NextRequests.Request) {
            count++
            requests.addLast(request)

            if (requests.size <= Plays.MAX_NEXT_REQUESTS) {
                return
            }

            val it = requests.iterator()
            while (it.hasNext()) {
                if (!it.next().isFailure) {
                    it.remove()
                    return
                }
            }

            requests.removeFirst()
        }
    }

    /**
     * The end of the video, or the Next button, waiting for the next video: the metadata that says what it is wasn't loaded
     */
    private class NextWait(
        /**
         * Wall clock
         */
        val ts: Long,
        /**
         * In the clock's time
         */
        val timeMs: Long,
        /**
         * METADATA_END or METADATA_NEXT
         */
        val by: String
    ) {
        /**
         * -1 while it goes on
         */
        var waitedMs = -1L
        /**
         * One of the NEXT_WAIT_ outcomes, null while it goes on, or when the play ended otherwise (left, another video opened)
         */
        var outcome: String? = null
    }

    private class Play(val videoId: String, val startTs: Long) {
        var playedMs = 0L
        /**
         * In the clock's time, -1 when it doesn't play
         */
        var playingSinceMs = -1L
        /**
         * How long it played at each speed (see PlaybackSpeed): 21 min of a 33 min video played to its end in 20 min 45 s, at 1.5x
         * (0HCC641V -LPIayq78Zw)
         */
        val speeds = SpeedTimes()
        /**
         * By what asked for them (see PlayerCommands#SOURCE_APP), in the order each first did
         */
        val pauseCounts = LinkedHashMap<String, Int>()
        val pauses = ArrayDeque<Pause>()
        /**
         * The last pause, till it's played on
         */
        var openPause: Pause? = null
        var seekCount = 0
        val seeks = ArrayDeque<Seek>()
        var remakeCount = 0
        val remakes = ArrayDeque<Remake>()
        /**
         * How it ended, or was last seen (see END_BACKGROUND), null while it goes on
         */
        var end: String? = null
        /**
         * Where it was last known to be, -1 for not known
         */
        var positionMs = -1L
        /**
         * When positionMs was told, in the clock's time (-1 for never): playing since, it went on from there (see #estimatePosition)
         */
        var positionAtMs = -1L
        var metadata: Metadata? = null
        var comments: Comments? = null
        var next: NextLog? = null
        /**
         * The last one, null for none
         */
        var nextWait: NextWait? = null
        var nextWaitCount = 0
    }

    /**
     * For the log of the starts
     */
    @JvmStatic
    fun init(context: Context?) {
        if (context != null) {
            sContext = context.applicationContext
        }
    }

    /**
     * A start got ready (see VideoStarts#finish): its play begins. One going on ends there.
     *
     * @param startTs the start's time (see VideoStart#ts): what its play is kept by
     * @param isPlaying it plays, not ready and paused (see VideoStart#OUTCOME_PAUSED)
     */
    @JvmStatic
    fun onStarted(videoId: String, startTs: Long, isPlaying: Boolean) {
        val before = sPlay

        if (before != null) {
            end(if (before.videoId == videoId) END_RESTARTED else END_REPLACED, -1)
        }

        val play = Play(videoId, startTs)
        play.playingSinceMs = if (isPlaying) sClock.now() else -1L
        val pending = sPendingMetadata

        if (pending != null && pending.videoId == videoId) {
            play.metadata = pending
        }

        play.next = sPendingNext[videoId]
        sPendingMetadata = null
        sPendingNext.clear()
        sPlay = play
    }

    /**
     * A load of the video's comments begins (see CommentsController). Kept with the video's play: one opened elsewhere (a card's menu)
     * isn't.
     *
     * @param trigger one of the COMMENTS_ triggers
     */
    @JvmStatic
    fun onCommentsAsked(videoId: String?, trigger: String) {
        val play = sPlay ?: return

        if (videoId == null || play.videoId != videoId) {
            return
        }

        val comments = play.comments ?: Comments().also { play.comments = it }

        val going = comments.going()

        // Another load takes its place (see CommentsController#loadComments)
        if (going != null) {
            finish(going, COMMENTS_CANCELLED, -1, null, null)
        }

        comments.count++
        comments.loads.addLast(CommentsLoad(sWallClock.now(), sClock.now(), trigger))

        if (comments.loads.size > MAX_COMMENTS_LOADS) {
            comments.loads.removeFirst()
        }
    }

    /**
     * A load of the video's comments answered, failed or was dropped. A failure is written at once.
     *
     * @param result one of the COMMENTS_ results
     * @param count the comments it brought, -1 for none
     * @param empty of an empty answer, what it lacked, null for not known
     * @param error why it failed, null for none
     */
    @JvmStatic
    fun onCommentsDone(videoId: String?, result: String, count: Int, empty: String?, error: String?) {
        val play = sPlay ?: return
        val comments = play.comments
        val going = if (videoId != null && play.videoId == videoId && comments != null) comments.going() else null

        if (going == null) {
            return
        }

        finish(going, result, count, empty, error)

        if (COMMENTS_FAILED == result) {
            write(play)
        }
    }

    private fun finish(load: CommentsLoad, result: String, count: Int, empty: String?, error: String?) {
        load.ms = Math.max(0L, sClock.now() - load.timeMs)
        load.result = result
        load.count = count
        load.empty = empty
        load.error = Scrubber.scrub(error)
    }

    /**
     * A /next request ended (see NextRequests): kept with the play of its video, or of the one playing for a continuation's (comments,
     * suggestions). Of a video before its play began, kept for its play (see #onStarted). A failure is written at once.
     */
    @JvmStatic
    fun onNextRequest(request: NextRequests.Request) {
        var play: Play? = sPlay
        val log: NextLog

        if (play != null && (request.videoId == null || play.videoId == request.videoId)) {
            var next = play.next

            if (next == null) {
                next = NextLog(play.videoId)
                play.next = next
            }

            log = next
        } else if (request.videoId != null) {
            var pending = sPendingNext[request.videoId]

            if (pending == null) {
                pending = NextLog(request.videoId)
                sPendingNext[request.videoId] = pending
            }

            log = pending
            play = null
        } else {
            return
        }

        log.add(request)

        if (play != null && request.isFailure) {
            write(play)
        }
    }

    /**
     * A load of the video's metadata begins (see SuggestionsController#loadSuggestions). Before its play began (it's asked as the video
     * loads), it's kept for the play (see #onStarted).
     *
     * @param trigger one of the METADATA_ triggers
     */
    @JvmStatic
    fun onMetadataAsked(videoId: String?, trigger: String) {
        if (videoId == null) {
            return
        }

        val metadata = getMetadata(videoId, true)!!
        val going = metadata.going()

        // Another load of it takes its place (see SuggestionsController#loadMetadata)
        if (going != null) {
            finish(going, METADATA_CANCELLED, null)
        }

        metadata.count++
        metadata.loads.addLast(MetadataLoad(sWallClock.now(), sClock.now(), trigger))

        if (metadata.loads.size > MAX_METADATA_LOADS) {
            metadata.loads.removeFirst()
        }
    }

    /**
     * A load of the video's metadata answered, failed or was dropped. A failure is written at once: the app may be closed at the end of
     * the video that waits for it.
     *
     * @param result one of the METADATA_ results
     * @param error why it failed, null for none
     */
    @JvmStatic
    fun onMetadataDone(videoId: String?, result: String, error: String?) {
        val metadata = if (videoId != null) getMetadata(videoId, false) else null
        val going = metadata?.going()

        if (going == null) {
            return
        }

        finish(going, result, error)
        val play = sPlay

        if (play != null && play.metadata === metadata && (METADATA_FAILED == result || isWaiting(play))) {
            write(play)
        }
    }

    /**
     * The end of the video (METADATA_END) or the Next button (METADATA_NEXT) waits for the next video: its metadata, which says what it
     * is, wasn't loaded (see VideoLoaderController#waitMetadataSync). Written at once.
     */
    @JvmStatic
    fun onNextWait(by: String) {
        val play = sPlay ?: return

        play.nextWait = NextWait(sWallClock.now(), sClock.now(), by)
        play.nextWaitCount++
        write(play)
    }

    /**
     * The wait for the next video (see #onNextWait) ended: one of the NEXT_WAIT_ outcomes. Written at once.
     */
    @JvmStatic
    fun onNextWaitEnd(outcome: String) {
        val play = sPlay ?: return

        if (!isWaiting(play)) {
            return
        }

        val wait = play.nextWait!!
        wait.waitedMs = Math.max(0L, sClock.now() - wait.timeMs)
        wait.outcome = outcome
        write(play)
    }

    private fun isWaiting(play: Play): Boolean {
        val wait = play.nextWait
        return wait != null && wait.outcome == null && wait.waitedMs < 0
    }

    /**
     * Of the play of the video, or the one kept for its play (see #onStarted)
     *
     * @param create a new one is kept when there's none
     */
    private fun getMetadata(videoId: String, create: Boolean): Metadata? {
        val play = sPlay

        if (play != null && play.videoId == videoId) {
            if (play.metadata == null && create) {
                play.metadata = Metadata(videoId)
            }

            return play.metadata
        }

        var pending = sPendingMetadata

        if ((pending == null || pending.videoId != videoId) && create) {
            pending = Metadata(videoId)
            sPendingMetadata = pending
        }

        return if (pending != null && pending.videoId == videoId) pending else null
    }

    private fun finish(load: MetadataLoad, result: String, error: String?) {
        load.ms = Math.max(0L, sClock.now() - load.timeMs)
        load.result = result
        load.error = Scrubber.scrub(error)
    }

    /**
     * Playing, or not anymore (paused, buffering, the engine released)
     *
     * @param positionMs where it is, -1 when not known
     */
    @JvmStatic
    fun onPlaying(isPlaying: Boolean, positionMs: Long) {
        val play = sPlay ?: return

        setPosition(play, positionMs)

        if (isPlaying) {
            if (play.playingSinceMs < 0) {
                play.playingSinceMs = sClock.now()
            }

            keepPendingRemakes(play)

            // Seen playing: it didn't end at its video's end (played again), nor where its screen went behind another
            play.end = null
        } else {
            stop(play)
        }
    }

    /**
     * The player was told to play or pause (see PlayerCommands#onPlayWhenReady). A pause the app didn't ask for (its UI, the remote's
     * keys it handles) is written at once: the app may be closed before the play ends.
     */
    @JvmStatic
    fun onCommand(playWhenReady: Boolean, source: String, sender: String?, positionMs: Long) {
        val play = sPlay ?: return

        val nowMs = sClock.now()
        setPosition(play, positionMs)

        if (playWhenReady) {
            val paused = play.openPause

            if (paused != null) {
                paused.resumedAfterMs = nowMs - paused.timeMs
                paused.resumedBy = source
                play.openPause = null
            }

            return
        }

        val pause = Pause(sWallClock.now(), nowMs, positionMs, source, sender)
        play.pauses.addLast(pause)

        if (play.pauses.size > MAX_PAUSES) {
            play.pauses.removeFirst()
        }

        val count = play.pauseCounts[source]
        play.pauseCounts[source] = if (count != null) count + 1 else 1
        play.openPause = pause

        if (source != PlayerCommands.SOURCE_APP) {
            write(play)
        }
    }

    /**
     * The player's speed changes (see PlaybackSpeed#onChanged): the time played till now was at the speed before
     */
    @JvmStatic
    internal fun onSpeedChanged() {
        val play = sPlay

        if (play != null && play.playingSinceMs >= 0) {
            val nowMs = sClock.now()
            // Where it got to at the speed before (see #estimatePosition)
            setPosition(play, estimatePosition(play))
            addPlayed(play, nowMs - play.playingSinceMs)
            play.playingSinceMs = nowMs
        }
    }

    /**
     * The player was told to go to a position (see PlayerCommands#onSeek): kept with the play, written with it. A resume from 0:07 was
     * left at 0:00.711 after 858 ms played, the position the player itself gave, and nothing said what had sent it back (XF9KYTK1
     * 0zujjiTyeiA): a start's seeks are recorded only till its first frame.
     *
     * @param positionMs where to
     */
    @JvmStatic
    fun onSeek(source: String, positionMs: Long) {
        val play = sPlay ?: return

        play.seekCount++
        play.seeks.addLast(Seek(sWallClock.now(), positionMs, source,
            VideoStarts.describeSeekCaller(Thread.currentThread().stackTrace)))
        // It plays on from there (see #estimatePosition)
        setPosition(play, positionMs)

        if (play.seeks.size > MAX_SEEKS) {
            play.seeks.removeFirst()
        }
    }

    /**
     * The player was made again while the video plays: why it was let go (one of the REMADE_ constants) and how long it was gone, kept
     * with its video's play once it's seen playing again (see #keepPendingRemakes). QNXHB8CA: made again three times in a play, each followed by a seek to where it was, and nothing said why (the TV
     * going off and on, as the dead AudioTrack after it suggested).
     */
    @JvmStatic
    fun onPlayerRemade(why: String, goneMs: Long) {
        val play = sPlay ?: return

        if (play.videoId != sPendingRemakeVideoId) {
            sPendingRemakes.clear()
            sPendingRemakeVideoId = play.videoId
        }

        sPendingRemakes.addLast(Remake(sWallClock.now(), why, Math.max(0L, goneMs), estimatePosition(play)))

        if (sPendingRemakes.size > MAX_REMAKES) {
            sPendingRemakes.removeFirst()
        }
    }

    /**
     * The play is seen playing: the players made again for its video meanwhile are its (see #onPlayerRemade). QNXHB8CA-like on the
     * emulator: the home key, then the player's return dropped frames and its engine restart's reload began a play of its own.
     */
    private fun keepPendingRemakes(play: Play) {
        if (sPendingRemakes.isEmpty()) {
            return
        }

        val isOfVideo = play.videoId == sPendingRemakeVideoId

        for (remake in sPendingRemakes) {
            if (!isOfVideo) {
                break
            }

            play.remakeCount++
            play.remakes.addLast(remake)

            if (play.remakes.size > MAX_REMAKES) {
                play.remakes.removeFirst()
            }
        }

        sPendingRemakes.clear()
        sPendingRemakeVideoId = null
    }

    /**
     * Another video is loaded in the player: the play of the one before ended. The same one again (a reload) goes on.
     */
    @JvmStatic
    fun onNewVideo(videoId: String?) {
        val play = sPlay

        if (play != null && play.videoId != videoId) {
            end(END_REPLACED, -1)
        }
    }

    /**
     * The video reached its end: written as it is. Played again from there (repeated, see VideoLoaderController#applyPlaybackModeInt,
     * or gone back in), it goes on: a repeat is a seek to its start, no start of its own, and the pauses of its next passes had no
     * play to be kept with.
     */
    @JvmStatic
    fun onEnded(positionMs: Long) {
        val play = sPlay ?: return

        stop(play)
        setPosition(play, positionMs)
        play.end = END_ENDED
        write(play)
    }

    /**
     * The player was closed
     */
    @JvmStatic
    fun onFinish(positionMs: Long) {
        end(END_LEFT, positionMs)
    }

    /**
     * The player's screen is in front: not behind another screen, nor the app in the background (see #onViewPaused)
     */
    @JvmStatic
    fun isViewInFront(): Boolean {
        return !sIsViewPaused
    }

    /**
     * The player's screen went behind another: written as it is, the app may be closed there. It goes on when it's seen again.
     */
    @JvmStatic
    fun onViewPaused(positionMs: Long) {
        sIsViewPaused = true
        val play = sPlay ?: return

        setPosition(play, positionMs)

        // One that reached its end ended there
        if (play.end == null) {
            play.end = END_BACKGROUND
        }

        write(play)
    }

    /**
     * The player's screen is back in front: its play goes on. Written, what's kept said it ended behind another screen: closed there
     * later with nothing more written (e.g. a crash), it would have ended where a dialog was opened over it.
     */
    @JvmStatic
    fun onViewResumed() {
        sIsViewPaused = false
        val play = sPlay

        if (play != null && END_BACKGROUND == play.end) {
            play.end = null
            write(play)
        }
    }

    /**
     * @param how one of the END_ constants. One that reached its end, or whose screen went behind another, and wasn't seen playing
     *            since ended there, however it's cleared away later (e.g. the next video loaded, the player closed in the background).
     */
    private fun end(how: String, positionMs: Long) {
        val play = sPlay ?: return

        // Where it got to: the player's own may be gone. Replaced by another video, no position is told, and the one last told was where
        // it began to play (1HCGPPJ3 bK4X5LbWhLk "played 22m25s, replaced at 8:17.0", begun at 8:16.95; M9VD87Y0 V3ofDOWSdhU "played
        // 16m16s at 1.5x, replaced at 0:23.9"). Closed, a released player tells 0 (BPK85E69 4eSV_0p7zq4: "left at 0:00.0" after a pause
        // at 5:05.5).
        val knownMs = estimatePosition(play)
        val isReleased = positionMs == 0L && knownMs > 0
        sPlay = null
        stop(play)
        setPosition(play, if (positionMs < 0 || isReleased) knownMs else positionMs)

        if (play.end == null) {
            play.end = how
        }

        // Still waiting for the next video when it ended: e.g. the user opened another one (no outcome)
        if (isWaiting(play)) {
            val wait = play.nextWait!!
            wait.waitedMs = Math.max(0L, sClock.now() - wait.timeMs)
        }

        write(play)
    }

    private fun stop(play: Play) {
        if (play.playingSinceMs >= 0) {
            // Where it got to, for a stop told with no position (see #estimatePosition)
            setPosition(play, estimatePosition(play))
            addPlayed(play, sClock.now() - play.playingSinceMs)
            play.playingSinceMs = -1L
        }
    }

    /**
     * Played this long at the speed it plays at now (see #onSpeedChanged)
     */
    private fun addPlayed(play: Play, playedMs: Long) {
        val addedMs = Math.max(0L, playedMs)
        play.playedMs += addedMs
        play.speeds.add(PlaybackSpeed.get(), addedMs)
    }

    private fun setPosition(play: Play, positionMs: Long) {
        if (positionMs >= 0) {
            play.positionMs = positionMs
            play.positionAtMs = sClock.now()
        }
    }

    /**
     * Where it is now: the position last told, and played on from it at the speed while it plays (told again at every play, pause,
     * buffering, seek and speed change). -1 when none was told.
     */
    private fun estimatePosition(play: Play): Long {
        if (play.positionMs < 0) {
            return -1L
        }

        if (play.playingSinceMs < 0 || play.positionAtMs < 0) {
            return play.positionMs
        }

        val playedMs = Math.max(0L, sClock.now() - Math.max(play.positionAtMs, play.playingSinceMs))

        return play.positionMs + Math.round(playedMs * PlaybackSpeed.get())
    }

    private fun write(play: Play) {
        try {
            sWriter.write(play.startTs, toJson(play))
        } catch (e: RuntimeException) {
            // The start is kept without it
            android.util.Log.e(VideoStarts.LOG_TAG, "Can't write the play: " + e.message)
        }
    }

    /**
     * {"playedMs", "speeds": [{"speed", "playedMs"}], "end", "endPositionMs", "pauseCounts": {source: count}, "pauses": [{"ts",
     * "positionMs", "source", "sender", "resumedAfterMs", "resumedBy"}], "seekCount", "seeks": [{"ts", "positionMs", "source",
     * "caller"}], "remakeCount", "remakes": [{"ts", "why", "goneMs", "positionMs"}], "metadata": {see #toJson(Metadata)}, "comments": {see #toJson(Comments)}, "nextRequests": {see
     * #toJson(NextLog)}, "nextWait": {"ts", "by", "waitedMs", "outcome", "count"}}: as it is now, its time played up to now
     */
    private fun toJson(play: Play): JSONObject {
        val result = JSONObject()

        try {
            val goingOnMs = if (play.playingSinceMs >= 0) Math.max(0L, sClock.now() - play.playingSinceMs) else 0L
            result.put("playedMs", play.playedMs + goingOnMs)
            result.put("speeds", play.speeds.toJson(goingOnMs))

            val end = play.end
            if (end != null) {
                result.put("end", end)
            }

            if (play.positionMs >= 0) {
                result.put("endPositionMs", play.positionMs)
            }

            if (play.pauseCounts.isNotEmpty()) {
                val counts = JSONObject()

                for ((source, count) in play.pauseCounts) {
                    counts.put(source, count)
                }

                result.put("pauseCounts", counts)
                val pauses = JSONArray()

                for (pause in play.pauses) {
                    val item = JSONObject()
                    item.put("ts", pause.ts)

                    if (pause.positionMs >= 0) {
                        item.put("positionMs", pause.positionMs)
                    }

                    item.put("source", pause.source)

                    val sender = pause.sender
                    if (sender != null) {
                        item.put("sender", sender)
                    }

                    if (pause.resumedAfterMs >= 0) {
                        item.put("resumedAfterMs", pause.resumedAfterMs)
                        item.put("resumedBy", pause.resumedBy)
                    }

                    pauses.put(item)
                }

                result.put("pauses", pauses)
            }

            if (play.seekCount > 0) {
                result.put("seekCount", play.seekCount)
                val seeks = JSONArray()

                for (seek in play.seeks) {
                    val item = JSONObject()
                    item.put("ts", seek.ts)
                    item.put("positionMs", seek.positionMs)
                    item.put("source", seek.source)

                    val caller = seek.caller
                    if (caller != null) {
                        item.put("caller", caller)
                    }

                    seeks.put(item)
                }

                result.put("seeks", seeks)
            }

            if (play.remakeCount > 0) {
                result.put("remakeCount", play.remakeCount)
                val remakes = JSONArray()

                for (remake in play.remakes) {
                    val item = JSONObject()
                    item.put("ts", remake.ts)
                    item.put("why", remake.why)
                    item.put("goneMs", remake.goneMs)

                    if (remake.positionMs >= 0) {
                        item.put("positionMs", remake.positionMs)
                    }

                    remakes.put(item)
                }

                result.put("remakes", remakes)
            }

            val metadata = play.metadata
            if (metadata != null && metadata.count > 0) {
                result.put("metadata", toJson(metadata))
            }

            val comments = play.comments
            if (comments != null && comments.count > 0) {
                result.put("comments", toJson(comments))
            }

            val next = play.next
            if (next != null && next.count > 0) {
                result.put("nextRequests", toJson(next))
            }

            val wait = play.nextWait
            if (wait != null) {
                val item = JSONObject()
                item.put("ts", wait.ts)
                item.put("by", wait.by)
                item.put("waitedMs", if (wait.waitedMs >= 0) wait.waitedMs else Math.max(0L, sClock.now() - wait.timeMs))

                val outcome = wait.outcome
                if (outcome != null) {
                    item.put("outcome", outcome)
                }

                item.put("count", play.nextWaitCount)
                result.put("nextWait", item)
            }
        } catch (e: JSONException) {
            throw IllegalStateException(e)
        }

        return result
    }

    /**
     * {"loadCount", "loads": [{"ts", "trigger", "ms", "result", "error"}]}: a load going on has no ms or result
     */
    @Throws(JSONException::class)
    private fun toJson(metadata: Metadata): JSONObject {
        val result = JSONObject()
        result.put("loadCount", metadata.count)
        val loads = JSONArray()

        for (load in metadata.loads) {
            val item = JSONObject()
            item.put("ts", load.ts)
            item.put("trigger", load.trigger)

            val loadResult = load.result
            if (loadResult != null) {
                item.put("ms", load.ms)
                item.put("result", loadResult)
            }

            val error = load.error
            if (error != null) {
                item.put("error", error)
            }

            loads.put(item)
        }

        result.put("loads", loads)

        return result
    }

    /**
     * {"loadCount", "loads": [{"ts", "trigger", "ms", "result", "count", "empty", "error"}]}: a load going on has no ms or result
     */
    @Throws(JSONException::class)
    private fun toJson(comments: Comments): JSONObject {
        val result = JSONObject()
        result.put("loadCount", comments.count)
        val loads = JSONArray()

        for (load in comments.loads) {
            val item = JSONObject()
            item.put("ts", load.ts)
            item.put("trigger", load.trigger)

            val loadResult = load.result
            if (loadResult != null) {
                item.put("ms", load.ms)
                item.put("result", loadResult)
            }

            if (load.count >= 0) {
                item.put("count", load.count)
            }

            val empty = load.empty
            if (empty != null) {
                item.put("empty", empty)
            }

            val error = load.error
            if (error != null) {
                item.put("error", error)
            }

            loads.put(item)
        }

        result.put("loads", loads)

        return result
    }

    /**
     * {"count", "requests": [see NextRequests#toJson]}. A body is whole the first time its start comes, its start only after that:
     * YA5NJ51X's play got the same refusal page up to 5 times, and 100 plays of 20 such would be 6 MB.
     */
    @Throws(JSONException::class)
    private fun toJson(log: NextLog): JSONObject {
        val result = JSONObject()
        result.put("count", log.count)
        val requests = JSONArray()
        val bodyStarts = HashSet<String>()

        for (request in log.requests) {
            val body = request.body
            requests.put(NextRequests.toJson(request, body != null && bodyStarts.add(NextRequests.shortBody(body))))
        }

        result.put("requests", requests)

        return result
    }

    private fun save(startTs: Long, play: JSONObject) {
        val context = sContext
        if (context != null) {
            VideoStartLog.instance(context).addPlay(startTs, play)
        }
    }

    @VisibleForTesting
    @JvmStatic
    fun resetForTesting() {
        sPlay = null
        sPendingRemakes.clear()
        sPendingRemakeVideoId = null
        sPendingMetadata = null
        sPendingNext.clear()
        sClock = VideoStarts.Clock { SystemClock.elapsedRealtime() }
        sWallClock = VideoStarts.Clock { System.currentTimeMillis() }
        sWriter = Writer { startTs, play -> save(startTs, play) }
    }
}
