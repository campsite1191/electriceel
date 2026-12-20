package com.campsite1191.cove.smartyoutubetv2.common.diagnostics

import android.content.Context

import androidx.media3.common.Format

import com.campsite1191.cove.smartyoutubetv2.common.BuildConfig
import com.campsite1191.cove.smartyoutubetv2.common.app.models.data.Video
import com.campsite1191.cove.smartyoutubetv2.common.app.models.playback.listener.PlayerEngineEventListener
import com.campsite1191.cove.smartyoutubetv2.common.exoplayer.selector.FormatItem
import com.campsite1191.cove.smartyoutubetv2.common.exoplayer.selector.TrackSelectorUtil
import com.campsite1191.cove.smartyoutubetv2.common.prefs.PlayerData
import com.campsite1191.cove.smartyoutubetv2.common.prefs.PlayerTweaksData
import com.campsite1191.cove.smartyoutubetv2.common.utils.Utils
import com.campsite1191.cove.youtubeapi.videoinfo.V2.ClientAttempts.Attempt

import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

import java.text.SimpleDateFormat
import java.util.ArrayList
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * A player failure and what the app did about it, recorded to [PlayerFailureLog]. Built where the failure is handled and
 * recorded once that's done.
 */
class PlayerFailure private constructor(context: Context, kind: String) {
    private val mContext: Context = context.applicationContext
    private val mKind: String = kind
    private val mActions: MutableList<String> = ArrayList()
    private var mVideoId: String? = null
    private var mIsLive: Boolean? = null
    private var mPositionMs: Long? = null
    private var mDurationMs: Long? = null
    private var mStartedPlaying: Boolean? = null
    /**
     * It happened in a card's preview (the embed player), not the player the user watches (see #embed)
     */
    private var mIsEmbed = false
    private var mError: JSONObject? = null
    private var mErrorClass: String? = null
    private var mErrorMessage: String? = null
    private var mPlayability: JSONObject? = null
    private var mHttp: JSONObject? = null
    private var mHttpCode: Int? = null
    private var mEngineSelected: String? = null
    private var mEngineEffective: String? = null
    private var mClient: String? = null
    private var mProtocol: String? = null
    private var mVideoFormat: String? = null
    private var mAudioFormat: String? = null
    private var mClientAttempts: List<Attempt>? = null
    /**
     * What SABR's server made of the video's poToken (see ProtectionStatuses), when it's recorded
     */
    private var mProtection: JSONArray? = null
    private var mFormats: JSONObject? = null
    /**
     * How it played up to the failure (see FormatAttempts#getPlaying)
     */
    private var mPlaying: JSONObject? = null
    private var mSettings: JSONObject? = null
    private var mDetails: JSONObject? = null
    /**
     * What the player was told and did before it (see PlayerCommands)
     */
    private var mCommands: JSONArray? = null
    private var mTs: Long = 0
    /**
     * Of the process it happened in, -1 when not known (see #withoutState)
     */
    private var mSinceProcessStartMs: Long = -1
    private var mIsStateIncluded = true
    /**
     * Once: a handler may record it early (e.g. before the app restarts), then in its finally
     */
    private var mIsRecorded = false

    val kind: String = mKind

    /**
     * Of the video playing, when there's no Video at hand (e.g. a crash)
     */
    fun videoId(videoId: String?): PlayerFailure {
        mVideoId = videoId

        return this
    }

    /**
     * It happened before it's recorded (e.g. an app exit found on the next start)
     */
    fun at(ts: Long): PlayerFailure {
        mTs = ts

        return this
    }

    fun getTs(): Long = mTs

    fun video(video: Video?): PlayerFailure {
        if (video != null) {
            mVideoId = video.videoId
            mIsLive = video.isLive
        }

        return this
    }

    /**
     * In a card's preview, the embed player: the user doesn't see its errors (see ErrorFixerController#runEngineErrorAction, which
     * closes it), and they would read as the player's own (BVNWJ4GF #1–#5: 503s and a 403 on 360p, a preview)
     */
    fun embed(isEmbed: Boolean): PlayerFailure {
        mIsEmbed = isEmbed

        return this
    }

    fun playback(positionMs: Long, durationMs: Long, startedPlaying: Boolean): PlayerFailure {
        mStartedPlaying = startedPlaying

        return position(positionMs, durationMs)
    }

