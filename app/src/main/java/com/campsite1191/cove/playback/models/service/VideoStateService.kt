package com.campsite1191.cove.playback.models.service

import com.campsite1191.cove.util.coroutines.singleThreadExecutor
import androidx.annotation.NonNull
import androidx.annotation.Nullable
import com.campsite1191.cove.config.prefs.AppPrefs
import com.campsite1191.cove.config.prefs.AppPrefs.ProfileChangeListener
import com.campsite1191.cove.model.Video
import com.campsite1191.cove.util.Utils
import com.campsite1191.cove.util.helpers.Helpers
import java.nio.charset.StandardCharsets.UTF_8
import java.util.concurrent.ExecutionException
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.Future
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException
import java.util.stream.IntStream
import javax.inject.Inject
import javax.inject.Singleton
import java.util.concurrent.locks.ReentrantLock
import kotlin.concurrent.withLock

@Singleton
class VideoStateService @Inject constructor(private val prefsValue: AppPrefs) : ProfileChangeListener {
    private val maxSize: Int

    // Don't store state inside Video object.
    // As one video might correspond to multiple Video objects.
    // private final Map<String, State> mStates = Helpers.createLRUMap(MAX_PERSISTENT_STATE_SIZE);
    private val statesValue: MutableList<State>
    private var isHistoryBrokenValue = false

    // The history is written off the main thread, one write at a time, in order
    private val persistExecutor: ExecutorService = singleThreadExecutor("VideoState")

    // Reading the history waits for a write of it to finish
    private val fileLock = ReentrantLock()
    private val persistStateIntValue: Runnable = { persistStateInt() }
    private val persistNowIntValue: Runnable = { persistNowInt() }
    private var sessionStartTimeMsValue: Long = 0

    init {
        prefsValue.addListener(this)
        maxSize = if (Utils.isEnoughRam()) HIGH_RAM_STATE_MAX_SIZE else LOW_RAM_STATE_MAX_SIZE
        statesValue = Helpers.createSafeLRUList(maxSize)
        restoreState()
    }

    val statesProp: List<State> get() = statesValue

    val lastState: State? get() {
        if (isEmpty()) {
            return null
        }

        return statesValue[statesValue.size - 1]
    }

    fun getByVideoId(videoId: String?): State? {
        for (state in statesValue) {
            if (Helpers.equals(videoId, state.video?.videoId)) {
                return state
            }
        }

        return null
    }

    fun removeByVideoId(videoId: String?) {
        statesValue.removeAll { state -> Helpers.equals(state.video?.videoId, videoId) }
        persistState()
    }

    fun isEmpty(): Boolean = statesValue.isEmpty()

    fun save(state: State) {
        statesValue.add(state)
        persistState()
    }

    fun clear() {
        statesValue.clear()
        persistState()
    }

    fun updateHistoryBroken(isBroken: Boolean) {
        isHistoryBrokenValue = isBroken
    }

    fun isHistoryBroken(): Boolean = isHistoryBrokenValue

    val sessionStartTimeMs: Long get() = sessionStartTimeMsValue

    private fun restoreState() {
        statesValue.clear()
        isHistoryBrokenValue = false

        val data = (fileLock).withLock { prefsValue.stateUpdaterBytes }

        // Like Helpers.splitData: nothing
        if (data != null && !isBlank(data, 0, data.size)) {
            updateStateData(data)
        }

        sessionStartTimeMsValue = System.currentTimeMillis()
    }

    /**
     * Takes the states as they are now, on the main thread, and writes them off it
     */
    private fun persistStateInt(): Future<*> {
        val states = ArrayList(statesValue)
        val key = prefsValue.stateUpdaterKey
        val isHistoryBroken = isHistoryBrokenValue

        return persistExecutor.submit(
            {
                try {
                    val data = if (isHistoryBroken) {
                        Helpers.mergeData(getStateData(states), isHistoryBroken)
                    } else {
                        getStateData(states) // Eliminate additional string creation with the merge
                    }

                    (fileLock).withLock {
                        prefsValue.setData(key, data)
                    }
                } catch (e: OutOfMemoryError) {
                    // NOP
                }
            }
        )
    }

    /**
     * Writes the states before the app finishes or restarts, and holds the main thread until the write is done
     */
    fun persistNow() {
        Utils.removeCallbacks(persistStateIntValue)
        Utils.post(persistNowIntValue)
    }

