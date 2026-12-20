package com.campsite1191.cove.smartyoutubetv2.common.diagnostics

import android.annotation.SuppressLint
import android.content.Context
import android.util.Log

import androidx.annotation.VisibleForTesting

import com.campsite1191.cove.youtubeapi.videocategory.DataApiCalls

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
import java.text.SimpleDateFormat
import java.util.ArrayList
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.Callable
import java.util.concurrent.ExecutionException
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.regex.Pattern

/**
 * The YouTube Data API requests made with the user's own key (see DataApiCalls), the ones that worked and the ones that didn't, kept over
 * app restarts and updates for Submit data: JSON Lines next to the player failures. The last [MAX_OK] that worked and the last
 * [MAX_FAILED] that didn't are kept apart, so a busy Home's lookups don't push the failures out. Written on a thread of its own,
 * in the order made.<br/>
 * Never the key nor the video ids: a request's URL is without its query. Before, nothing told whether a user had a key nor whether its
 * lookups worked: the 591 submissions analyzed by 2026-12-15 had no trace of them.
 */
class DataApiCallLog @VisibleForTesting internal constructor(dir: File) {
    private val mFile: File = File(dir, FILE)
    private val mExecutor: ExecutorService = Executors.newSingleThreadExecutor { runnable ->
        val thread = Thread(runnable, "DataApiCallLog")
        thread.isDaemon = true
        thread
    }

    /**
     * In the file, -1 till it's read. Used on mExecutor only.
     */
    private var mLines = -1

    /**
     * Made into text here, on the request's thread, then written in the background
     */
    fun record(call: DataApiCalls.Call) {
        val line = toJson(call).toString()

        mExecutor.execute { append(line) }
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
            Log.e(TAG, "Can't write " + mFile + ": " + e.message)
            return
        }