    fun position(positionMs: Long, durationMs: Long): PlayerFailure {
        mPositionMs = positionMs
        mDurationMs = durationMs

        return this
    }

    fun formats(video: FormatItem?, audio: FormatItem?): PlayerFailure {
        mVideoFormat = describeVideo(video)
        mAudioFormat = describeAudio(audio)

        return this
    }

    /**
     * The YouTube client the formats are from and the way they're played (see the PROTOCOL_ constants)
     */
    fun source(client: String?, protocol: String?): PlayerFailure {
        mClient = client
        mProtocol = protocol

        return this
    }

    /**
     * @param type see PlayerEventListener.ERROR_TYPE_
     */
    fun engineError(type: Int, rendererIndex: Int, error: Throwable?): PlayerFailure {
        this.error(error)

        try {
            mError!!.put("type", getTypeName(type))
            mError!!.put("rendererIndex", rendererIndex)
        } catch (e: JSONException) {
            throw IllegalStateException(e)
        }

        return this
    }

    fun error(error: Throwable?): PlayerFailure {
        mError = JSONObject()

        if (error == null) {
            return this
        }

        mErrorClass = error.javaClass.simpleName
        mErrorMessage = scrub(error.message)
        val causes = JSONArray()
        var root: Throwable = error

        var cause = error.cause
        while (cause != null && cause !== root && causes.length() < MAX_CAUSES) {
            causes.put(cause.javaClass.simpleName + ": " + scrub(cause.message))
            root = cause
            cause = cause.cause
        }

        val stack = JSONArray()
        val frames = root.stackTrace
        putFrames(stack, frames, 0, MAX_STACK_FRAMES)

        // A crash, how it came where it crashed too: the root cause's first frames may all be a library's (53M2PA8E: OkHttp's call
        // cancelled, not what of the app ran it, nor what threw it to the uncaught exception handler)
        if (AppExits.KIND_CRASH == mKind) {
            val rest = frames.size - MAX_STACK_FRAMES

            if (rest > 0) {
                val bottom = Math.min(rest, CRASH_BOTTOM_FRAMES)

                if (rest > bottom) {
                    stack.put("... " + (rest - bottom) + " more")
                }

                putFrames(stack, frames, frames.size - bottom, bottom)
            }

            if (root !== error) {
                stack.put("--- thrown as " + error.javaClass.simpleName)
                putFrames(stack, error.stackTrace, 0, CRASH_OUTER_FRAMES)
            }
        }

        try {
            mError!!.put("class", mErrorClass)
            mError!!.put("message", mErrorMessage ?: JSONObject.NULL)
            mError!!.put("causes", causes)
            mError!!.put("stack", stack)
        } catch (e: JSONException) {
            throw IllegalStateException(e)
        }

        return this
    }

    fun playability(status: String?, reason: String?): PlayerFailure {
        val playability = JSONObject()
        mPlayability = playability

        try {
            playability.put("status", status ?: JSONObject.NULL)
            playability.put("reason", reason ?: JSONObject.NULL)
        } catch (e: JSONException) {
            throw IllegalStateException(e)
        }

        return this
    }

    /**
     * A segment of the track failed with the HTTP code
     *
     * @param track audio, video, text or other (see TrackErrorFixer#trackOf)
     */
    fun http(code: Int, track: String?, failed: Format?): PlayerFailure {
        return http(code, track, null, failed)
    }

    /**
     * @param host of the server's name, only its domain (see #describeHost): null when not known
     */
    fun http(code: Int, track: String?, host: String?, failed: Format?): PlayerFailure {
        val http = JSONObject()
        mHttp = http
        mHttpCode = code

        try {
            http.put("code", code)
            http.put("track", track)
            putOpt(http, "host", host)
            putOpt(http, "format", if ("audio" == track) describeAudio(failed) else if ("video" == track) describeVideo(failed) else null)
        } catch (e: JSONException) {
            throw IllegalStateException(e)
        }

        return this
    }

    /**
     * Why each YouTube client failed to give the formats (see ClientAttempts)
     */
    fun clientAttempts(attempts: List<Attempt>?): PlayerFailure {
        mClientAttempts = attempts

        return this
    }

