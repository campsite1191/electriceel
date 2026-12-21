package com.campsite1191.cove.smartyoutubetv2.common.diagnostics

import android.os.SystemClock

import androidx.annotation.Nullable
import androidx.annotation.VisibleForTesting

import androidx.media3.common.C

import java.util.ArrayDeque
import java.util.ArrayList

/**
 * When the player's video or audio renderer couldn't play from where it was (see RendererReadiness in the player): the player is ready
 * only once both can, and nothing told which one it waited for. A start whose first frame was shown long before it played had no row
 * for what held it (6EZTNXBF: the frame at 1226 ms, playing at 2882 ms, with 30.8 s buffered). Told on the playback thread, read on
 * the main one.
 */
object RendererWaits {
    /**
     * The last ones of a track: a start only needs the ones since its first frame
     */
    internal const val MAX_WAITS = 8

    /**
     * Shorter, a wait says nothing: a renderer isn't ready for a moment each time it's given nothing to show yet (as a response's,
     * see Connections#MIN_RESPONSE_MS)
     */
    internal const val MIN_WAIT_MS = 200L

    private val sVideo = Track(VideoStarts.STAGE_VIDEO_NOT_READY)
    private val sAudio = Track(VideoStarts.STAGE_AUDIO_NOT_READY)

    @VisibleForTesting
    @JvmField
    internal var sClock: VideoStarts.Clock = VideoStarts.Clock { SystemClock.elapsedRealtime() }

    private class Wait(val startMs: Long) {
        /**
         * -1 while it isn't ready
         */
        var endMs = -1L
    }

    private class Track(val stage: String) {
        /**
         * Under the class's lock
         */
        val waits = ArrayDeque<Wait>()

        @Nullable
        var open: Wait? = null

        /**
         * As last told, once it was since the player was prepared. Read on the playback thread without the lock, each time its loop
         * looks: only a change takes it.
         */
        @Volatile
        var isKnown = false

        @Volatile
        var isReady = false
    }

    /**
     * Whether a renderer can play from where it is, on the playback thread, each time its loop looks (see RendererReadiness.Listener)
     *
     * @param trackType the renderer's, e.g. C#TRACK_TYPE_AUDIO: the others (e.g. the subtitles') hold nothing up
     */
    @JvmStatic
    fun onReadiness(trackType: Int, isReady: Boolean) {
        val track = if (trackType == C.TRACK_TYPE_VIDEO) sVideo else if (trackType == C.TRACK_TYPE_AUDIO) sAudio else null

        if (track == null || track.isKnown && track.isReady == isReady) {
            return
        }

        onChange(track, isReady)
    }

    @Synchronized
    private fun onChange(track: Track, isReady: Boolean) {
        val nowMs = sClock.now()
        track.isReady = isReady
        track.isKnown = true

        if (isReady) {
            end(track, nowMs)
        } else if (track.open == null) {
            val wait = Wait(nowMs)
            track.open = wait
            track.waits.addLast(wait)

            if (track.waits.size > MAX_WAITS) {
                track.waits.removeFirst()
            }
        }
    }

    /**
     * The player was prepared with a source (e.g. another video, or the same one again by a reload): its renderers start over, and
     * the waits before aren't this source's
     */
    @JvmStatic
    @Synchronized
    fun onPrepare() {
        for (track in arrayOf(sVideo, sAudio)) {
            track.waits.clear()
            track.open = null
            track.isKnown = false
        }
    }

    /**
     * Of a stall: whether each renderer could play from where it was, as last told (null when not told since the player was prepared),
     * and how long one that couldn't hadn't. GWS5HG2H #1: a live stream stalled 21 s with 7.4 s of both tracks buffered, and nothing
     * told which renderer held it.
     */
    @JvmStatic
    @Synchronized
    fun addDetails(failure: PlayerFailure) {
        val nowMs = sClock.now()

        for (track in arrayOf(sVideo, sAudio)) {
            val name = if (track === sVideo) "video" else "audio"
            val open = track.open
            failure.detail(name + "RendererReady", if (track.isKnown) track.isReady else null)
                    .detail(name + "NotReadyMs", if (open != null) nowMs - open.startMs else null)
        }
    }

    /**
     * The waits between the times, cut to them, as stages of a start's buffering (in the clock's time): "audio not ready", "video not
     * ready". One still going at the end says so.
     */
    @JvmStatic
    @Synchronized
    fun take(fromMs: Long, toMs: Long): List<VideoStart.Stage> {
        val result = ArrayList<VideoStart.Stage>()

        for (track in arrayOf(sVideo, sAudio)) {
            for (wait in track.waits) {
                val isGoing = wait.endMs < 0
                val startMs = Math.max(wait.startMs, fromMs)
                val endMs = if (isGoing) toMs else Math.min(wait.endMs, toMs)

                if (endMs - startMs >= MIN_WAIT_MS) {
                    result.add(VideoStart.Stage(track.stage, if (isGoing) VideoStarts.DETAIL_GOING else null, 1, startMs, endMs))
                }
            }
        }

        return result
    }

    private fun end(track: Track, nowMs: Long) {
        val open = track.open

        if (open != null) {
            open.endMs = nowMs
            track.open = null
        }
    }

    @VisibleForTesting
    @JvmStatic
    @Synchronized
    internal fun resetForTesting(@Nullable clock: VideoStarts.Clock?) {
        onPrepare()
        sClock = clock ?: VideoStarts.Clock { SystemClock.elapsedRealtime() }
    }
}
