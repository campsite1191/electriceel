package com.campsite1191.cove.media.youtubeapi.videoinfo

import android.os.SystemClock
import java.util.Locale
import java.util.concurrent.locks.ReentrantLock
import kotlin.concurrent.withLock

private val fetchStagesLock = ReentrantLock()

/**
 * Where the time of a fetch of the formats of a video goes: the lock it waited for, each client tried, their poTokens and requests,
 * the decipher… as nested spans, for the app to show how long the video took to start. Kept for the last [MAX_VIDEOS] videos.
 * Only a fetch opened on its thread (see [open]) records them, and the work it starts on other threads (see [fork]): the
 * same code run elsewhere doesn't. The warm-up's are recorded apart (see [runWarmUp]), and shown in a fetch where it waited for
 * the warm-up.
 */
class FetchStages private constructor() {
    /**
     * A stage of a fetch: its times are [SystemClock.elapsedRealtime]
     */
    class Stage(
        val name: String,
        val detail: String?,
        val depth: Int,
        val startMs: Long,
        val endMs: Long
    ) {
        companion object {
            const val OPEN = -1L
        }

        val isOpen: Boolean
            get() = endMs == OPEN
    }

    /**
     * A stage that runs, ended by [end]
     */
    class Span internal constructor(
        @get:JvmName("getMTrace\$electriceel_app_debug")
        internal val fetchTrace: Trace?,
        @get:JvmName("getMName\$electriceel_app_debug")
        internal val stageName: String,
        @get:JvmName("getMDepth\$electriceel_app_debug")
        internal val nestingDepth: Int,
        @get:JvmName("getMStartMs\$electriceel_app_debug")
        internal val startTimeMs: Long
    ) {
        private var isEnded = false

        /**
         * What it's at while it runs, for a fetch that hangs in it (see [describe]), null for nothing to tell
         */
        @Volatile
        @get:JvmName("getMOpenDetail\$electriceel_app_debug")
        @set:JvmName("setMOpenDetail\$electriceel_app_debug")
        internal var openDetail: String? = null

        /**
         * The video whose prefetch it waits for (see [waitsForPrefetch]), null for none
         */
        @Volatile
        @get:JvmName("getMPrefetchVideoId\$electriceel_app_debug")
        @set:JvmName("setMPrefetchVideoId\$electriceel_app_debug")
        internal var prefetchVideoId: String? = null

        /**
         * Told before it's ended, e.g. what holds the lock it waits for: a fetch that hangs in it says so (see [peek]). Its end
         * gives its detail as before. A detail that waits for the warm-up (see [WARM_UP]) shows the warm-up's stages so far under it.
         */
        fun describe(detail: String?) {
            openDetail = detail
        }

        /**
         * It waits for the video's prefetch (see [runPrefetch]): a fetch that hangs in it shows what the prefetch is at, under it
         * (see [peek]). B9H4GFHJ 01:25:08: an autoplay given up after 60 s in a lock wait on its own video's prefetch, 80 s in,
         * and nothing told what the prefetch ran.
         */
        fun waitsForPrefetch(videoId: String?) {
            prefetchVideoId = videoId
        }

        /**
         * Once: a stage ended again is ignored. Of one that waited for the warm-up (its detail says so, see [WARM_UP]), what the
         * warm-up did meanwhile is added under it.
         */
        fun end(detail: String?) {
            val trace = fetchTrace

            if (trace == null || isEnded) {
                return
            }

            isEnded = true
            trace.depth = nestingDepth
            val endMs = FetchStages.clock.now()
            val isWarmUpWait = FetchStages.isWarmUpWait(detail)
            val isOfWarmUp = FetchStages.WARM_UP_KEY == trace.videoId
            // The warm-up's own stage of the step it runs doesn't wait for it
            val ownDetail = if (isWarmUpWait && isOfWarmUp) FetchStages.withoutWarmUp(requireNotNull(detail)) else detail
            FetchStages.add(trace.videoId, Stage(stageName, trace.withMark(ownDetail), nestingDepth, startTimeMs, endMs), this)

            if (isWarmUpWait && !isOfWarmUp) {
                FetchStages.addWarmUpStages(trace, nestingDepth + 1, startTimeMs, endMs)
            }
        }

        /**
         * Ended as [end], for a wait for the video's own prefetch (see [runPrefetch]): what the prefetch did meanwhile is
         * added under it, as a warm-up's is. HQ5FT4V7's three clicks waited 1.0-2.0 s on their card's prefetch, ZDE2XT95's, BPK85E69's
         * and M9VD87Y0's 0.35-1.1 s, and nothing said whether it was the request, the poToken or the player.
         */
        fun endAfterPrefetch(detail: String?) {
            if (fetchTrace == null || isEnded) {
                return
            }

            end(detail)
            FetchStages.addPrefetchStages(requireNotNull(fetchTrace), nestingDepth + 1, startTimeMs, FetchStages.clock.now())
        }
    }

