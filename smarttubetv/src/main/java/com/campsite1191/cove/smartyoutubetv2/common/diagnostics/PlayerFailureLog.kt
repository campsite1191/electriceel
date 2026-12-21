package com.campsite1191.cove.smartyoutubetv2.common.diagnostics

import android.annotation.SuppressLint
import android.content.Context

import androidx.annotation.VisibleForTesting

import com.campsite1191.cove.sharedutils.helpers.AppInfoHelpers
import com.campsite1191.cove.smartyoutubetv2.common.prefs.DebuggingData

import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

import java.io.BufferedReader
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStreamReader
import java.io.RandomAccessFile
import java.nio.charset.StandardCharsets
import java.util.ArrayList
import java.util.HashMap
import java.util.concurrent.Callable
import java.util.concurrent.ExecutionException
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

/**
 * The player failures, kept over app restarts and updates: JSON Lines in the app's files, about 1 MB at most (the current file
 * and the one before it). Read and written on a thread of its own, in the order recorded.<br></br>
 * The same failure again within a minute of the one written isn't written: the next line of it carries how many times
 * (`"repeats"`), so a video that fails each second takes a line a minute.
 */
class PlayerFailureLog @VisibleForTesting internal constructor(
    dir: File,
    appVersion: String,
    appVersionCode: Int,
    accountSource: AccountSource,
    clock: Clock
) {
    private val mCurrent: File = File(dir, CURRENT)
    private val mPrevious: File = File(dir, PREVIOUS)
    private val mStatsFile: File = File(dir, STATS)
    /**
     * Read from mStatsFile when first used. Used on mExecutor only.
     */
    private var mStats: JSONObject? = null
    private val mAppVersion: String = appVersion
    private val mAppVersionCode: Int = appVersionCode
    private val mAccountSource: AccountSource = accountSource
    private val mClock: Clock = clock
    private val mExecutor: ExecutorService = Executors.newSingleThreadExecutor { runnable ->
        val thread = Thread(runnable, "PlayerFailureLog")
        thread.isDaemon = true
        thread
    }
    /**
     * By signature (see PlayerFailure#getSignature). Used on mExecutor only.
     */
    private val mRepeats: MutableMap<String, Repeat> = HashMap()
    /**
     * The file was checked to end with a whole line (see append). Used on mExecutor only.
     */
    private var mIsTailChecked = false

    fun interface Clock {
        fun now(): Long
    }

    fun interface AccountSource {
        /**
         * Of the account in use, see DebuggingData#getAccountNumber
         */
        fun getAccountNumber(): Int
    }

    /**
     * Of a failure written in the last minute
     */
    private class Repeat(var writtenTs: Long) {
        var count = 0
        var last: JSONObject? = null
        /**
         * Of the last one, built when it happened (see #write)
         */
        var lastState: JSONObject? = null
    }

    /**
     * Where the device was at (see DeviceCapabilities#buildState): built in the background as each failure is written, a repeat's
     * too, whose last is written when its minute is over
     */
    fun interface StateSource {
        fun build(): JSONObject
    }

    /**
     * Stamped with the time, the app version and the account in use, then written in the background
     */
    fun record(failure: PlayerFailure) {
        val ts = if (failure.getTs() > 0) failure.getTs() else mClock.now()
        val json = failure.toJson(ts, mAppVersion, mAppVersionCode, mAccountSource.getAccountNumber())
        val signature = failure.getSignature()
        val state = failure.getStateSource()

        mExecutor.execute { write(signature, ts, json, state) }
    }

    /**
     * Written before it returns, with the repeats not written yet: the app is about to die (a crash)
     */
    fun recordNow(failure: PlayerFailure) {
        val ts = if (failure.getTs() > 0) failure.getTs() else mClock.now()
        val json = failure.toJson(ts, mAppVersion, mAppVersionCode, mAccountSource.getAccountNumber())

        synchronized(this) {
            flushRepeats(ts, true)
            addState(json, failure.getStateSource())
            append(json)
        }
    }

    /**
     * The repeats not written yet are written: the app goes to the background, where it may be killed
     */
    fun flush() {
        mExecutor.execute { flushRepeats(mClock.now(), true) }
    }

    /**
     * The formats tried for the video since the session started (see FormatAttempts#end)
     *
     * @param isNow written before it returns: the app is about to die
     */
    fun recordFormats(videoId: String, sessionStart: Long, formats: JSONObject, isNow: Boolean) {
        val json = JSONObject()

        try {
            json.put("ts", mClock.now())
            json.put("kind", KIND_FORMATS)
            json.put("videoId", videoId)
            json.put("sessionStart", sessionStart)
            json.put("formats", formats)
        } catch (e: JSONException) {
            throw IllegalStateException(e)
        }

        if (isNow) {
            append(json)
        } else {
            mExecutor.execute { append(json) }
        }
    }

    fun now(): Long {
        return mClock.now()
    }

    /**
     * A format tried played, worked or failed (see FormatAttempts): counted by its video and audio
     *
     * @param video e.g. "vp9 1080p30", null when it had none
     * @param audio e.g. "opus", null when it had none
     */
    fun countPlayback(video: String?, audio: String?, videoStatus: String?, audioStatus: String?, playedMs: Long) {
        countPlayback(video, audio, 1, playedMs,
            `is`(videoStatus, FormatAttempts.STATUS_WORKED), `is`(videoStatus, FormatAttempts.STATUS_FAILED),
            `is`(audioStatus, FormatAttempts.STATUS_WORKED), `is`(audioStatus, FormatAttempts.STATUS_FAILED),
            `is`(audioStatus, FormatAttempts.STATUS_SILENT))
    }

    /**
     * Added to the counts of the video and audio as given: a playback counted before (see FormatAttempts#flush) adds what changed
     * since, with no play more (0), and its statuses moved (-1 for the one it had). A silent audio (see FormatAttempts#STATUS_SILENT)
     * is counted as audioSilent, apart from audioFailed.
     */
    fun countPlayback(video: String?, audio: String?, plays: Int, playedMs: Long, videoWorked: Int, videoFailed: Int,
                      audioWorked: Int, audioFailed: Int, audioSilent: Int) {
        mExecutor.execute {
            try {
                val stats = getStats()
                val formats = stats.getJSONObject("formats")
                val key = "$video | $audio"
                var entry = formats.optJSONObject(key)

                if (entry == null) {
                    // Of a playback not counted at first (see MAX_STATS_FORMATS): nothing to add to
                    if (plays <= 0 || formats.length() >= MAX_STATS_FORMATS) {
                        return@execute // Kept for the ones counted first: they're the device's usual ones
                    }

                    entry = JSONObject()
                    entry.put("video", video ?: JSONObject.NULL)
                    entry.put("audio", audio ?: JSONObject.NULL)
                    formats.put(key, entry)
                }

                increment(entry, "plays", plays.toLong())
                increment(entry, "playedMs", playedMs)
                increment(entry, "videoWorked", videoWorked.toLong())
                increment(entry, "videoFailed", videoFailed.toLong())
                increment(entry, "audioWorked", audioWorked.toLong())
                increment(entry, "audioFailed", audioFailed.toLong())
                increment(entry, "audioSilent", audioSilent.toLong())

                writeStats(stats)
            } catch (e: JSONException) {
                android.util.Log.e(TAG, "Can't count the playback: " + e.message)
            }
        }
    }

    /**
     * {"since": ms, "formats": [{"video", "audio", "plays", "playedMs", "videoWorked", …}, …]}, most played first. Blocks: not on
     * the main thread.
     */
    fun readStats(): JSONObject {
        try {
            return mExecutor.submit(Callable {
                val stats = getStats()
                val formats = ArrayList<JSONObject>()
                val byKey = stats.getJSONObject("formats")

                val keys = byKey.keys()

                while (keys.hasNext()) {
                    formats.add(JSONObject(byKey.getJSONObject(keys.next()).toString()))
                }

                formats.sortWith(Comparator<JSONObject> { a, b -> java.lang.Long.compare(b.optLong("plays"), a.optLong("plays")) })

                val result = JSONObject()
                result.put("since", stats.optLong("since"))
                result.put("formats", JSONArray(formats))
                result
            }).get()
        } catch (e: ExecutionException) {
            throw IllegalStateException(e.cause)
        } catch (e: InterruptedException) {
            Thread.currentThread().interrupt()
            throw IllegalStateException(e)
        }
    }

    @Throws(JSONException::class)
    private fun getStats(): JSONObject {
        val cached = mStats

        if (cached != null) {
            return cached
        }

        if (mStatsFile.exists()) {
            try {
                BufferedReader(InputStreamReader(FileInputStream(mStatsFile), StandardCharsets.UTF_8)).use { reader ->
                    val text = StringBuilder()
                    var line = reader.readLine()

                    while (line != null) {
                        text.append(line)
                        line = reader.readLine()
                    }

                    mStats = JSONObject(text.toString())
                }
            } catch (e: IOException) {
                // Unreadable: counted again from now
                mStats = null
            } catch (e: JSONException) {
                // Unreadable: counted again from now
                mStats = null
            }
        }

        val stats = mStats

        if (stats != null && stats.has("formats")) {
            return stats
        }

        val created = JSONObject()
        created.put("since", mClock.now())
        created.put("formats", JSONObject())
        mStats = created

        return created
    }

    /**
     * Whole or not at all: a kill while writing leaves the last one
     */
    private fun writeStats(stats: JSONObject) {
        val dir = mStatsFile.parentFile

        if (dir != null && !dir.isDirectory && !dir.mkdirs()) {
            return
        }

        val temp = File(dir, STATS + ".tmp")

        try {
            FileOutputStream(temp).use { out ->
                out.write(stats.toString().toByteArray(StandardCharsets.UTF_8))
            }
        } catch (e: IOException) {
            android.util.Log.e(TAG, "Can't write " + temp + ": " + e.message)
            return
        }

        if (!temp.renameTo(mStatsFile)) {
            android.util.Log.e(TAG, "Can't replace " + mStatsFile)
        }
    }

    /**
     * Oldest first. Each failure's formats end with the last one tried for its video (see FormatAttempts). Blocks till the ones
     * recorded before are written: not on the main thread.
     */
    fun readAll(): List<JSONObject> {
        try {
            return mExecutor.submit(Callable {
                flushRepeats(mClock.now(), true)
                read()
            }).get()
        } catch (e: ExecutionException) {
            throw IllegalStateException(e.cause)
        } catch (e: InterruptedException) {
            Thread.currentThread().interrupt()
            throw IllegalStateException(e)
        }
    }

    @Synchronized
    private fun write(signature: String, ts: Long, json: JSONObject, state: StateSource?) {
        flushRepeats(ts, false)

        val repeat = mRepeats[signature]

        if (repeat != null) {
            repeat.count++
            repeat.last = json
            // Now, where the device is at when it happened: built when its minute is written, it was minutes late (KKSJMSQX #2: a
            // stall's state from 312 s after it, with the display mode and the heap of then)
            repeat.lastState = buildState(state)
            return
        }

        addState(json, state)
        append(json)
        mRepeats[signature] = Repeat(ts)
    }

    /**
     * The repeats of the failures whose minute is over (all of them when forced) are written: the last one, with the count of
     * the ones before it
     */
    @Synchronized
    private fun flushRepeats(now: Long, force: Boolean) {
        val iterator = mRepeats.values.iterator()

        while (iterator.hasNext()) {
            val repeat = iterator.next()
            val isOver = now - repeat.writtenTs >= REPEAT_WINDOW_MS

            if (!isOver && !force) {
                continue
            }

            if (repeat.count > 0) {
                try {
                    repeat.last!!.put("repeats", repeat.count - 1)
                } catch (e: JSONException) {
                    throw IllegalStateException(e)
                }

                putState(repeat.last!!, repeat.lastState)
                append(repeat.last!!)
            }

            if (isOver) {
                iterator.remove()
            } else if (repeat.count > 0) {
                // Its minute goes on from the line just written
                repeat.writtenTs = repeat.last!!.optLong("ts", now)
                repeat.count = 0
                repeat.last = null
                repeat.lastState = null
            }
        }
    }

    @Synchronized
    private fun append(json: JSONObject) {
        var line = json.toString()
        android.util.Log.e(TAG, line) // for adb users

        val dir = mCurrent.parentFile

        if (dir != null && !dir.isDirectory && !dir.mkdirs()) {
            android.util.Log.e(TAG, "Can't create " + dir)
            return
        }

        if (mCurrent.length() >= MAX_FILE_BYTES) {
            // The oldest half goes
            if ((mPrevious.exists() && !mPrevious.delete()) || !mCurrent.renameTo(mPrevious)) {
                android.util.Log.e(TAG, "Can't rotate " + mCurrent)
            }
        }

        // A line cut short by a kill would take this one with it
        if (!mIsTailChecked) {
            mIsTailChecked = true

            if (!endsWithNewLine(mCurrent)) {
                line = "\n$line"
            }
        }

        // Written right away: kept even if the app is killed next
        try {
            FileOutputStream(mCurrent, true).use { out ->
                out.write((line + "\n").toByteArray(StandardCharsets.UTF_8))
                out.flush()
            }
        } catch (e: IOException) {
            android.util.Log.e(TAG, "Can't write " + mCurrent + ": " + e.message)
        }
    }

    @Synchronized
    private fun read(): List<JSONObject> {
        val result = ArrayList<JSONObject>()

        readFile(mPrevious, result)
        readFile(mCurrent, result)

        // A line of repeats is written when their minute is over: by then, others may follow the one it's of
        result.sortWith(Comparator<JSONObject> { a, b -> java.lang.Long.compare(a.optLong("ts"), b.optLong("ts")) })

        return mergeFormats(result)
    }

    companion object {
        private const val TAG = "PlayerFailure"
        const val DIR = "player_failures"
        const val CURRENT = "failures.jsonl"
        const val PREVIOUS = "failures.1.jsonl"
        /**
         * How the formats played, the failures or not (see #countPlayback)
         */
        const val STATS = "stats.json"
        private const val MAX_STATS_FORMATS = 100
        const val MAX_FILE_BYTES = 512 * 1024L
        const val REPEAT_WINDOW_MS = 60_000L
        /**
         * Not a failure: the formats tried for a video after its last failure (see FormatAttempts), merged into its failures when read
         */
        const val KIND_FORMATS = "formats"

        @SuppressLint("StaticFieldLeak")
        private var sInstance: PlayerFailureLog? = null

        @JvmStatic
        @Synchronized
        fun instance(context: Context): PlayerFailureLog {
            val existing = sInstance

            if (existing != null) {
                return existing
            }

            val appContext = context.applicationContext
            val versionName = AppInfoHelpers.getAppVersionName(appContext)
            val instance = PlayerFailureLog(File(appContext.filesDir, DIR), versionName ?: "unknown",
                AppInfoHelpers.getAppVersionCode(appContext), AccountSource { DebuggingData.instance(appContext).getAccountNumber() },
                Clock { System.currentTimeMillis() })
            sInstance = instance

            return instance
        }

        /**
         * The one [instance] returns: in the directory, of the account 1, null for the app's own again
         */
        @JvmStatic
        @VisibleForTesting
        fun useForTesting(dir: File?): PlayerFailureLog? {
            sInstance = if (dir != null) PlayerFailureLog(dir, "test", 1, AccountSource { 1 }, Clock { System.currentTimeMillis() }) else null

            return sInstance
        }

        private fun addState(json: JSONObject, state: StateSource?) {
            putState(json, buildState(state))
        }

        /**
         * Null when there's none, or it can't be built: written without it
         */
        private fun buildState(state: StateSource?): JSONObject? {
            if (state == null) {
                return null
            }

            try {
                return state.build()
            } catch (e: RuntimeException) {
                return null
            }
        }

        private fun putState(json: JSONObject, state: JSONObject?) {
            if (state == null) {
                return
            }

            try {
                json.put("state", state)
            } catch (e: JSONException) {
                // Written without it
            }
        }

        /**
         * 1 for the status, 0 otherwise
         */
        @JvmStatic
        fun `is`(status: String?, expected: String): Int {
            return if (expected == status) 1 else 0
        }

        @Throws(JSONException::class)
        private fun increment(entry: JSONObject, name: String, by: Long) {
            entry.put(name, entry.optLong(name) + by)
        }

        /**
         * The formats a video tried go to its failures of that session (the last ones written win), and their lines are left out
         */
        private fun mergeFormats(events: List<JSONObject>): List<JSONObject> {
            val result = ArrayList<JSONObject>()

            for (event in events) {
                if (KIND_FORMATS != event.optString("kind")) {
                    result.add(event)
                    continue
                }

                val videoId = event.optString("videoId", null)
                val formats = event.optJSONObject("formats")
                val sessionStart = event.optLong("sessionStart")

                if (videoId == null || formats == null) {
                    continue
                }

                // Its session's failures before it (an earlier session's: the app was killed before its formats were written)
                for (failure in result) {
                    if (videoId != failure.optString("videoId", null) || failure.optLong("ts") < sessionStart) {
                        continue
                    }

                    try {
                        var target = failure.optJSONObject("formats")

                        if (target == null) {
                            target = JSONObject()
                            failure.put("formats", target)
                        }

                        // What was asked for is the same, whether it worked is known better now
                        target.put("requested", formats.opt("requested"))
                        target.put("attempted", formats.opt("attempted"))
                        target.put("final", formats.opt("final"))
                        target.put("offered", formats.opt("offered"))
                    } catch (e: JSONException) {
                        throw IllegalStateException(e)
                    }
                }
            }

            return result
        }

        private fun endsWithNewLine(file: File): Boolean {
            if (file.length() == 0L) {
                return true
            }

            try {
                RandomAccessFile(file, "r").use { raf ->
                    raf.seek(file.length() - 1)
                    return raf.read() == '\n'.code
                }
            } catch (e: IOException) {
                return true
            }
        }

        private fun readFile(file: File, result: MutableList<JSONObject>) {
            if (!file.exists()) {
                return
            }

            try {
                BufferedReader(InputStreamReader(FileInputStream(file), StandardCharsets.UTF_8)).use { reader ->
                    var line = reader.readLine()

                    while (line != null) {
                        if (line.isNotEmpty()) {
                            try {
                                result.add(JSONObject(line))
                            } catch (e: JSONException) {
                                // Cut short: the app was killed while writing it
                            }
                        }

                        line = reader.readLine()
                    }
                }
            } catch (e: IOException) {
                android.util.Log.e(TAG, "Can't read " + file + ": " + e.message)
            }
        }
    }
}