    /**
     * What else tells about it, e.g. the frames dropped
     */
    fun detail(name: String, value: Any?): PlayerFailure {
        if (mDetails == null) {
            mDetails = JSONObject()
        }

        try {
            mDetails!!.put(name, value ?: JSONObject.NULL)
        } catch (e: JSONException) {
            throw IllegalStateException(e)
        }

        return this
    }

    /**
     * The detail of the name (see #detail), null when it has none
     */
    fun getDetail(name: String): Any? {
        return if (mDetails != null) mDetails!!.opt(name) else null
    }

    /**
     * Something done about it, e.g. "reload_video", in the order done
     */
    fun action(action: String): PlayerFailure {
        mActions.add(action)

        return this
    }

    fun getActions(): List<String> = mActions

    /**
     * To the log. Never throws: it's recorded while the failure is being fixed.
     */
    fun record() {
        if (mIsRecorded) {
            return
        }

        mIsRecorded = true

        try {
            mFormats = FormatAttempts.snapshot(mContext, mVideoId)
            mPlaying = if (mIsStateIncluded) FormatAttempts.getPlaying(mVideoId) else null
            // Of this process: not of a failure from one before (e.g. an app exit), whose video may be playing again
            mProtection = if (mIsStateIncluded) ProtectionStatuses.snapshot(mVideoId) else null
            PlayerFailureLog.instance(mContext).record(this)
        } catch (e: RuntimeException) {
            android.util.Log.e("PlayerFailure", "Can't record: " + e)
        }
    }

    /**
     * Written before it returns (see PlayerFailureLog#recordNow): the app is about to die. Never throws.
     */
    fun recordNow() {
        if (mIsRecorded) {
            return
        }

        mIsRecorded = true

        try {
            mFormats = FormatAttempts.snapshot(mContext, mVideoId)
            mPlaying = if (mIsStateIncluded) FormatAttempts.getPlaying(mVideoId) else null
            // Of this process: not of a failure from one before (e.g. an app exit), whose video may be playing again
            mProtection = if (mIsStateIncluded) ProtectionStatuses.snapshot(mVideoId) else null
            PlayerFailureLog.instance(mContext).recordNow(this)
        } catch (e: RuntimeException) {
            android.util.Log.e("PlayerFailure", "Can't record: " + e)
        }
    }

    /**
     * Not where the device is at now: e.g. an app exit found on the next start
     */
    fun withoutState(): PlayerFailure {
        mIsStateIncluded = false
        // It happened in a process before this one
        mSinceProcessStartMs = -1
        // This process's: the one that exited told the player nothing of these (e.g. a seek of the video this one started)
        mCommands = null

        return this
    }

    /**
     * Built in the background as it's written, a repeat's too (see PlayerFailureLog)
     */
    fun getStateSource(): PlayerFailureLog.StateSource? {
        if (!mIsStateIncluded) {
            return null
        }

        val context = mContext
        val afrSwitchTimeMs = PlayerData.instance(context).getAfrSwitchTimeMs()

        return PlayerFailureLog.StateSource { DeviceCapabilities.buildState(context, afrSwitchTimeMs) }
    }

    /**
     * The same failure again: its repeats within a minute are counted, not written (see PlayerFailureLog). On another client it's
     * another: the line of the repeats has the last one's client only, and a round of the clients at the attestation wall read as
     * WEB repeated 8 times, the WEB_SAFARI and MWEB failures between them unseen (EENAQFZF #3).
     */
    fun getSignature(): String {
        return mKind + "|" + mVideoId + "|" + mClient + "|" + mErrorClass + "|" + mErrorMessage + "|" + mHttpCode
    }

