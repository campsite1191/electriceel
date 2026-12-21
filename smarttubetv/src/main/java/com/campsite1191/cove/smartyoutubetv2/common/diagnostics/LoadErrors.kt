package com.campsite1191.cove.smartyoutubetv2.common.diagnostics

import android.os.SystemClock

import androidx.annotation.VisibleForTesting

import androidx.media3.common.C
import androidx.media3.datasource.HttpDataSource.InvalidResponseCodeException
import com.campsite1191.cove.googlecommon.common.helpers.ConnectionErrors
import com.campsite1191.cove.smartyoutubetv2.common.exoplayer.CrawlCutException
import com.campsite1191.cove.smartyoutubetv2.common.utils.ErrorMessages

import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

import java.io.IOException
import java.util.ArrayDeque
import java.util.ArrayList
import java.util.HashSet

/**
 * The player's loads that failed (see AnalyticsListener#onLoadError), whatever its engine. Shown in a start's buffering (see
 * VideoStarts): a failed load and the player's wait before it tried again had no row (S4PGCB6X: 4.4 s with none between the init chunks
 * and the first server backoff). Asked whether it's the connection that fails (see ErrorFixerController#runLongBufferingAction): another
 * client streams from the same servers. Told and read on the main thread.
 */
object LoadErrors {
    /**
     * The last ones: a start only needs the ones since it was prepared
     */
    const val MAX_ERRORS = 8

    private val sErrors = ArrayDeque<LoadError>()

    @VisibleForTesting
    @JvmField
    internal var sClock: VideoStarts.Clock = VideoStarts.Clock { SystemClock.elapsedRealtime() }

    /**
     * When the player was first prepared with a source of the video it has, in the clock's time, -1 for not yet: one failed before is
     * of the video before's source. Not when it was prepared again with the same video (see #onPrepare).
     */
    private var sPreparedMs = -1L

    /**
     * Of the source the player was last prepared with, null for none or one not known
     */
    private var sVideoId: String? = null

    /**
     * When the video last played (see #onPlay), in the clock's time, -1 for not yet
     */
    private var sPlayedMs = -1L

    private class LoadError(
        val startMs: Long,
        val endMs: Long,
        val load: String?,
        val error: String,
        val isConnection: Boolean,
    ) {
        /**
         * What the user is told of it, with its server's host, e.g. "timed out (rr1---sn-a.googlevideo.com)" (see ErrorMessages#describe)
         */
        var told: String? = null
    }

    /**
     * A load failed, in the clock's time. The player tries it again, a while later, or gives up with an error of its own.
     *
     * @param dataType of the load, e.g. C#DATA_TYPE_MEDIA_INITIALIZATION
     * @param trackType of the load, e.g. C#TRACK_TYPE_AUDIO
     */
    @JvmStatic
    @Synchronized
    fun onLoadError(startMs: Long, endMs: Long, dataType: Int, trackType: Int, error: IOException) {
        val loadError = LoadError(startMs, endMs, describeLoad(dataType, trackType), describeError(error), isConnectionError(error))
        loadError.told = if (loadError.isConnection) ErrorMessages.describe(error) else null
        sErrors.addLast(loadError)

        if (sErrors.size > MAX_ERRORS) {
            sErrors.removeFirst()
        }
    }

    /**
     * The player was prepared with a source of a video not known: another one's
     */
    @JvmStatic
    @Synchronized
    fun onPrepare() {
        onPrepare(null)
    }

    /**
     * The player was prepared with a source of the video. The same one again (a reload, the engine restarted, e.g. by the error fixer
     * after a stall) goes on with the loads that failed before it: they're the same video's, on the same connection, and a hang right
     * after the reload had none of its own to go by (see #hasConnectionErrorWithin).
     *
     * @param videoId null when not known: another video's
     */
    @JvmStatic
    @Synchronized
    fun onPrepare(videoId: String?) {
        if (videoId == null || videoId != sVideoId) {
            sPreparedMs = sClock.now()
        }

        sVideoId = videoId
    }

