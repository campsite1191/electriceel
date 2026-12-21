package com.campsite1191.cove.playback.models.controllers

import android.content.Context
import android.util.Log

/**
 * What went wrong in the player and what was done about it, carried through the fixer's handling.
 * It keeps only what the handling reads back: its kind and the details the decisions use.
 */
class PlaybackIssue private constructor(
    val kind: String
) {
    private val details = HashMap<String, Any?>()
    private var videoId: String? = null
    private var ts = 0L

    fun videoId(videoId: String?): PlaybackIssue {
        this.videoId = videoId
        return this
    }

    fun at(ts: Long): PlaybackIssue {
        this.ts = ts
        return this
    }

    fun getTs(): Long = ts

    fun video(video: Any?): PlaybackIssue = this

    fun embed(isEmbed: Boolean): PlaybackIssue = this

    fun playback(positionMs: Long, durationMs: Long, startedPlaying: Boolean): PlaybackIssue {
        details["positionMs"] = positionMs
        details["durationMs"] = durationMs
        details["startedPlaying"] = startedPlaying
        return this
    }

    fun position(positionMs: Long, durationMs: Long): PlaybackIssue {
        details["positionMs"] = positionMs
        details["durationMs"] = durationMs
        return this
    }

    fun formats(video: Any?, audio: Any?): PlaybackIssue = this

    fun source(client: String?, protocol: String?): PlaybackIssue {
        details["client"] = client
        details["protocol"] = protocol
        return this
    }

    fun engineError(type: Int, rendererIndex: Int, error: Throwable?): PlaybackIssue {
        details["errorType"] = type
        details["rendererIndex"] = rendererIndex
        details["errorClass"] = error?.javaClass?.simpleName
        details["errorMessage"] = error?.message
        return this
    }

    fun error(error: Throwable?): PlaybackIssue {
        details["errorClass"] = error?.javaClass?.simpleName
        details["errorMessage"] = error?.message
        return this
    }

    fun playability(status: String?, reason: String?): PlaybackIssue {
        details["playabilityStatus"] = status
        details["playabilityReason"] = reason
        return this
    }

    fun http(code: Int, track: String?, failed: Any?): PlaybackIssue {
        details["httpCode"] = code
        details["track"] = track
        return this
    }

    fun http(code: Int, track: String?, host: String?, failed: Any?): PlaybackIssue =
        http(code, track, failed).also { details["host"] = host }

    fun clientAttempts(attempts: Any?): PlaybackIssue = this

    fun detail(name: String, value: Any?): PlaybackIssue {
        details[name] = value
        return this
    }

    fun getDetail(name: String): Any? = details[name]

    fun record() {
        Log.e(TAG, "Playback issue $kind${videoId?.let { " for $it" } ?: ""}")
    }

    companion object {
        private const val TAG = "PlaybackIssue"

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

        @JvmStatic
        fun create(context: Context, kind: String): PlaybackIssue = PlaybackIssue(kind)

        @JvmStatic
        fun createOfApp(context: Context, kind: String): PlaybackIssue = PlaybackIssue(kind)
    }
}