    /**
     * Of the fetch open on a thread, for the work it starts on another one: e.g. ahead of the stage that waits for it
     */
    class Fork internal constructor(private val videoId: String?, private val nestingDepth: Int) {
        /**
         * Runs on this thread, its stages timed as the fetch's at the depth it was forked at, their detail marked "ahead". Just runs with
         * no fetch to record for.
         */
        fun <T> run(timed: Timed<T>): T {
            if (videoId == null) {
                return timed.run()
            }

            val previous = FetchStages.traceValue.get()
            val trace = Trace(videoId, FetchStages.AHEAD)
            trace.depth = nestingDepth
            FetchStages.traceValue.set(trace)

            try {
                return timed.run()
            } finally {
                FetchStages.removeOpenSpans(trace)

                if (previous != null) {
                    FetchStages.traceValue.set(previous)
                } else {
                    FetchStages.traceValue.remove()
                }
            }
        }
    }

    fun interface Timed<T> {
        fun run(): T
    }

    fun interface Clock {
        fun now(): Long
    }

    internal class Trace(val videoId: String, val mark: String?) {
        var depth = 0

        fun withMark(detail: String?): String? = if (mark == null) {
            detail
        } else if (detail == null) {
            mark
        } else {
            "$detail, $mark"
        }
    }

    companion object {
        const val MAX_VIDEOS = 20

        /**
         * Of a video, over all its fetches (e.g. the history sync's run after the app's). A request is up to six stages since its body and
         * parse are timed (see the JSON response converter): a fetch that asks all 11 clients (N888ND4C's geo block) went past 64, and the stages
         * dropped were the last to end, the fetch's own among them.
         */
        const val MAX_STAGES = 128

        /**
         * Of a warm-up's step, the stages told (see [describeWarmUp])
         */
        const val MAX_DESCRIBED_STAGES = 8

        /**
         * The detail of the stages run ahead of the fetch, on another thread (see [fork])
         */
        const val AHEAD = "ahead"

        /**
         * The detail of a stage that waits for the warm-up (see FormatInfoWrapper#warmUpDetail), and of the warm-up's stages shown under it
         */
        const val WARM_UP = "warm-up"

        /**
         * Of the warm-up's stages: no video's id
         */
        private const val WARM_UP_KEY = "<warm-up>"

        /**
         * Of a prefetch's stages, before its video's id (see [runPrefetch])
         */
        private const val PREFETCH_KEY = "<prefetch> "

        /**
         * The detail of a prefetch's stages shown under the wait for it
         */
        const val PREFETCH = "prefetch"

        private val stagesValue = object : LinkedHashMap<String, MutableList<Stage>>() {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, MutableList<Stage>>?): Boolean = size > MAX_VIDEOS
        }

