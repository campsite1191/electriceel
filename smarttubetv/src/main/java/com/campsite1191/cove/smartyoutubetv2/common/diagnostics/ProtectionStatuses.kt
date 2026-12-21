package com.campsite1191.cove.smartyoutubetv2.common.diagnostics

import android.os.SystemClock

import androidx.annotation.VisibleForTesting

import com.campsite1191.cove.smartyoutubetv2.sabr.parser.parts.PoTokenStatusSabrPart.PoTokenStatus

import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

import java.util.ArrayDeque
import java.util.ArrayList
import java.util.Iterator
import java.util.LinkedHashMap

/**
 * What SABR's server made of the poToken of each video it streamed (see SabrStream#setProtectionStatusListener): OK, it took it;
 * PENDING, not yet (it sends media for a grace period, about a minute); INVALID, it rejected it; MISSING and PENDING_MISSING, it wants
 * one and none was sent; NOT_REQUIRED, none was sent or needed. Shown in a start's buffering (see VideoStarts) and with a failure of
 * the video (see PlayerFailure), and a stall of a pending one switches the client (see ErrorFixerController). Told on the loaders'
 * threads, read on others.
 */
class ProtectionStatuses private constructor() {
    companion object {
        internal const val MAX_VIDEOS = 20

        /**
         * Of a video: each stream's first one and its changes (a video has a stream per track, and one more each reload)
         */
        internal const val MAX_STATUSES = 16

        /**
         * Of a video, with a failure: the last changes
         */
        internal const val MAX_FAILURE_STATUSES = 4

        private val sStatuses: MutableMap<String, ArrayDeque<Told>> =
            object : LinkedHashMap<String, ArrayDeque<Told>>(16, 0.75f, true) {
                override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, ArrayDeque<Told>>): Boolean {
                    return size > MAX_VIDEOS
                }
            }

        @VisibleForTesting
        @JvmField
        internal var sClock: VideoStarts.Clock = VideoStarts.Clock { SystemClock.elapsedRealtime() }

        @JvmStatic
        @Synchronized
        fun onStatus(videoId: String?, status: PoTokenStatus?) {
            if (videoId == null || status == null) {
                return
            }

            var statuses = sStatuses[videoId]

            if (statuses == null) {
                statuses = ArrayDeque()
                sStatuses[videoId] = statuses
            }

            statuses.addLast(Told(sClock.now(), status.name))

            if (statuses.size > MAX_STATUSES) {
                statuses.removeFirst()
            }
        }

        /**
         * The video's last told, at or after the time (in the clock's time), is that the poToken's attestation is pending: past its
         * grace period, the server sends no more media (see SabrStream#onResponseEnd). One told before is of the stream before. For the
         * error fixer.
         */
        @JvmStatic
        @Synchronized
        fun isAttestationPending(videoId: String?, sinceMs: Long): Boolean {
            val statuses = if (videoId != null) sStatuses[videoId] else null
            val last = statuses?.peekLast()

            return last != null && last.ms >= sinceMs &&
                (PoTokenStatus.PENDING.name == last.status || PoTokenStatus.PENDING_MISSING.name == last.status)
        }

        /**
         * How long the video's attestation has been pending (see isAttestationPending): since the first of its last told in a row that
         * were. -1 when it isn't.
         */
        @JvmStatic
        @Synchronized
        fun getPendingMs(videoId: String?, sinceMs: Long): Long {
            if (videoId == null || !isAttestationPending(videoId, sinceMs)) {
                return -1
            }

            var pendingSinceMs = -1L

            val it = sStatuses[videoId]!!.descendingIterator()

            while (it.hasNext()) {
                val told = it.next()

                if (told.ms < sinceMs || !isPending(told.status)) {
                    break
                }

                pendingSinceMs = told.ms
            }

            return sClock.now() - pendingSinceMs
        }

        private fun isPending(status: String): Boolean {
            return PoTokenStatus.PENDING.name == status || PoTokenStatus.PENDING_MISSING.name == status
        }

        /**
         * The video's told between the times (in the clock's time), as moments of a start's buffering: the first, then each change. One
         * told before is of the stream before.
         */
        @JvmStatic
        @Synchronized
        fun take(videoId: String?, fromMs: Long, toMs: Long): List<VideoStart.Stage> {
            val result = ArrayList<VideoStart.Stage>()
            val statuses = if (videoId != null) sStatuses[videoId] else null

            if (statuses == null) {
                return result
            }

            var last: String? = null

            for (told in statuses) {
                if (told.ms < fromMs || told.ms > toMs || told.status == last) {
                    continue
                }

                last = told.status
                result.add(VideoStart.Stage(VideoStarts.STAGE_PROTECTION, told.status, 1, told.ms, told.ms))
            }

            return result
        }

        /**
         * Of the video, for a failure: the first told and each change after, the last MAX_FAILURE_STATUSES, each with how long ago it was
         * told. Null for none (e.g. not streamed by SABR).
         */
        @JvmStatic
        @Synchronized
        fun snapshot(videoId: String?): JSONArray? {
            val statuses = if (videoId != null) sStatuses[videoId] else null

            if (statuses == null || statuses.isEmpty()) {
                return null
            }

            val changes = ArrayList<Told>()

            for (told in statuses) {
                if (changes.isEmpty() || changes[changes.size - 1].status != told.status) {
                    changes.add(told)
                }
            }

            val now = sClock.now()
            val result = JSONArray()

            try {
                for (told in changes.subList(Math.max(0, changes.size - MAX_FAILURE_STATUSES), changes.size)) {
                    val item = JSONObject()
                    item.put("status", told.status)
                    item.put("msAgo", Math.max(0L, now - told.ms))
                    result.put(item)
                }
            } catch (e: JSONException) {
                throw IllegalStateException(e)
            }

            return result
        }

        @VisibleForTesting
        @JvmStatic
        @Synchronized
        fun resetForTesting(clock: VideoStarts.Clock?) {
            sStatuses.clear()
            sClock = clock ?: VideoStarts.Clock { SystemClock.elapsedRealtime() }
        }
    }

    private class Told(val ms: Long, val status: String)
}
