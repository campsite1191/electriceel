package com.campsite1191.cove.smartyoutubetv2.common.diagnostics

import android.content.Context

import androidx.annotation.Nullable
import androidx.annotation.VisibleForTesting

import com.campsite1191.cove.googlecommon.common.helpers.RetrofitHelper
import com.campsite1191.cove.sharedutils.okhttp.OkHttpManager
import com.campsite1191.cove.sharedutils.rx.RxHelper
import com.campsite1191.cove.smartyoutubetv2.common.R
import com.campsite1191.cove.smartyoutubetv2.common.prefs.DebuggingData
import com.campsite1191.cove.smartyoutubetv2.common.utils.ErrorMessages

import org.json.JSONException
import org.json.JSONObject

import java.io.ByteArrayOutputStream
import java.io.IOException
import java.nio.charset.StandardCharsets
import java.util.ArrayList
import java.util.Collections
import java.util.concurrent.Callable
import java.util.zip.GZIPOutputStream

import io.reactivex.Observable
import io.reactivex.ObservableOnSubscribe
import okhttp3.MediaType
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

/**
 * Sends the [DiagnosticsReport] to the diagnostics server, gzipped, with the app's own network settings (DNS, IPv6, proxy)
 */
object DataSubmitter {
    private val JSON: MediaType = "application/json; charset=utf-8".toMediaType()

    /**
     * Refused by the server: why, e.g. "HTTP 413"
     */
    class SubmitException internal constructor(@JvmField val code: Int, message: String) : IOException(message)

    /**
     * The player failures, the video starts and the YouTube Data API requests recorded since the last submission: the ones sent before
     * stay in the logs, but aren't sent again
     */
    class Unsent private constructor(
        /**
         * Oldest first
         */
        @JvmField
        val failures: List<JSONObject>,
        @JvmField
        val videoStarts: List<JSONObject>,
        @JvmField
        val dataApiCalls: List<JSONObject>,
        /**
         * Of the newest of each, the last submission's when none is newer: where the next submission starts from
         */
        @JvmField
        internal val newestFailureTs: Long,
        @JvmField
        internal val newestStartTs: Long,
        @JvmField
        internal val newestDataApiCallTs: Long
    ) {
        companion object {
            /**
             * Blocks till the logs are read: not on the main thread
             */
            @JvmStatic
            fun read(context: Context): Unsent {
                val debuggingData = DebuggingData.instance(context)

                return read(
                    PlayerFailureLog.instance(context).readAll(), debuggingData.getLastSubmittedFailureTs(),
                    VideoStartLog.instance(context).readAll(), debuggingData.getLastSubmittedStartTs(),
                    DataApiCallLog.instance(context).readAll(), debuggingData.getLastSubmittedDataApiCallTs(), System.currentTimeMillis()
                )
            }

            /**
             * With no Data API requests
             */
            @VisibleForTesting
            @JvmStatic
            internal fun read(allFailures: List<JSONObject>, lastFailureTs: Long, allStarts: List<JSONObject>, lastStartTs: Long,
                              nowMs: Long): Unsent {
                return read(allFailures, lastFailureTs, allStarts, lastStartTs, Collections.emptyList(), 0, nowMs)
            }

            @VisibleForTesting
            @JvmStatic
            internal fun read(allFailures: List<JSONObject>, lastFailureTs: Long, allStarts: List<JSONObject>, lastStartTs: Long,
                              allCalls: List<JSONObject>, lastCallTs: Long, nowMs: Long): Unsent {
                val failures = ArrayList<JSONObject>()
                val starts = ArrayList<JSONObject>()
                val calls = ArrayList<JSONObject>()

                return Unsent(failures, starts, calls, after(allFailures, lastFailureTs, nowMs, failures),
                    after(allStarts, lastStartTs, nowMs, starts), after(allCalls, lastCallTs, nowMs, calls))
            }

            /**
             * The ones newer than the last submission's newest. A clock set back since then (it was ahead) would hold back every
             * one after it till it caught up: they're all sent again instead.
             *
             * @return the time of the newest
             */
            private fun after(all: List<JSONObject>, lastTs: Long, nowMs: Long, result: MutableList<JSONObject>): Long {
                val cutoff = if (lastTs > nowMs) 0L else lastTs
                var newest = cutoff

                for (item in all) {
                    val ts = item.optLong("ts")

                    if (ts > cutoff) {
                        result.add(item)
                        newest = Math.max(newest, ts)
                    }
                }

                return newest
            }
        }
    }

    private val TAG = DataSubmitter::class.java.simpleName