        /**
         * Of each video: the warm-up's stages shown in it already (see #addWarmUpStages), by their name, depth and start
         */
        private val warmUpShown = object : LinkedHashMap<String, MutableSet<String>>() {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, MutableSet<String>>?): Boolean = size > MAX_VIDEOS
        }

        private val traceValue = ThreadLocal<Trace>()

        /**
         * Begun, not ended yet, on every thread: what a fetch that hangs is stuck in (see [peek])
         */
        private val openSpans = ArrayList<Span>()
        private val NO_SPAN = Span(null, "", 0, 0)

        private var clock: Clock = Clock { SystemClock.elapsedRealtime() }

        /**
         * The fetch of the formats of the video starts on this thread: the stages timed on it are the video's, till [close]
         */
        fun open(videoId: String?): Span {
            if (videoId == null) {
                return NO_SPAN
            }

            val trace = Trace(videoId, null)
            traceValue.set(trace)

            return begin("fetch")
        }

        /**
         * For the work the fetch open on this thread starts on another one (see [Fork.run]): its stages are the fetch's, nested where
         * it's forked
         */
        fun fork(): Fork {
            val trace = traceValue.get()

            return if (trace != null) Fork(trace.videoId, trace.depth) else Fork(null, 0)
        }

        /**
         * Runs the warm-up on this thread, its stages recorded apart: a fetch's stage that waits for it shows the ones it waited through
         * (see Span#end). Of its last run only. Just runs with a fetch open on this thread.
         */
        fun runWarmUp(warmUp: Runnable) {
            if (traceValue.get() != null) {
                warmUp.run()
                return
            }

            (fetchStagesLock).withLock {
                stagesValue.remove(WARM_UP_KEY)
            }

            val trace = Trace(WARM_UP_KEY, null)
            traceValue.set(trace)

            try {
                warmUp.run()
            } finally {
                removeOpenSpans(trace)
                traceValue.remove()
            }
        }

        /**
         * Runs a prefetch of the video's formats on this thread (the next video's, or a focused card's), its stages recorded apart: a fetch of
         * the video that waits for it shows the ones it waited through (see Span#endAfterPrefetch). Of its last run only. Just runs with a
         * fetch open on this thread.
         */
        fun <T> runPrefetch(videoId: String?, prefetch: Timed<T>): T {
            if (videoId == null || traceValue.get() != null) {
                return prefetch.run()
            }

            val key = PREFETCH_KEY + videoId

            (fetchStagesLock).withLock {
                stagesValue.remove(key)
            }

            val trace = Trace(key, null)
            traceValue.set(trace)

            try {
                return time("prefetch", null, prefetch)
            } finally {
                removeOpenSpans(trace)
                traceValue.remove()
            }
        }

        fun close() {
            val trace = traceValue.get()
            traceValue.remove()

            if (trace != null) {
                removeOpenSpans(trace)
            }
        }

        /**
         * A stage of the fetch open on this thread starts: it's nested in the ones not ended yet. Nothing is recorded with no fetch open.
         */
        fun begin(name: String): Span {
            val trace = traceValue.get() ?: return NO_SPAN

            val span = Span(trace, name, trace.depth, clock.now())
            trace.depth++
            addOpenSpan(span)

            return span
        }

        /**
         * Ends with the class of the exception for its detail, if one is thrown
         */
        fun <T> time(name: String, detail: String?, timed: Timed<T>): T {
            val span = begin(name)
            var endDetail: String? = null

            try {
                val result = timed.run()
                endDetail = detail
                return result
            } catch (e: RuntimeException) {
                endDetail = e.javaClass.simpleName
                throw e
            } finally {
                span.end(endDetail)
            }
        }

        /**
         * A moment of the fetch, e.g. its formats were cached
         */
        fun mark(name: String, detail: String?) {
            begin(name).end(detail)
        }

        /**
         * Of a stage that got that much, e.g. 2.6 MB, 640 KB
         */
        fun formatBytes(bytes: Long): String {
            if (bytes >= 1_000_000) {
                return String.format(Locale.US, "%.1f MB", bytes / 1_000_000f)
            }

            return String.format(Locale.US, "%d KB", Math.round(bytes / 1_000f))
        }

        /**
         * The detail given to a stage that waited for the warm-up, before its trace's mark (see FormatInfoWrapper#warmUpDetail)
         */
        private fun isWarmUpWait(detail: String?): Boolean = detail != null && (detail == WARM_UP || detail.endsWith(", $WARM_UP"))

        private fun withoutWarmUp(detail: String): String? = if (detail == WARM_UP) null else detail.substring(0, detail.length - WARM_UP.length - 2)

        /**
         * The warm-up's stages that ran while a stage of the fetch waited for it, cut to the wait, nested under it. Once each for the video:
         * e.g. its decipher run ahead and its attempt waited for the same player.
         */
        private fun addWarmUpStages(trace: Trace, depth: Int, startMs: Long, endMs: Long) {
            (fetchStagesLock).withLock {
                val shown = warmUpShown.getOrPut(trace.videoId) { HashSet() }

                for (stage in peek(WARM_UP_KEY)) {
                    val stageEndMs = if (stage.isOpen) endMs else stage.endMs

                    if (stage.startMs > endMs || stageEndMs < startMs || !shown.add(stage.name + "@" + stage.depth + "@" + stage.startMs)) {
                        continue
                    }

                    val detail = if (stage.detail == null) WARM_UP else stage.detail + ", " + WARM_UP
                    add(
                        trace.videoId,
                        Stage(
                            stage.name,
                            trace.withMark(detail),
                            depth + stage.depth,
                            Math.max(stage.startMs, startMs),
                            Math.min(stageEndMs, endMs)
                        )
                    )
                }
            }
        }

        /**
         * The stages of the video's prefetch that ran while a stage of its fetch waited for it, cut to the wait, nested under it, its outer
         * "prefetch" stage left out. Shown once: forgotten then.
         */
        private fun addPrefetchStages(trace: Trace, depth: Int, startMs: Long, endMs: Long) {
            (fetchStagesLock).withLock {
                val stages = stagesValue.remove(PREFETCH_KEY + trace.videoId) ?: return

                for (stage in stages) {
                    val stageEndMs = if (stage.isOpen) endMs else stage.endMs

                    if (stage.depth == 0 || stage.startMs > endMs || stageEndMs < startMs) {
                        continue
                    }

                    val detail = if (stage.detail == null) PREFETCH else stage.detail + ", " + PREFETCH
                    add(
                        trace.videoId,
                        Stage(
                            stage.name,
                            trace.withMark(detail),
                            depth + stage.depth - 1,
                            Math.max(stage.startMs, startMs),
                            Math.min(stageEndMs, endMs)
                        )
                    )
                }
            }
        }

        /**
         * The warm-up's stages since the span that waits for it began, ended or not, nested under it: the ones still going end
         * [Stage.OPEN]
         */
        private fun addOpenWarmUpStages(result: MutableList<Stage>, wait: Span) {
            for (stage in peek(WARM_UP_KEY)) {
                if (!stage.isOpen && stage.endMs < wait.startTimeMs) {
                    continue
                }

                val detail = if (stage.detail == null) WARM_UP else stage.detail + ", " + WARM_UP
                result.add(
                    Stage(
                        stage.name,
                        requireNotNull(wait.fetchTrace).withMark(detail),
                        wait.nestingDepth + 1 + stage.depth,
                        Math.max(stage.startMs, wait.startTimeMs),
                        stage.endMs
                    )
                )
            }
        }

        /**
         * The stages of the prefetch the span waits for (see Span#waitsForPrefetch) since it began, ended or not, nested under it, its outer
         * "prefetch" stage left out: the ones still going end [Stage.OPEN]
         */
        private fun addOpenPrefetchStages(result: MutableList<Stage>, wait: Span) {
            val key = PREFETCH_KEY + wait.prefetchVideoId
            val stages = ArrayList<Stage>()
            val ended = stagesValue[key]

            if (ended != null) {
                stages.addAll(ended)
            }

            for (span in openSpans) {
                if (span.fetchTrace != null && span.fetchTrace.videoId == key) {
                    stages.add(Stage(span.stageName, span.fetchTrace.withMark(span.openDetail), span.nestingDepth, span.startTimeMs, Stage.OPEN))
                }
            }

            for (stage in stages) {
                if (stage.depth == 0 || (!stage.isOpen && stage.endMs < wait.startTimeMs)) {
                    continue
                }

                val detail = if (stage.detail == null) PREFETCH else stage.detail + ", " + PREFETCH
                result.add(
                    Stage(
                        stage.name,
                        requireNotNull(wait.fetchTrace).withMark(detail),
                        wait.nestingDepth + stage.depth,
                        Math.max(stage.startMs, wait.startTimeMs),
                        stage.endMs
                    )
                )
            }
        }

        private fun addOpenSpan(span: Span) {
            (fetchStagesLock).withLock {
                openSpans.add(span)
            }
        }

        private fun removeOpenSpans(trace: Trace) {
            (fetchStagesLock).withLock {
                for (i in openSpans.indices.reversed()) {
                    if (openSpans[i].fetchTrace === trace) {
                        openSpans.removeAt(i)
                    }
                }
            }
        }

        private fun add(videoId: String, stage: Stage, span: Span) {
            (fetchStagesLock).withLock {
                openSpans.remove(span)
                add(videoId, stage)
            }
        }

        private fun add(videoId: String, stage: Stage) {
            (fetchStagesLock).withLock {
                val stages = stagesValue.getOrPut(videoId) { ArrayList() }

                if (stages.size < MAX_STAGES) {
                    stages.add(stage)
                }
            }
        }

        /**
         * How many stages the warm-up's run has recorded so far (see [runWarmUp]): where a step of it begins (see
         * [describeWarmUp])
         */
        fun countWarmUpStages(): Int {
            (fetchStagesLock).withLock {
                val stages = stagesValue[WARM_UP_KEY]

                return stages?.size ?: 0
            }
        }

        /**
         * The warm-up's stages ended since the count was taken (see [countWarmUpStages]), in the order they started, e.g. "player
         * JS load (first of run) 19.3 s, player download 1.1 s, player preprocess 12.9 s": what a step of it ran, told with the step when no
         * fetch waited for it too (YNM4W0VE: a run's player data took 17 s again, 11 min after the one before had preprocessed the player,
         * and nothing said whether it was preprocessed again). Null for none, e.g. the player was loaded already.
         */
        fun describeWarmUp(fromCount: Int): String? {
            (fetchStagesLock).withLock {
                val stages = stagesValue[WARM_UP_KEY]

                if (stages == null || stages.size <= fromCount) {
                    return null
                }

                val ended = ArrayList(stages.subList(fromCount, stages.size))
                ended.sortWith { a, b -> if (a.startMs != b.startMs) java.lang.Long.compare(a.startMs, b.startMs) else Integer.compare(a.depth, b.depth) }
                val result = StringBuilder()

                for (i in ended.indices.take(MAX_DESCRIBED_STAGES)) {
                    val stage = ended[i]

                    if (result.isNotEmpty()) {
                        result.append(", ")
                    }

                    result.append(stage.name)

                    if (stage.detail != null) {
                        result.append(" (").append(stage.detail).append(')')
                    }

                    result.append(String.format(Locale.US, " %.1f s", (stage.endMs - stage.startMs) / 1_000f))
                }

                if (ended.size > MAX_DESCRIBED_STAGES) {
                    result.append(", ").append(ended.size - MAX_DESCRIBED_STAGES).append(" more")
                }

                return result.toString()
            }
        }

        /**
         * The stages of every fetch of the video recorded so far, in the order they started (an outer one before the ones it holds), and
         * forgotten. Empty when it wasn't fetched (or long ago).
         */
        fun take(videoId: String?): List<Stage> {
            (fetchStagesLock).withLock {
                val stages = if (videoId != null) stagesValue.remove(videoId) else null
                warmUpShown.remove(videoId)

                if (stages == null) {
                    return emptyList()
                }

                val result = ArrayList(stages)
                result.sortWith { a, b -> if (a.startMs != b.startMs) java.lang.Long.compare(a.startMs, b.startMs) else Integer.compare(a.depth, b.depth) }

                return result.toList()
            }
        }

        /**
         * The stages of the video so far, the ones still going too (ending [Stage.OPEN]), in the order they started, without
         * forgetting them: what a fetch that hasn't ended is at
         */
        fun peek(videoId: String?): List<Stage> {
            (fetchStagesLock).withLock {
                val result = ArrayList<Stage>()
                val stages = if (videoId != null) stagesValue[videoId] else null

                if (stages != null) {
                    result.addAll(stages)
                }

                val warmUpStages = ArrayList<Stage>()
                val prefetchStages = ArrayList<Stage>()

                for (span in openSpans) {
                    val trace = span.fetchTrace

                    if (trace != null && trace.videoId == videoId) {
                        val detail = span.openDetail
                        result.add(Stage(span.stageName, trace.withMark(detail), span.nestingDepth, span.startTimeMs, Stage.OPEN))

                        // Waits for the warm-up still: what the warm-up is at, under it (C4JB8CZX: a start given up after 13.5 s in a lock wait
                        // the warm-up's player data held, which said nothing of what it ran)
                        if (isWarmUpWait(detail) && WARM_UP_KEY != videoId) {
                            addOpenWarmUpStages(warmUpStages, span)
                        }

                        // Waits for a prefetch still: what it's at, under it (see Span#waitsForPrefetch)
                        if (span.prefetchVideoId != null) {
                            addOpenPrefetchStages(prefetchStages, span)
                        }
                    }
                }

                result.addAll(warmUpStages)
                result.addAll(prefetchStages)

                result.sortWith { a, b -> if (a.startMs != b.startMs) java.lang.Long.compare(a.startMs, b.startMs) else Integer.compare(a.depth, b.depth) }

                return result.toList()
            }
        }

        fun resetForTesting(clock: Clock?) {
            (fetchStagesLock).withLock {
                openSpans.clear()
                stagesValue.clear()
                warmUpShown.clear()
                traceValue.remove()
                FetchStages.clock = clock ?: Clock { SystemClock.elapsedRealtime() }
            }
        }
    }
}