    private fun persistNowInt() {
        try {
            persistStateInt().get(PERSIST_NOW_TIMEOUT_MS, TimeUnit.MILLISECONDS)
        } catch (e: ExecutionException) {
            e.printStackTrace()
        } catch (e: TimeoutException) {
            e.printStackTrace()
        } catch (e: InterruptedException) {
            Thread.currentThread().interrupt()
        }
    }

    private fun persistState() {
        // Changes made in one pass of the main thread are written once
        Utils.post(persistStateIntValue)
    }

    override fun onProfileChanged() {
        restoreState()
    }

    /**
     * Read as Helpers.splitData, Helpers.split(DELIM) and State.from read the text, but from the bytes it's decoded from, over the cores:
     * decoding and splitting thousands of states took most of the restore. The delimiters are ASCII, so they split the UTF-8 bytes
     * where they split the text.
     */
    private fun updateStateData(data: ByteArray) {
        val chunkCount = Runtime.getRuntime().availableProcessors() * 4
        val chunkSize = data.size / chunkCount + 1
        val delims = Array(chunkCount) { IntArray(0) }
        val dataDelims = IntArray(chunkCount)

        IntStream.range(0, chunkCount).parallel().forEach { i ->
            val from = Math.min(data.size, i * chunkSize)
            val to = Math.min(data.size, from + chunkSize)
            delims[i] = findAll(data, DELIM_BYTES, from, to)
            dataDelims[i] = indexOf(data, DATA_DELIM_BYTES, from, to)
        }

        // The states, then whether the history is broken
        var end = data.size

        for (dataDelim in dataDelims) {
            if (dataDelim != -1) {
                end = dataDelim
                val flagStart = dataDelim + DATA_DELIM_BYTES.size
                val flagEnd = indexOf(data, DATA_DELIM_BYTES, flagStart, data.size)
                isHistoryBrokenValue = String(
                    data,
                    flagStart,
                    (if (flagEnd != -1) flagEnd else data.size) - flagStart,
                    UTF_8
                ).toBoolean()
                break
            }
        }

        // Like Helpers.parseStr and Helpers.split: no states
        if (isBlank(data, 0, end) || (end == NULL_BYTES.size && startsWith(data, NULL_BYTES, 0))) {
            return
        }

        var count = 1

        for (chunk in delims) {
            for (delim in chunk) {
                if (delim < end) {
                    count++
                }
            }
        }

        val starts = IntArray(count)
        val ends = IntArray(count)
        var index = 0
        var start = 0

        for (chunk in delims) {
            for (delim in chunk) {
                if (delim < end) {
                    starts[index] = start
                    ends[index++] = delim
                    start = delim + DELIM_BYTES.size
                }
            }
        }

        starts[index] = start
        ends[index] = end

        // Like String.split: no empty parts at the end
        while (count > 0 && starts[count - 1] == ends[count - 1]) {
            count--
        }

        val parsed = arrayOfNulls<State>(count)

        // Each has its own place, so they stay in order
        IntStream.range(0, count).parallel().forEach { i -> parsed[i] = parseState(data, starts[i], ends[i]) }

        val states = ArrayList<State>(parsed.size)

        for (state in parsed) {
            if (state != null) {
                states.add(state)
            }
        }

        // Adding them one by one compares each with all the states before it, millions of times for thousands of states
        statesValue.addAll(getLatestDistinct(states))
    }

    /**
     * The states the list keeps when they're added one by one: the last of the equal ones, in order, the latest that fit.
     * It holds one over its size, as it drops the eldest only when it's over its size before an add.
     */
    private fun getLatestDistinct(states: List<State>): List<State> {
        val added = HashSet<State>()
        val result = ArrayList<State>()

        var i = states.size - 1
        while (i >= 0 && result.size <= maxSize) {
            val state = states[i]

            if (added.add(state)) {
                result.add(state)
            }
            i--
        }

        result.reverse()

        return result
    }

    class State {
        val video: Video?

        val positionMs: Long

        val durationMs: Long

        val speed: Float

        val timestamp: Long = System.currentTimeMillis()

        constructor(video: Video?, positionMs: Long) : this(video, positionMs, -1)

        constructor(video: Video?, positionMs: Long, durationMs: Long) : this(video, positionMs, durationMs, 1.0f)

        constructor(video: Video?, positionMs: Long, durationMs: Long, speed: Float) {
            this.video = video
            this.positionMs = positionMs
            this.durationMs = durationMs
            this.speed = speed
        }

        override fun toString(): String = Helpers.merge(DELIM, video, positionMs, durationMs, speed)

