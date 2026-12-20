package com.campsite1191.cove.smartyoutubetv2.common.diagnostics

import android.os.Handler
import android.os.HandlerThread
import android.os.Looper
import android.os.SystemClock
import android.util.Printer
import android.view.FrameMetrics
import android.view.Window

import androidx.annotation.Nullable
import androidx.annotation.VisibleForTesting

import java.lang.ref.WeakReference
import java.util.ArrayDeque
import java.util.Locale

/**
 * What held the main thread longest while a source started: the message the main looper dispatched (its handler and callback) and how
 * long it ran. GBA6VF5G #1 and 8NVP9A7A #1: a start's first health sample ran 1.6 s late, 32-42 frames were dropped catching up, and
 * what ran on the main thread then wasn't known. Told with the failures of the playback's health while it's watched (see
 * #addDetails).
 *
 *
 * Watched through the main looper's message logging, from a source's prepare, a seek or a speed change for WATCH_MS (see #onPrepare), then
 * not: the looper builds a line for each message it dispatches while a printer is set. Meanwhile the frames of the window on top are
 * timed (see FrameMetrics), so a hold by a Choreographer frame says what the frame did (see #addDetails). Used on the main thread.
 */
class MainThreadHolds private constructor() {
    @VisibleForTesting
    internal fun interface Clock {
        fun now(): Long
    }

    /**
     * What the screen shows, e.g. "overlay,suggestions" (see ErrorFixerController#describeUi): told with a hold, the drops of the
     * Allwinner box came with a 0.4-1.0 s Choreographer frame each time (FBHSKBXY #1, #12, #13; S1AVSRBN's 18), and what it drew wasn't
     * known. On the main thread.
     */
    fun interface UiDescriber {
        @Nullable
        fun describeUi(): String?
    }