    /**
     * The player plays (see ErrorFixerController#onPlay): a failure of its source after it tells the loads that failed since (see
     * #describeSincePlay)
     */
    @JvmStatic
    @Synchronized
    fun onPlay() {
        sPlayedMs = sClock.now()
    }

    /**
     * For a failure of the player's source: each try of a load that failed since the video last played, or since it was prepared when it
     * hasn't, oldest first, as {load, error, ms (how long the try took), endAgoMs (how long before now it ended)}. ExoPlayer tries a load
     * again after a while: each try is one. R71TW3F4 #1-#13: a read that timed out every 40 s, 13 times, and nothing told which load
     * hung nor how its tries went. Null for none.
     */
    @JvmStatic
    @Synchronized
    fun describeSincePlay(): JSONArray? {
        val sinceMs = Math.max(sPlayedMs, sPreparedMs)
        val now = sClock.now()
        val result = JSONArray()

        try {
            for (error in sErrors) {
                if (error.endMs < sinceMs) {
                    continue
                }

                val item = JSONObject()
                item.put("load", error.load ?: JSONObject.NULL)
                item.put("error", error.error)
                item.put("ms", Math.max(0L, error.endMs - error.startMs))
                item.put("endAgoMs", Math.max(0L, now - error.endMs))
                result.put(item)
            }
        } catch (e: JSONException) {
            throw IllegalStateException(e)
        }

        return if (result.length() > 0) result else null
    }

    /**
     * A load of the video the player has failed on its connection this recently: it didn't connect, its name didn't resolve, or its
     * answer didn't come
     */
    @JvmStatic
    @Synchronized
    fun hasConnectionErrorWithin(windowMs: Long): Boolean {
        val sinceMs = Math.max(sClock.now() - windowMs, sPreparedMs)

        for (error in sErrors) {
            if (error.isConnection && error.endMs >= sinceMs) {
                return true
            }
        }

        return false
    }

    /**
     * The servers whose loads failed for that reason this recently, e.g. ConnectionErrors#NO_ADDRESS: how many, told by host (see
     * LoadError#told). Over the reloads too, not only the source's last one: a reload's host is the one that failed after the last.
     *
     * @param why as ConnectionErrors#describe gives it
     */
    @JvmStatic
    @Synchronized
    fun countHostsFailedWithin(why: String, windowMs: Long): Int {
        val sinceMs = sClock.now() - windowMs
        val hosts = HashSet<String>()

        for (error in sErrors) {
            val host = if (error.endMs >= sinceMs && why == error.error) hostOf(error.told) else null

            if (host != null) {
                hosts.add(host)
            }
        }

        return hosts.size
    }

    /**
     * Of what the user is told of a load's failure, e.g. "name not resolved (rr1---sn-a.googlevideo.com)": its host, null for none
     */
    private fun hostOf(told: String?): String? {
        val open = if (told != null && told.endsWith(")")) told.lastIndexOf('(') else -1

        return if (told != null && open >= 0) told.substring(open + 1, told.length - 1) else null
    }

    /**
     * Of the last load of the video that failed on its connection this recently, what the user is told: why, and its server's host, e.g.
     * "timed out (rr1---sn-a.googlevideo.com)". Null for none.
     */
    @JvmStatic
    @Synchronized
    fun describeLastConnectionError(windowMs: Long): String? {
        val sinceMs = Math.max(sClock.now() - windowMs, sPreparedMs)
        var result: String? = null

        for (error in sErrors) {
            if (error.isConnection && error.endMs >= sinceMs && error.told != null) {
                result = error.told
            }
        }

        return result
    }