    /**
     * Built and sent in the background. Emits the submission's ID, or completes with none when nothing was recorded since the last
     * submission (see #submitIfAnyRecorded).
     */
    @JvmStatic
    fun submitObserve(context: Context): Observable<String> {
        val appContext = context.applicationContext

        // Not fromCallable: a null from it is an error ("fromNullable result is null"), and nothing to send isn't one
        return RxHelper.create(ObservableOnSubscribe<String> { emitter ->
            val id = submitIfAnyRecorded(appContext)

            if (id != null) {
                emitter.onNext(id)
            }

            emitter.onComplete()
        })
    }

    /**
     * What would be sent now, readable (see the Debugging panel's Preview data)
     */
    @JvmStatic
    fun previewObserve(context: Context): Observable<String> {
        val appContext = context.applicationContext

        return RxHelper.fromCallable(Callable {
            val unsent = Unsent.read(appContext)
            val report = DiagnosticsReport.build(appContext, unsent.failures, unsent.videoStarts, unsent.dataApiCalls)
            report.toString(1)
        })
    }

    /**
     * One at a time: two submissions can run together, and the second is to see what the first sent
     *
     * @param onlyIfNew nothing is sent, and null returned, when no failure was recorded since the last submission
     */
    @Nullable
    @JvmStatic
    @Synchronized
    @Throws(IOException::class)
    internal fun submit(context: Context, onlyIfNew: Boolean): String? {
        val unsent = Unsent.read(context)

        // Not the unsent ones: with the clock set back since the last submission they're all of them, every time
        if (onlyIfNew && unsent.newestFailureTs <= DebuggingData.instance(context).getLastSubmittedFailureTs()) {
            return null
        }

        return send(context, unsent)
    }

    /**
     * Nothing is sent, and null returned, when neither a failure nor a video start was recorded since the last submission: sent again,
     * the same device data made a submission with nothing else in it (96SN9J99, 1 s after J9T6DZWN). The first one is always sent:
     * the device and its settings are what it has to tell. With the clock set back since the last submission, they're all unsent.
     * Data API requests alone don't make one: a key's Home lookups would send one on every start. They go with the next.
     */
    @Nullable
    @JvmStatic
    @Synchronized
    @Throws(IOException::class)
    internal fun submitIfAnyRecorded(context: Context): String? {
        val unsent = Unsent.read(context)

        if (unsent.failures.isEmpty() && unsent.videoStarts.isEmpty() && DebuggingData.instance(context).getLastSubmissionId() != null) {
            return null
        }

        return send(context, unsent)
    }

    @Throws(IOException::class)
    private fun send(context: Context, unsent: Unsent): String {
        val id = submit(context.getString(R.string.submit_data_url),
            DiagnosticsReport.build(context, unsent.failures, unsent.videoStarts, unsent.dataApiCalls))
        val debuggingData = DebuggingData.instance(context)
        debuggingData.setLastSubmission(id, unsent.newestFailureTs, unsent.newestStartTs, System.currentTimeMillis())
        debuggingData.setLastSubmittedDataApiCallTs(unsent.newestDataApiCallTs)

        return id
    }

    @JvmStatic
    @Throws(IOException::class)
    internal fun submit(url: String, report: JSONObject): String {
        val request = Request.Builder()
            .url(url)
            .header("Content-Encoding", "gzip")
            .post(gzip(report.toString()).toRequestBody(JSON))
            .build()

        var code = 0
        var text = ""

        try {
            OkHttpManager.instance().client.newCall(request).execute().use { response ->
                val body = response.body
                text = body?.string() ?: ""
                code = response.code
            }
        } catch (e: IOException) {
            // With the request's URL: what the user is told names the server, e.g. "timed out (electriceel-data.cygnusx-1.org)"
            throw ErrorMessages.withRequest(e, request.url)
        }

        // The server's host follows each (see ErrorMessages#describe)
        val host = request.url.host

        if (code < 200 || code >= 300) {
            throw SubmitException(code, RetrofitHelper.withHost("HTTP " + code + errorOf(text), host))
        }

        val id: String

        try {
            id = JSONObject(text).optString("id", "")
        } catch (e: JSONException) {
            throw IOException(RetrofitHelper.withHost("Invalid response", host), e)
        }

        if (id.isEmpty()) {
            throw IOException(RetrofitHelper.withHost("No ID in the response", host))
        }

        return id
    }

    private fun errorOf(responseText: String): String {
        try {
            val error = JSONObject(responseText).optString("error", "")
            return if (error.isEmpty()) "" else ": " + error
        } catch (e: JSONException) {
            return ""
        }
    }

    @JvmStatic
    @Throws(IOException::class)
    internal fun gzip(text: String): ByteArray {
        val bytes = ByteArrayOutputStream()

        GZIPOutputStream(bytes).use { gzip ->
            gzip.write(text.toByteArray(StandardCharsets.UTF_8))
        }

        return bytes.toByteArray()
    }
}
