package com.campsite1191.cove.smartyoutubetv2.common.diagnostics

import android.annotation.SuppressLint
import android.content.Context

import androidx.annotation.VisibleForTesting

import com.campsite1191.cove.smartyoutubetv2.common.prefs.DebuggingData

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
import java.util.concurrent.Callable
import java.util.concurrent.ExecutionException
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

/**
 * The starts of videos (see VideoStarts), kept over app restarts and updates for Submit data: the last [MAX_STARTS], as JSON
 * Lines next to the player failures. Read and written on a thread of its own, in the order recorded.
 */
class VideoStartLog @VisibleForTesting internal constructor(dir: File, private val mAccountSource: PlayerFailureLog.AccountSource) {
    private val mFile = File(dir, FILE)

    private val mExecutor: ExecutorService = Executors.newSingleThreadExecutor { runnable ->
        val thread = Thread(runnable, "VideoStartLog")
        thread.isDaemon = true
        thread
    }

    /**
     * In the file, -1 till it's read. Used on mExecutor only.
     */
    private var mLines = -1

    @VisibleForTesting
    internal constructor(dir: File) : this(dir, PlayerFailureLog.AccountSource { 1 })

    /**
     * Stamped with the account in use (see DebuggingData#getAccountNumber), then written in the background
     */
    fun record(start: VideoStart) {
        val json = start.toJson()

        try {
            json.put("account", mAccountSource.getAccountNumber())
        } catch (e: JSONException) {
            throw IllegalStateException(e)
        }

        val line = json.toString()

        mExecutor.execute { append(line) }
    }

    /**
     * To the start of that time, recorded before. Written in the background.
     */
    fun addFrames(ts: Long, frames: JSONObject) {
        mExecutor.execute { put(ts, "frames", frames) }
    }

    /**
     * To the start of that time, recorded before: how its play went on (see Plays). Told again as it goes on, the last one stands.
     * Written in the background.
     */
    fun addPlay(ts: Long, play: JSONObject) {
        mExecutor.execute { put(ts, "play", play) }
    }

    /**
     * Oldest first. Blocks till the ones recorded before are written: not on the main thread.
     */
    fun readAll(): List<JSONObject> {
        try {
            return mExecutor.submit(Callable { read() }).get()
        } catch (e: ExecutionException) {
            throw IllegalStateException(e.cause)
        } catch (e: InterruptedException) {
            Thread.currentThread().interrupt()
            throw IllegalStateException(e)
        }
    }

    private fun append(line: String) {
        var isTailCut = false

        if (mLines < 0) {
            mLines = readLines().size
            isTailCut = isTailCut()
        }

        val dir = mFile.parentFile

        if (dir != null && !dir.isDirectory && !dir.mkdirs()) {
            return
        }

        try {
            FileOutputStream(mFile, true).use { out ->
                // A line cut by a kill while writing is ended, not joined to this one
                out.write(((if (isTailCut) "\n" else "") + line + "\n").toByteArray(StandardCharsets.UTF_8))
                mLines++
            }
        } catch (e: IOException) {
            android.util.Log.e(TAG, "Can't write " + mFile + ": " + e.message)
            return
        }

        if (mLines > MAX_LINES) {
            val lines = readLines()
            rewrite(lines.subList(Math.max(0, lines.size - MAX_STARTS), lines.size))
        }
    }

    /**
     * @param key of what's added to the start of that time, e.g. "frames"
     */
    private fun put(ts: Long, key: String, value: JSONObject) {
        val lines = readLines()

        for (i in lines.indices.reversed()) {
            try {
                val start = JSONObject(lines[i])

                if (start.optLong("ts") == ts) {
                    start.put(key, value)
                    lines[i] = start.toString()
                    rewrite(lines)
                    return
                }
            } catch (e: JSONException) {
                // A line cut by a kill while writing
            }
        }
    }

    private fun isTailCut(): Boolean {
        if (!mFile.exists() || mFile.length() == 0L) {
            return false
        }

        try {
            RandomAccessFile(mFile, "r").use { file ->
                file.seek(file.length() - 1)
                return file.read() != '\n'.code
            }
        } catch (e: IOException) {
            return false
        }
    }

    private fun read(): List<JSONObject> {
        val lines = readLines()
        val result = ArrayList<JSONObject>()

        for (line in lines.subList(Math.max(0, lines.size - MAX_STARTS), lines.size)) {
            try {
                result.add(JSONObject(line))
            } catch (e: JSONException) {
                // A line cut by a kill while writing
            }
        }

        return result
    }

    private fun readLines(): MutableList<String> {
        val result = ArrayList<String>()

        if (!mFile.exists()) {
            return result
        }

        try {
            BufferedReader(InputStreamReader(FileInputStream(mFile), StandardCharsets.UTF_8)).use { reader ->
                var line: String? = reader.readLine()

                while (line != null) {
                    if (line.trim().isNotEmpty()) {
                        result.add(line)
                    }

                    line = reader.readLine()
                }
            }
        } catch (e: IOException) {
            android.util.Log.e(TAG, "Can't read " + mFile + ": " + e.message)
        }

        return result
    }

    /**
     * Whole or not at all: a kill while writing leaves the file as it was
     */
    private fun rewrite(lines: List<String>) {
        val temp = File(mFile.parentFile, FILE + ".tmp")

        try {
            FileOutputStream(temp).use { out ->
                for (line in lines) {
                    out.write((line + "\n").toByteArray(StandardCharsets.UTF_8))
                }
            }
        } catch (e: IOException) {
            android.util.Log.e(TAG, "Can't write " + temp + ": " + e.message)
            return
        }

        if (temp.renameTo(mFile)) {
            mLines = lines.size
        } else {
            android.util.Log.e(TAG, "Can't replace " + mFile)
        }
    }

    companion object {
        private val TAG = VideoStarts.LOG_TAG
        internal const val FILE = "video_starts.jsonl"

        /**
         * Every start is kept: enough for the first of each run (the slow one) to stay among the ones watched since
         */
        internal const val MAX_STARTS = 100

        /**
         * Past it, the oldest are dropped down to MAX_STARTS: the file isn't rewritten for each one
         */
        internal const val MAX_LINES = MAX_STARTS + 20

        @SuppressLint("StaticFieldLeak")
        private var sInstance: VideoStartLog? = null

        @JvmStatic
        @Synchronized
        fun instance(context: Context): VideoStartLog {
            if (sInstance == null) {
                val appContext = context.applicationContext
                sInstance = VideoStartLog(File(appContext.filesDir, PlayerFailureLog.DIR),
                    PlayerFailureLog.AccountSource { DebuggingData.instance(appContext).getAccountNumber() })
            }

            return sInstance!!
        }

        /**
         * The one [instance] returns: in the directory, of the account 1, null for the app's own again
         */
        @VisibleForTesting
        @JvmStatic
        fun useForTesting(dir: File?): VideoStartLog? {
            sInstance = if (dir != null) VideoStartLog(dir) else null

            return sInstance
        }
    }
}