    /**
     * The ones that ended between the times, cut to them, as stages of a start's buffering (in the clock's time): e.g. "video chunk,
     * timed out". One that failed at once is a moment.
     */
    @JvmStatic
    @Synchronized
    fun take(fromMs: Long, toMs: Long): List<VideoStart.Stage> {
        val result = ArrayList<VideoStart.Stage>()

        for (error in sErrors) {
            if (error.endMs < fromMs || error.endMs > toMs) {
                continue
            }

            val load = error.load
            val detail = if (load != null) load + ", " + error.error else error.error
            result.add(VideoStart.Stage(VideoStarts.STAGE_LOAD_ERROR, detail, 1, Math.max(error.startMs, fromMs), error.endMs))
        }

        return result
    }

    /**
     * The connection to the server failed, or the answer on it didn't come: the network's or the server's, not what was asked for. Its
     * causes too: the player wraps it (e.g. in an HttpDataSourceException, SABR's in an IllegalStateException). See ConnectionErrors,
     * which the client attempts of a fetch are told by too. Not a response ended for crawling (see CrawlCutDataSource): it answered,
     * slowly, and a stall after it is the slow line's, not an outage (see ErrorFixerController#isConnectionTooSlow).
     */
    @JvmStatic
    fun isConnectionError(error: Throwable?): Boolean {
        return ConnectionErrors.isConnectionError(error) && getCrawlCut(error) == null
    }

    /**
     * The response ended for crawling among it and its causes (see CrawlCutDataSource), null for none
     */
    private fun getCrawlCut(error: Throwable?): CrawlCutException? {
        var cause: Throwable? = error

        while (cause != null) {
            if (cause is CrawlCutException) {
                return cause
            }

            if (cause.cause === cause) {
                break
            }

            cause = cause.cause
        }

        return null
    }

    /**
     * E.g. "timed out", "response code 403", "crawled at 240 kbps (host)" (see CrawlCutDataSource), else the name of its last cause,
     * e.g. "SabrReloadPlayerError"
     */
    @VisibleForTesting
    @JvmStatic
    internal fun describeError(error: Throwable): String {
        // E.g. "crawled at 240 kbps (rr3---sn-test.googlevideo.com)"
        val crawlCut = getCrawlCut(error)

        if (crawlCut != null) {
            return crawlCut.message ?: "null"
        }

        var last: Throwable = error
        var cause: Throwable? = error

        while (cause != null) {
            if (cause is InvalidResponseCodeException) {
                return "response code " + cause.responseCode
            }

            last = cause

            if (cause.cause === cause) {
                break
            }

            cause = cause.cause
        }

        val connection = ConnectionErrors.describe(error)

        return connection ?: last.javaClass.simpleName
    }

    /**
     * E.g. "video init chunk", "audio chunk", "manifest" (see Connections#describeLoad), null for one not known
     */
    private fun describeLoad(dataType: Int, trackType: Int): String? {
        val kind = when (dataType) {
            C.DATA_TYPE_MEDIA_INITIALIZATION -> Connections.LOAD_INIT_CHUNK
            C.DATA_TYPE_MEDIA -> Connections.LOAD_CHUNK
            C.DATA_TYPE_MANIFEST -> return Connections.LOAD_MANIFEST
            else -> return null
        }

        val track: String? = when (trackType) {
            C.TRACK_TYPE_VIDEO -> "video"
            C.TRACK_TYPE_AUDIO -> "audio"
            C.TRACK_TYPE_TEXT -> "subtitle"
            else -> null
        }

        return if (track != null) "$track $kind" else kind
    }

    /**
     * For the error fixer's tests, in another package
     */
    @VisibleForTesting
    @JvmStatic
    fun resetForTesting() {
        resetForTesting(null)
    }

    @VisibleForTesting
    @JvmStatic
    @Synchronized
    internal fun resetForTesting(clock: VideoStarts.Clock?) {
        sErrors.clear()
        sPreparedMs = -1
        sPlayedMs = -1
        sVideoId = null
        sClock = clock ?: VideoStarts.Clock { SystemClock.elapsedRealtime() }
    }
}