    fun toJson(ts: Long, appVersion: String, appVersionCode: Int, account: Int): JSONObject {
        val result = JSONObject()

        try {
            result.put("ts", ts)
            result.put("time", formatUtc(ts))
            result.put("appVersion", appVersion)
            result.put("appVersionCode", appVersionCode)
            result.put("account", account)
            putOpt(result, "build", BuildConfig.BUILD_ID)

            if (mSinceProcessStartMs >= 0) {
                result.put("sinceProcessStartMs", mSinceProcessStartMs)
            }

            result.put("kind", mKind)
            putOpt(result, "videoId", mVideoId)
            putOpt(result, "live", mIsLive)
            // Only when it is: the player the user watches is most of them
            putOpt(result, "embed", if (mIsEmbed) java.lang.Boolean.TRUE else null)
            putOpt(result, "positionMs", mPositionMs)
            putOpt(result, "durationMs", mDurationMs)
            putOpt(result, "startedPlaying", mStartedPlaying)
            putOpt(result, "playing", mPlaying)
            putOpt(result, "error", mError)
            putOpt(result, "playability", mPlayability)
            putOpt(result, "http", mHttp)
            putOpt(result, "details", mDetails)

            val player = JSONObject()
            putOpt(player, "engineSelected", mEngineSelected)
            putOpt(player, "engineEffective", mEngineEffective)
            putOpt(player, "client", mClient)
            putOpt(player, "protocol", mProtocol)
            putOpt(player, "video", mVideoFormat)
            putOpt(player, "audio", mAudioFormat)

            // Not of the player (see #createOfApp): none
            if (player.length() > 0) {
                result.put("player", player)
            }

            putOpt(result, "formats", mFormats)
            putOpt(result, "settings", mSettings)

            val clientAttempts = mClientAttempts
            if (clientAttempts != null && clientAttempts.isNotEmpty()) {
                val attempts = JSONArray()

                for (attempt in clientAttempts) {
                    val item = JSONObject()
                    item.put("client", attempt.client)
                    item.put("result", attempt.result)
                    putOpt(item, "status", attempt.status)
                    putOpt(item, "reason", attempt.reason)
                    putOpt(item, "error", scrub(attempt.error))
                    // It couldn't connect, e.g. "refused": the network's, not the client's
                    putOpt(item, "connectionError", attempt.connectionError)
                    attempts.put(item)
                }

                result.put("clientAttempts", attempts)
            }

            putOpt(result, "protection", mProtection)
            putOpt(result, "commands", mCommands)

            result.put("actions", JSONArray(mActions))
            result.put("repeats", 0)
        } catch (e: JSONException) {
            throw IllegalStateException(e)
        }

        return result
    }