        if (mLines > MAX_LINES) {
            rewrite(trim(readLines()))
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

    /**
     * As trimmed: the file has more between its trims
     */
    private fun read(): List<JSONObject> {
        val result = ArrayList<JSONObject>()

        for (line in trim(readLines())) {
            try {
                result.add(JSONObject(line))
            } catch (e: JSONException) {
                // A line cut by a kill while writing
            }
        }

        return result
    }

    private fun readLines(): List<String> {
        val result = ArrayList<String>()

        if (!mFile.exists()) {
            return result
        }

        try {
            BufferedReader(InputStreamReader(FileInputStream(mFile), StandardCharsets.UTF_8)).use { reader ->
                while (true) {
                    val line = reader.readLine() ?: break

                    if (line.trim().isNotEmpty()) {
                        result.add(line)
                    }
                }
            }
        } catch (e: IOException) {
            Log.e(TAG, "Can't read " + mFile + ": " + e.message)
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
            Log.e(TAG, "Can't write " + temp + ": " + e.message)
            return
        }

        if (temp.renameTo(mFile)) {
            mLines = lines.size
        } else {
            Log.e(TAG, "Can't replace " + mFile)
        }
    }

    companion object {
        private const val TAG = "DataApiCallLog"
        internal const val FILE = "data_api_calls.jsonl"
        internal const val MAX_OK = 100
        internal const val MAX_FAILED = 100

        /**
         * Past it, each kind is cut to its last ones: the file isn't rewritten for each request
         */
        internal const val MAX_LINES = MAX_OK + MAX_FAILED + 40

        /**
         * Of an error's text, at most: Google's messages are a sentence or three (its API not enabled is 326 characters scrubbed)
         */
        internal const val MAX_ERROR_CHARS = 500

        /**
         * Of the host at the end of an error's text, at most (see RetrofitHelper#withHost): a cut keeps it
         */
        private const val MAX_HOST_CHARS = 100

        /**
         * The number of the user's Google Cloud project, in Google's message of an API not enabled ("YouTube Data API v3 has not been used in
         * project 123456789012 before or it is disabled"): it's the user's own
         */
        private val PROJECT_NUMBER = Pattern.compile("(?i)\\b(project )\\d+")

        @SuppressLint("StaticFieldLeak")
        private var sInstance: DataApiCallLog? = null

        @JvmStatic
        @Synchronized
        fun instance(context: Context): DataApiCallLog {
            if (sInstance == null) {
                val appContext = context.applicationContext
                sInstance = DataApiCallLog(File(appContext.filesDir, PlayerFailureLog.DIR))
            }

            return sInstance!!
        }

        /**
         * The one [instance] returns: in the directory, null for the app's own again
         */
        @VisibleForTesting
        @JvmStatic
        fun useForTesting(dir: File?): DataApiCallLog? {
            sInstance = if (dir != null) DataApiCallLog(dir) else null

            return sInstance
        }

        /**
         * Each request made from now on is kept (see DataApiCalls): from the app's start, Home's category lookups come before any video
         */
        @JvmStatic
        fun init(context: Context) {
            val appContext = context.applicationContext
            DataApiCalls.setListener { call -> instance(appContext).record(call) }
        }

        @VisibleForTesting
        @JvmStatic
        internal fun toJson(call: DataApiCalls.Call): JSONObject {
            val result = JSONObject()

            try {
                result.put("ts", call.ts)
                result.put("time", formatUtc(call.ts))
                result.put("purpose", call.purpose)
                result.put("url", call.url)
                result.put("ids", call.ids)
                result.put("ms", call.ms)
                result.put("result", call.result)

                if (call.code >= 0) {
                    result.put("code", call.code)
                }

                if (call.items >= 0) {
                    result.put("items", call.items)
                }

                putOpt(result, "reason", call.reason)
                putOpt(result, "error", scrubError(call.error))
                putOpt(result, "connectionError", call.connectionError)

                if (call.isLate) {
                    result.put("late", true)
                }
            } catch (e: JSONException) {
                throw IllegalStateException(e)
            }

            return result
        }

        private fun scrubError(error: String?): String? {
            var result = Scrubber.scrub(error) ?: return null

            result = PROJECT_NUMBER.matcher(result).replaceAll("\$1<number>")

            if (result.length <= MAX_ERROR_CHARS) {
                return result
            }

            // The server's host at its end stays: an error names it, e.g. "… (www.googleapis.com)"
            val hostStart = if (result.endsWith(")")) result.lastIndexOf(" (") else -1
            val host = if (hostStart > 0 && result.length - hostStart <= MAX_HOST_CHARS) result.substring(hostStart) else ""

            return result.substring(0, MAX_ERROR_CHARS - host.length) + "…" + host
        }

        /**
         * The last MAX_OK that worked and the last MAX_FAILED that didn't, in the order made. A line cut by a kill while writing is dropped.
         */
        @VisibleForTesting
        @JvmStatic
        internal fun trim(lines: List<String>): List<String> {
            val keep = BooleanArray(lines.size)
            var ok = 0
            var failed = 0

            for (i in lines.indices.reversed()) {
                val result = try {
                    JSONObject(lines[i]).optString("result")
                } catch (e: JSONException) {
                    continue
                }

                if (if (DataApiCalls.RESULT_OK == result) ok++ < MAX_OK else failed++ < MAX_FAILED) {
                    keep[i] = true
                }
            }

            val result = ArrayList<String>()

            for (i in lines.indices) {
                if (keep[i]) {
                    result.add(lines[i])
                }
            }

            return result
        }

        /**
         * E.g. 2026-12-15T07:31:53.013Z
         */
        private fun formatUtc(ms: Long): String {
            val format = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US)
            format.timeZone = TimeZone.getTimeZone("UTC")

            return format.format(Date(ms))
        }

        @Throws(JSONException::class)
        private fun putOpt(json: JSONObject, name: String, value: Any?) {
            if (value != null) {
                json.put(name, value)
            }
        }
    }
}