        override fun equals(obj: Any?): Boolean {
            if (obj is State) {
                return Helpers.equals(video, obj.video)
            }

            return false
        }

        /**
         * Equal videos have equal hash codes (Video.equals compares them)
         */
        override fun hashCode(): Int = video?.hashCode() ?: 0

        companion object {
            internal const val DELIM = "&sf;"

            fun from(spec: String?): State? {
                if (spec == null) {
                    return null
                }

                return from(Helpers.split(spec, DELIM))
            }

            internal fun from(split: Array<String>?): State {
                val videoId = Helpers.parseStr(split, 0)
                var durationMs = Helpers.parseLong(split, 2)
                val positionMs = Helpers.parseLong(split, 1)
                val speed = Helpers.parseFloat(split, 3)

                var video = Video.fromString(videoId)

                // backward compatibility
                if (video == null) {
                    video = Video()
                    video.videoId = videoId
                }

                if (durationMs == -1L) {
                    durationMs = video.durationMs
                }

                if (durationMs > 0) {
                    video.percentWatched = (positionMs * 100f) / durationMs
                }

                return State(video, positionMs, durationMs, speed)
            }
        }
    }

    companion object {
        private const val LOW_RAM_STATE_MAX_SIZE = 500
        private const val HIGH_RAM_STATE_MAX_SIZE = 5_000

        // The app finishes a second after persistNow(). A full history took ~250 ms to write on the emulator.
        private const val PERSIST_NOW_TIMEOUT_MS = 1_000L
        private const val DELIM = "&si;"
        private val DELIM_BYTES = DELIM.toByteArray(UTF_8)
        private val STATE_DELIM_BYTES = State.DELIM.toByteArray(UTF_8)
        private val DATA_DELIM_BYTES = "%OB%".toByteArray(UTF_8) // Helpers.mergeData's
        private val NULL_BYTES = "null".toByteArray(UTF_8)

        /**
         * State.from of the text in [start, end), split as Helpers.split splits it, so each part is decoded once
         */
        private fun parseState(data: ByteArray, start: Int, end: Int): State {
            if (isBlank(data, start, end)) {
                return State.from(emptyArray())
            }

            val delims = findAll(data, STATE_DELIM_BYTES, start, end)
            val split = ArrayList<String>(delims.size + 1)
            var partStart = start

            for (i in delims.indices) {
                split.add(String(data, partStart, delims[i] - partStart, UTF_8))
                partStart = delims[i] + STATE_DELIM_BYTES.size
            }

            split.add(String(data, partStart, end - partStart, UTF_8))

            // Like String.split: no empty parts at the end
            while (split.isNotEmpty() && split[split.size - 1].isEmpty()) {
                split.removeAt(split.size - 1)
            }

            return State.from(split.toTypedArray())
        }

        /**
         * Where the target starts in [from, to)
         */
        private fun findAll(data: ByteArray, target: ByteArray, from: Int, to: Int): IntArray {
            val found = ArrayList<Int>()
            val last = Math.min(to, data.size - target.size + 1)
            val first = target[0]

            var i = from
            while (i < last) {
                if (data[i] == first && startsWith(data, target, i)) {
                    found.add(i)
                    i += target.size - 1 // as String.split, though the delimiter can't overlap itself
                }
                i++
            }

            val result = IntArray(found.size)

            for (index in result.indices) {
                result[index] = found[index]
            }

            return result
        }

        /**
         * Where the target starts first in [from, to)
         */
        private fun indexOf(data: ByteArray, target: ByteArray, from: Int, to: Int): Int {
            val last = Math.min(to, data.size - target.size + 1)
            val first = target[0]

            for (i in from until last) {
                if (data[i] == first && startsWith(data, target, i)) {
                    return i
                }
            }

            return -1
        }

        private fun startsWith(data: ByteArray, target: ByteArray, at: Int): Boolean {
            for (i in target.indices) {
                if (data[at + i] != target[i]) {
                    return false
                }
            }

            return true
        }

        /**
         * Like String.trim().isEmpty(): no char above a space. UTF-8 bytes of other chars are all above it.
         */
        private fun isBlank(data: ByteArray, from: Int, to: Int): Boolean {
            for (i in from until to) {
                if ((data[i].toInt() and 0xFF) > ' '.code) {
                    return false
                }
            }

            return true
        }

        private fun getStateData(states: List<State>): String {
            val sb = StringBuilder()

            for (state in states) {
                if (sb.length != 0) {
                    sb.append(DELIM)
                }

                sb.append(state)
            }

            return sb.toString()
        }
    }
}