    companion object {
        const val KIND_ENGINE_ERROR = "engine_error"
        const val KIND_FORMAT_ERROR = "format_error"
        const val KIND_UNPLAYABLE = "unplayable"
        const val KIND_EMPTY_FORMATS = "empty_formats"
        const val KIND_STALL = "stall"
        const val KIND_TRACK_LOAD_ERROR = "track_load_error"
        const val PROTOCOL_DASH = "dash"
        const val PROTOCOL_SABR = "sabr"
        const val PROTOCOL_DASH_LIVE = "dash_live"
        const val PROTOCOL_HLS = "hls"
        const val PROTOCOL_URL_LIST = "url_list"
        /**
         * Of an HTTP failure's load (see #http): its track, from the load's track type
         */
        const val TRACK_AUDIO = "audio"
        const val TRACK_VIDEO = "video"
        /**
         * Subtitles
         */
        const val TRACK_TEXT = "text"
        /**
         * Not of a track (e.g. a manifest), or not known
         */
        const val TRACK_OTHER = "other"
        /**
         * The domains a server's name is told by (see #describeHost)
         */
        private val KNOWN_DOMAINS = arrayOf("googlevideo.com", "youtube.com")
        private const val HOST_OTHER = "other"
        private const val MAX_STACK_FRAMES = 20
        /**
         * A crash's frames past the root cause's first ones (see #error): the bottom of its stack and the top of the one it was thrown as
         */
        private const val CRASH_BOTTOM_FRAMES = 8
        private const val CRASH_OUTER_FRAMES = 12
        private const val MAX_CAUSES = 8

        /**
         * With the network engine chosen and the one in use
         */
        @JvmStatic
        fun create(context: Context, kind: String): PlayerFailure {
            val failure = createOfApp(context, kind)
            failure.mEngineSelected = Utils.getNetworkEngineId(PlayerTweaksData.instance(context).getPlayerDataSource())
            failure.mCommands = PlayerCommands.snapshot()

            try {
                failure.mEngineEffective = Utils.getEffectiveNetworkEngine(context)
            } catch (e: RuntimeException) {
                // Cronet couldn't be checked: the failure is recorded without it
            }

            return failure
        }

        /**
         * Of the app, not of the player: without the player's network engine, chosen and in
         * use, nor what the player was told. Telling the engine in use can make Cronet's (see Utils#getEffectiveNetworkEngine), loading
         * its native library on the main thread (see Utils#warmUpNetworkEngine), for a failure its requests weren't made with.
         */
        @JvmStatic
        fun createOfApp(context: Context, kind: String): PlayerFailure {
            val failure = PlayerFailure(context, kind)
            failure.mSinceProcessStartMs = VideoStarts.getSinceProcessStartMs()
            Scrubber.update(context)

            try {
                // Before the fix: it may change them (switch the engine, turn the subtitles off…)
                failure.mSettings = DiagnosticsReport.buildPlaybackSettings(context)
            } catch (e: JSONException) {
                // Recorded without them
            } catch (e: RuntimeException) {
                // Recorded without them
            }

            return failure
        }

        /**
         * Of a server's name, its domain only: googlevideo.com (the media), youtube.com (e.g. subtitles), else other. Not the server itself:
         * its name says where the user is. Null when not known.
         */
        @JvmStatic
        fun describeHost(host: String?): String? {
            if (host == null || host.isEmpty()) {
                return null
            }

            val name = host.lowercase(Locale.US)

            for (domain in KNOWN_DOMAINS) {
                if (name == domain || name.endsWith(".$domain")) {
                    return domain
                }
            }

            return HOST_OTHER
        }

        private fun putFrames(stack: JSONArray, frames: Array<StackTraceElement>, from: Int, count: Int) {
            for (i in from until Math.min(frames.size, from + count)) {
                stack.put(frames[i].toString())
            }
        }

        /**
         * E.g. 2026-10-23T07:31:53.013Z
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

        private fun getTypeName(type: Int): String {
            return when (type) {
                PlayerEngineEventListener.ERROR_TYPE_SOURCE -> "SOURCE"
                PlayerEngineEventListener.ERROR_TYPE_RENDERER -> "RENDERER"
                PlayerEngineEventListener.ERROR_TYPE_UNEXPECTED -> "UNEXPECTED"
                else -> "TYPE_$type"
            }
        }

        /**
         * A URL keeps its host and path, its query is left out
         */
        @JvmStatic
        fun scrub(text: String?): String? {
            return Scrubber.scrub(text)
        }

        /**
         * E.g. "1920x1080 vp09 30fps", "3840x2160 vp09 hdr 60fps": YouTube's HDR (see TrackSelectorUtil#isHdrFormat), whose codec
         * reads as the SDR one's (vp09, av01)
         */
        @JvmStatic
        fun describeVideo(item: FormatItem?): String? {
            if (item == null) {
                return null
            }

            val format = item.track?.format

            if (format != null) {
                return describeVideo(format)
            }

            return if (item.width > 0 && item.height > 0) item.width.toString() + "x" + item.height else null
        }

        @JvmStatic
        fun describeVideo(format: Format?): String? {
            // E.g. the settings' auto
            if (format == null || (format.width <= 0 && format.height <= 0 && format.codecs == null && format.sampleMimeType == null)) {
                return null
            }

            val size = if (format.width > 0 && format.height > 0) format.width.toString() + "x" + format.height + " " else ""
            val fps = if (format.frameRate > 0) " " + Math.round(format.frameRate) + "fps" else ""
            val hdr = if (TrackSelectorUtil.isHdrFormat(format)) " hdr" else ""

            return size + getCodec(format) + hdr + fps
        }

        /**
         * E.g. "opus 160k"
         */
        @JvmStatic
        fun describeAudio(item: FormatItem?): String? {
            val track = item?.track

            return if (track != null) describeAudio(track.format) else null
        }

        private fun describeAudio(format: Format?): String? {
            // E.g. the settings' auto
            if (format == null || (format.codecs == null && format.sampleMimeType == null)) {
                return null
            }

            return if (format.bitrate > 0) getCodec(format) + " " + format.bitrate / 1000 + "k" else getCodec(format)
        }

        /**
         * E.g. vp09 of vp09.00.40.08
         */
        private fun getCodec(format: Format): String {
            val codecs = format.codecs ?: format.sampleMimeType

            if (codecs == null) {
                return "unknown"
            }

            val end = codecs.indexOf('.')

            return if (end > 0) codecs.substring(0, end) else codecs
        }
    }
}