    companion object {
        /**
         * From a source's prepare, its start and first seconds played
         */
        @VisibleForTesting
        internal const val WATCH_MS = 20_000L

        /**
         * Shorter, a message isn't told: the frame drops of a hold start about there
         */
        @VisibleForTesting
        internal const val MIN_HOLD_MS = 250L
        private const val DISPATCHING = ">>>>> Dispatching to "
        private const val FINISHED = "<<<<< Finished to "

        @JvmField
        @VisibleForTesting
        internal var sClock: Clock = Clock { SystemClock.elapsedRealtime() }
        private val sPrinter: Printer = Printer { line -> onLine(line) }
        private val sStop = Runnable { stop() }

        @Nullable
        private var sHandler: Handler? = null
        private var sIsWatching = false
        private var sDispatchMs = -1L

        @Nullable
        private var sDispatching: String? = null
        private var sLongestMs = 0L

        @Nullable
        private var sLongest: String? = null

        /**
         * When the longest hold ended, -1 for none: a failure long after it (e.g. 44 min into the video, FBHSKBXY #13) was told the start's
         * hold, as if it went with its drops
         */
        private var sLongestAtMs = -1L

        /**
         * What the screen showed as the longest hold ended (see UiDescriber), null for not told
         */
        @Nullable
        private var sLongestUi: String? = null

        @Nullable
        private var sUiDescriber: WeakReference<UiDescriber>? = null

        /**
         * When the source was prepared (see #onPrepare): a message that began before isn't its hold, though the screen's watch saw it
         * begin (e.g. the player screen's launch, which the prepare runs in)
         */
        private var sPreparedMs = -1L

        /**
         * The player screen opening is watched too, from the click (see #onScreenOpening): 35T6R91C's took 5.1 s and 7.7 s+ at a run's
         * first video, and nothing told what held it
         */
        @VisibleForTesting
        internal const val SCREEN_WATCH_MS = 60_000L
        private val sStopScreen = Runnable { stopScreen() }
        private var sIsScreenWatching = false
        private var sScreenLongestMs = 0L

        /**
         * When the screen began to open (see #onScreenOpening): a message that began before isn't its hold
         */
        private var sScreenFromMs = -1L

        @Nullable
        private var sScreenLongest: String? = null

        /**
         * From the player's engine up to the formats reaching it (see #onFormatsWaiting): every message counts, held long or not. ZDE2XT95's
         * cached opens had their formats 185-245 ms after the click, 54-121 ms after the screen was up, and BPK85E69's 91-112 ms, with nothing
         * to tell what ran meanwhile.
         */
        @VisibleForTesting
        internal const val FORMATS_WATCH_MS = 10_000L
        private val sStopFormats = Runnable { stopFormats() }
        private var sIsFormatsWatching = false
        private var sFormatsFromMs = -1L
        private var sFormatsMessages = 0
        private var sFormatsLongestMs = 0L

        @Nullable
        private var sFormatsLongest: String? = null

        /**
         * The holds of MIN_HOLD_MS and more that ended this long ago at most are kept (see #getLongestHoldSince): a start's first 10 s of
         * play and the second before them, read once they've played (see ExoPlayerController#maybeAddSpeedDrops), with its buffering and
         * pauses between
         */
        @VisibleForTesting
        internal const val HOLD_HISTORY_MS = 20_000L

        /**
         * Of those: when each ended (the clock's time) and how long it was, the oldest first
         */
        private val sRecentHolds = ArrayDeque<LongArray>()

        /**
         * A frame and the hold it's told with are this far apart at most (see #describeHoldFrame): its times come once it's drawn
         */
        @VisibleForTesting
        internal const val FRAME_MATCH_MS = 2_000L

        /**
         * The window on top (see LastState's activity callbacks), and the one whose frames are timed while a watch goes on (see
         * #timeFrames). The holds by a Choreographer frame of 0.4-1.9 s while the overlay and the controls were up (the Proeletronic boxes,
         * 1589PQQ7) didn't say what the frame did: its input, animation, layout, draw.
         */
        @Nullable
        private var sWindow: WeakReference<Window>? = null

        @Nullable
        private var sTimedWindow: WeakReference<Window>? = null
        private val sFrameListener =
            Window.OnFrameMetricsAvailableListener { _, metrics, _ -> onFrameMetrics(metrics) }

        /**
         * The frames' times come on a thread of their own
         */
        @Nullable
        private var sFrameHandler: Handler? = null

        /**
         * Of the watch, the frame whose main thread's part was longest, MIN_HOLD_MS at least (see #onFrameMetrics): that part, what it was
         * made of, and when its times came. Written on the frames' thread.
         */
        private val sFrameLock = Any()
        private var sLongestFrameMs = 0L

        @Nullable
        private var sLongestFrame: String? = null
        private var sLongestFrameAtMs = -1L

        /**
         * Told what the screen shows with each hold (see UiDescriber), kept weakly
         */
        @JvmStatic
        fun setUiDescriber(describer: UiDescriber?) {
            sUiDescriber = if (describer != null) WeakReference(describer) else null
        }

        /**
         * The playback's speed changed: watched for WATCH_MS from now. Its drops are reported again (see PlaybackHealth#onSpeedChanged):
         * FBHSKBXY #1's came 7 s after one, with a 1.0 s Choreographer frame. Within a watch (e.g. the speed set as the video starts) the
         * longest hold so far is kept, the watch goes on longer; past it, it starts over as from a prepare.
         */
        @JvmStatic
        fun onSpeedChanged() {
            watchOn()
        }

        /**
         * The playback was sent elsewhere (see PlayerCommands#onSeek): watched for WATCH_MS from now, as after a speed change. A failure's
         * hold was its start's, 545 s before, and nothing said whether one went with the drops after a seek (EQ82C19S). Any thread.
         */
        @JvmStatic
        fun onSeek() {
            try {
                if (Looper.myLooper() !== Looper.getMainLooper()) {
                    Handler(Looper.getMainLooper()).post(Runnable { watchOn() })
                } else {
                    watchOn()
                }
            } catch (e: RuntimeException) {
                // Diagnostics only
            }
        }

        /**
         * Within a watch, it goes on longer, the longest hold so far kept; past it, it starts over as from a prepare
         */
        private fun watchOn() {
            if (!sIsWatching || sHandler == null) {
                onPrepare()
                return
            }

            val handler = sHandler ?: return
            handler.removeCallbacks(sStop)
            handler.postDelayed(sStop, WATCH_MS)
        }

        /**
         * A source is prepared: watched from now for WATCH_MS, the longest hold of the one before forgotten
         */
        @JvmStatic
        fun onPrepare() {
            sLongestMs = 0
            sLongest = null
            sLongestAtMs = -1
            sLongestUi = null
            sPreparedMs = sClock.now()

            synchronized(sFrameLock) {
                sLongestFrameMs = 0
                sLongestFrame = null
                sLongestFrameAtMs = -1
            }

            if (!sIsWatching && !sIsScreenWatching && !sIsFormatsWatching) {
                sDispatchMs = -1
                sDispatching = null
            }

            try {
                val looper = Looper.getMainLooper()

                if (sHandler == null) {
                    sHandler = Handler(looper)
                }

                val handler = sHandler
                handler?.removeCallbacks(sStop)
                handler?.postDelayed(sStop, WATCH_MS)
                looper.setMessageLogging(sPrinter)
                sIsWatching = true
            } catch (e: RuntimeException) {
                // Diagnostics only
                sIsWatching = false
            }

            if (sIsWatching) {
                timeFrames()
            }
        }

        /**
         * An activity is on top (see LastState): its window's frames are timed while a watch goes on
         */
        @JvmStatic
        fun onWindowResumed(window: Window?) {
            sWindow = if (window != null) WeakReference(window) else null

            if (sIsWatching) {
                timeFrames()
            }
        }

        /**
         * The activity is no longer on top: its frames aren't timed
         */
        @JvmStatic
        fun onWindowPaused(window: Window?) {
            if (window == null) {
                return
            }

            if (sWindow?.get() === window) {
                sWindow = null
            }

            if (sTimedWindow?.get() === window) {
                stopTimingFrames()
            }
        }

        /**
         * The frames of the window on top are timed (see #onFrameMetrics), from now till the watch stops
         */
        private fun timeFrames() {
            val window = sWindow?.get()
            val timed = sTimedWindow?.get()

            if (window == null || window === timed) {
                return
            }

            stopTimingFrames()

            try {
                if (sFrameHandler == null) {
                    val thread = HandlerThread("FrameMetrics")
                    thread.start()
                    sFrameHandler = Handler(thread.looper)
                }

                window.addOnFrameMetricsAvailableListener(sFrameListener, sFrameHandler)
                sTimedWindow = WeakReference(window)
            } catch (e: RuntimeException) {
                // Diagnostics only: e.g. a window with no view yet
            }
        }

        private fun stopTimingFrames() {
            val window = sTimedWindow?.get()
            sTimedWindow = null

            if (window == null) {
                return
            }

            try {
                window.removeOnFrameMetricsAvailableListener(sFrameListener)
            } catch (e: RuntimeException) {
                // Diagnostics only: e.g. its view gone
            }
        }

        /**
         * A frame of the window was drawn, on the frames' thread: the main thread's part of it (its input, animation, layout and measure,
         * draw and sync), kept when it's the longest of the watch and MIN_HOLD_MS at least
         */
        private fun onFrameMetrics(metrics: FrameMetrics) {
            val inputMs = toMs(metrics.getMetric(FrameMetrics.INPUT_HANDLING_DURATION))
            val animationMs = toMs(metrics.getMetric(FrameMetrics.ANIMATION_DURATION))
            val layoutMs = toMs(metrics.getMetric(FrameMetrics.LAYOUT_MEASURE_DURATION))
            val drawMs = toMs(metrics.getMetric(FrameMetrics.DRAW_DURATION))
            val syncMs = toMs(metrics.getMetric(FrameMetrics.SYNC_DURATION))
            val mainMs = inputMs + animationMs + layoutMs + drawMs + syncMs

            if (mainMs < MIN_HOLD_MS) {
                return
            }

            synchronized(sFrameLock) {
                if (mainMs <= sLongestFrameMs) {
                    return
                }

                sLongestFrameMs = mainMs
                // E.g. "input 0 ms, animation 12 ms, layout 1412 ms, draw 230 ms, sync 4 ms, first draw"
                sLongestFrame = String.format(Locale.US, "input %d ms, animation %d ms, layout %d ms, draw %d ms, sync %d ms%s", inputMs,
                    animationMs, layoutMs, drawMs, syncMs, if (metrics.getMetric(FrameMetrics.FIRST_DRAW_FRAME) == 1L) ", first draw" else "")
                sLongestFrameAtMs = sClock.now()
            }
        }

        private fun toMs(ns: Long): Long {
            return if (ns > 0) ns / 1_000_000 else 0
        }

        /**
         * Of a hold by a Choreographer frame, what the frame did (see #onFrameMetrics), when its times came within FRAME_MATCH_MS of the
         * hold's end. Null for another hold, or no frame that long.
         *
         * @param heldBy the message, as the looper tells it
         * @param heldAtMs when the hold ended, now for one going on
         */
        @Nullable
        private fun describeHoldFrame(heldBy: String?, heldAtMs: Long): String? {
            if (heldBy == null || !heldBy.contains("Choreographer")) {
                return null
            }

            synchronized(sFrameLock) {
                return if (sLongestFrame != null && Math.abs(sLongestFrameAtMs - heldAtMs) <= FRAME_MATCH_MS) sLongestFrame else null
            }
        }

        /**
         * The player screen opens for a video: watched till #takeScreenHold, or SCREEN_WATCH_MS at most
         */
        @JvmStatic
        fun onScreenOpening() {
            sScreenLongestMs = 0
            sScreenLongest = null
            sScreenFromMs = sClock.now()

            try {
                val looper = Looper.getMainLooper()

                if (sHandler == null) {
                    sHandler = Handler(looper)
                }

                val handler = sHandler
                handler?.removeCallbacks(sStopScreen)
                handler?.postDelayed(sStopScreen, SCREEN_WATCH_MS)

                if (!sIsWatching && !sIsScreenWatching && !sIsFormatsWatching) {
                    // Its first line is of the message going on now: not timed
                    sDispatchMs = -1
                    sDispatching = null
                }

                looper.setMessageLogging(sPrinter)
                sIsScreenWatching = true
            } catch (e: RuntimeException) {
                // Diagnostics only
                sIsScreenWatching = false
            }
        }

        /**
         * The player screen opened: the longest message while it did, e.g. "held 4.6 s by Handler (android.app.ActivityThread$H) null:
         * 159". The one going on now counts (the screen is told from inside it). Null under MIN_HOLD_MS, or when not watched.
         */
        @JvmStatic
        @Nullable
        fun takeScreenHold(): String? {
            if (!sIsScreenWatching) {
                return null
            }

            val goingMs = if (sDispatchMs >= 0 && sDispatchMs >= sScreenFromMs) sClock.now() - sDispatchMs else 0L
            val heldMs = Math.max(sScreenLongestMs, goingMs)
            val heldBy = if (heldMs == sScreenLongestMs) sScreenLongest else sDispatching
            stopScreen()

            if (heldMs < MIN_HOLD_MS) {
                return null
            }

            return String.format(Locale.US, "held %.1f s by %s", heldMs / 1_000f, shorten(heldBy))
        }

        /**
         * The player's engine is up and the video's formats are to reach it: the main thread's messages till then are watched, till
         * #takeFormatsWait or FORMATS_WATCH_MS at most
         */
        @JvmStatic
        fun onFormatsWaiting() {
            sFormatsMessages = 0
            sFormatsLongestMs = 0
            sFormatsLongest = null
            sFormatsFromMs = sClock.now()

            try {
                val looper = Looper.getMainLooper()

                if (sHandler == null) {
                    sHandler = Handler(looper)
                }

                val handler = sHandler
                handler?.removeCallbacks(sStopFormats)
                handler?.postDelayed(sStopFormats, FORMATS_WATCH_MS)

                if (!sIsWatching && !sIsScreenWatching && !sIsFormatsWatching) {
                    // Its first line is of the message going on now: not timed
                    sDispatchMs = -1
                    sDispatching = null
                }

                looper.setMessageLogging(sPrinter)
                sIsFormatsWatching = true
            } catch (e: RuntimeException) {
                // Diagnostics only
                sIsFormatsWatching = false
            }
        }

        /**
         * The formats reached the player (told from inside the message that brought them, not counted): the messages that ran before it since
         * #onFormatsWaiting, e.g. "4 messages before, the longest 85 ms by Handler (android.view.Choreographer$FrameHandler)…". Null when
         * not watched, or none ran.
         */
        @JvmStatic
        @Nullable
        fun takeFormatsWait(): String? {
            if (!sIsFormatsWatching) {
                return null
            }

            val messages = sFormatsMessages
            val longestMs = sFormatsLongestMs
            val longest = sFormatsLongest
            stopFormats()

            if (messages == 0) {
                return null
            }

            return String.format(Locale.US, "%d message%s before, the longest %d ms by %s", messages, if (messages == 1) "" else "s",
                longestMs, shorten(longest))
        }

        /**
         * Without the objects' hash codes, e.g. "Handler (android.app.ActivityThread$H) null: 159"
         */
        @JvmStatic
        @VisibleForTesting
        internal fun shorten(message: String?): String {
            return if (message != null) message.replace(Regex(" \\{[0-9a-f]+\\}"), "").replace(Regex("@[0-9a-f]+"), "") else "a message not known"
        }

        private fun stop() {
            if (!sIsWatching) {
                return
            }

            sIsWatching = false
            stopTimingFrames()
            stopLogging()
        }

        private fun stopFormats() {
            if (!sIsFormatsWatching) {
                return
            }

            sIsFormatsWatching = false
            sFormatsMessages = 0
            sFormatsLongestMs = 0
            sFormatsLongest = null

            sHandler?.removeCallbacks(sStopFormats)

            stopLogging()
        }

        private fun stopScreen() {
            if (!sIsScreenWatching) {
                return
            }

            sIsScreenWatching = false
            sScreenLongestMs = 0
            sScreenLongest = null

            sHandler?.removeCallbacks(sStopScreen)

            stopLogging()
        }

        /**
         * Neither watch goes on: the looper builds no line for its messages
         */
        private fun stopLogging() {
            if (sIsWatching || sIsScreenWatching || sIsFormatsWatching) {
                return
            }

            sDispatchMs = -1
            sDispatching = null

            try {
                Looper.getMainLooper().setMessageLogging(null)
            } catch (e: RuntimeException) {
                // Diagnostics only
            }
        }

        /**
         * A line of the looper's: a message's dispatch begins or ends
         */
        @JvmStatic
        @VisibleForTesting
        internal fun onLine(line: String?) {
            if (line == null) {
                return
            }

            if (line.startsWith(DISPATCHING)) {
                sDispatchMs = sClock.now()
                sDispatching = line.substring(DISPATCHING.length)
            } else if (line.startsWith(FINISHED) && sDispatchMs >= 0) {
                val heldMs = sClock.now() - sDispatchMs
                val isRxTask = sDispatching?.contains(MainThreadRxTasks.SCHEDULED_RUNNABLE) == true

                if (heldMs >= MIN_HOLD_MS) {
                    sRecentHolds.addLast(longArrayOf(sClock.now(), heldMs))
                    pruneRecentHolds(sClock.now())
                    // An Rx task's: which one, as the looper says only Rx's runnable (see MainThreadRxTasks). Only a hold's: it's looked up.
                    val rxTask: String? = if (isRxTask) MainThreadRxTasks.takeLast() else null

                    if (rxTask != null) {
                        sDispatching = sDispatching + " (" + rxTask + ")"
                    }
                } else if (isRxTask) {
                    MainThreadRxTasks.clearLast()
                }

                if (sIsWatching && sDispatchMs >= sPreparedMs && heldMs > sLongestMs) {
                    sLongestMs = heldMs
                    sLongest = sDispatching
                    sLongestAtMs = sClock.now()
                    // What it drew, as it ends: only of a hold that's told
                    sLongestUi = if (heldMs >= MIN_HOLD_MS) describeUi() else null
                }

                if (sIsScreenWatching && sDispatchMs >= sScreenFromMs && heldMs > sScreenLongestMs) {
                    sScreenLongestMs = heldMs
                    sScreenLongest = sDispatching
                }

                if (sIsFormatsWatching && sDispatchMs >= sFormatsFromMs) {
                    sFormatsMessages++

                    if (heldMs >= sFormatsLongestMs) {
                        sFormatsLongestMs = heldMs
                        sFormatsLongest = sDispatching
                    }
                }

                sDispatchMs = -1
                sDispatching = null
            }
        }

        /**
         * The longest hold of the main thread, MIN_HOLD_MS and more, that went on at fromMs or after (in the clock's time, elapsed
         * realtime): of the ones that ended in the last HOLD_HISTORY_MS, and the one going on now. For drops that came with one (see
         * PlaybackHealth): addDetails tells the longest since the prepare, which may be long before them. 0 for none, and when not watched
         * (holds are seen while a watch goes on only). On the main thread.
         */
        @JvmStatic
        fun getLongestHoldSince(fromMs: Long): Long {
            val now = sClock.now()
            pruneRecentHolds(now)
            var longestMs = 0L

            for (hold in sRecentHolds) {
                if (hold[0] >= fromMs) {
                    longestMs = Math.max(longestMs, hold[1])
                }
            }

            val goingMs = if (sDispatchMs >= 0 && now >= fromMs) now - sDispatchMs else 0L

            return if (goingMs >= MIN_HOLD_MS) Math.max(longestMs, goingMs) else longestMs
        }

        private fun pruneRecentHolds(now: Long) {
            val holds = sRecentHolds.iterator()

            while (holds.hasNext()) {
                if (now - holds.next()[0] > HOLD_HISTORY_MS) {
                    holds.remove()
                } else {
                    break // the oldest first
                }
            }
        }

        /**
         * The longest hold since the source was prepared, as a health failure's details: mainThreadHoldMs and mainThreadHeldBy (the message:
         * its handler, callback and what, as the looper tells it). None under MIN_HOLD_MS, or when not watched.
         */
        @JvmStatic
        fun addDetails(failure: PlayerFailure) {
            // One going on now (e.g. this failure's own check came late behind it) is as long as it's been, if it began after the prepare
            val goingMs = if (sDispatchMs >= 0 && sDispatchMs >= sPreparedMs) sClock.now() - sDispatchMs else 0L
            val heldMs = Math.max(sLongestMs, goingMs)

            if (heldMs < MIN_HOLD_MS) {
                return
            }

            val isGoing = heldMs != sLongestMs
            val heldBy = if (isGoing) sDispatching else sLongest
            failure.detail("mainThreadHoldMs", heldMs)
            failure.detail("mainThreadHeldBy", heldBy)
            // When it ended (0 for one going on), and what the screen showed then
            failure.detail("mainThreadHoldAgoMs", if (isGoing) 0L else if (sLongestAtMs >= 0) sClock.now() - sLongestAtMs else null)
            failure.detail("mainThreadHoldUi", if (isGoing) describeUi() else sLongestUi)
            // A Choreographer frame's: what the frame did, e.g. "input 0 ms, animation 12 ms, layout 1412 ms, draw 230 ms, sync 4 ms"
            val frame = describeHoldFrame(heldBy, if (isGoing) sClock.now() else sLongestAtMs)

            if (frame != null) {
                failure.detail("mainThreadHoldFrame", frame)
            }
        }

        @Nullable
        private fun describeUi(): String? {
            val describer = sUiDescriber?.get()

            try {
                return describer?.describeUi()
            } catch (e: RuntimeException) {
                // Diagnostics only: e.g. a view torn down meanwhile
                return null
            }
        }

        /**
         * The state of a test, or of a run before it
         */
        @JvmStatic
        @VisibleForTesting
        internal fun resetForTesting() {
            stop()
            stopScreen()
            stopFormats()
            sFormatsFromMs = -1
            sLongestMs = 0
            sLongest = null
            sLongestAtMs = -1
            sLongestUi = null
            sUiDescriber = null
            sPreparedMs = -1
            sScreenFromMs = -1
            sWindow = null
            sTimedWindow = null
            sRecentHolds.clear()

            synchronized(sFrameLock) {
                sLongestFrameMs = 0
                sLongestFrame = null
                sLongestFrameAtMs = -1
            }

            sClock = Clock { SystemClock.elapsedRealtime() }
        }
    }
}
