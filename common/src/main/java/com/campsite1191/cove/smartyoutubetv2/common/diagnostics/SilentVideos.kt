package com.campsite1191.cove.smartyoutubetv2.common.diagnostics

import android.content.Context
import android.content.SharedPreferences

import androidx.annotation.Nullable
import androidx.annotation.VisibleForTesting

import java.util.LinkedHashMap

/**
 * The videos whose sound stayed silent from their start through a whole play of MIN_PLAYED_MS or more, the PCM decoded and none of it
 * with a sound (see ExoPlayerController#checkSilentVideo): the stream has none, whatever the format. Their next plays write no
 * audio_silent failure and don't mark the audio failed. 6BX0H5B1's O_UiaNLmAqQ, a live stream with no sound (AAC the only audio
 * offered), wrote 40 of them from 32.71.4 to 32.80.7, each 14-16 s into a start, and its AAC read "audio 34/57 failed"; plays of up to
 * 1h16m had no sound. Kept across runs, by the video's ID, KEEP_MS: a stream may get its sound back. One heard with a sound is forgotten.
 */
object SilentVideos {
    private const val PREFS = "silent_videos"

    /**
     * Played this long, silent all along, it has no sound: a silent intro comes back in seconds. One longer than this (6BX0H5B1
     * am0avUfaOBI's sound came at 1m03s) is forgotten once its sound is heard.
     */
    const val MIN_PLAYED_MS = 60_000L

    @VisibleForTesting
    internal const val KEEP_MS = 3L * 24 * 60 * 60 * 1_000

    /**
     * The ones kept, the one found longest ago going first
     */
    @VisibleForTesting
    internal const val MAX_VIDEOS = 50

    @VisibleForTesting
    @JvmField
    internal var sClock: Clock = Clock { System.currentTimeMillis() }

    /**
     * Reports silent from the start in a run that make a video known silent (see #onSilentStart)
     */
    @VisibleForTesting
    internal const val SILENT_STARTS = 2

    /**
     * The videos reported silent from their start in this run, and how many times, oldest first
     */
    private val sSilentStarts = LinkedHashMap<String, Int>()

    @VisibleForTesting
    internal fun interface Clock {
        fun now(): Long
    }

    /**
     * Its sound stayed silent through a whole play
     */
    @JvmStatic
    @Synchronized
    fun add(@Nullable context: Context?, @Nullable videoId: String?) {
        if (context == null || videoId == null) {
            return
        }

        val prefs = getPrefs(context)
        val now = sClock.now()
        val editor = prefs.edit()
        var kept = 0
        var oldest: String? = null
        var oldestMs = Long.MAX_VALUE

        for (entry in prefs.all.entries) {
            val ms = toMs(entry.value)

            // Past its time, or not one of ours
            if (ms < 0 || now - ms > KEEP_MS) {
                editor.remove(entry.key)
                continue
            }

            if (entry.key == videoId) {
                continue
            }

            kept++

            if (ms < oldestMs) {
                oldest = entry.key
                oldestMs = ms
            }
        }

        if (kept >= MAX_VIDEOS && oldest != null) {
            editor.remove(oldest)
        }

        editor.putLong(videoId, now).apply()
    }

    /**
     * Its play was reported silent from its start (see PlaybackHealth#isSilentFromStart) on an audio codec heard with a sound on the device
     * before (see SoundCodecs): the second time in a run, it's known silent at once, without a whole play of MIN_PLAYED_MS. Silent live
     * cameras, each play left before a minute: MZX5291X wrote 16 reports of them, E9VB38VG and 26H8MFRP #2 more, their AAC (the only
     * audio offered) marked failed every time.
     *
     * @return it's known silent now
     */
    @JvmStatic
    @Synchronized
    fun onSilentStart(@Nullable context: Context?, @Nullable videoId: String?): Boolean {
        if (context == null || videoId == null) {
            return false
        }

        val count = sSilentStarts.remove(videoId)
        val reports = if (count != null) count + 1 else 1

        if (reports < SILENT_STARTS) {
            sSilentStarts[videoId] = reports

            // The oldest goes first
            if (sSilentStarts.size > MAX_VIDEOS) {
                sSilentStarts.remove(sSilentStarts.keys.iterator().next())
            }

            return false
        }

        add(context, videoId)

        return true
    }

    @VisibleForTesting
    @JvmStatic
    @Synchronized
    internal fun resetSilentStarts() {
        sSilentStarts.clear()
    }

    /**
     * Its sound stayed silent through a whole play within KEEP_MS
     */
    @JvmStatic
    @Synchronized
    fun contains(@Nullable context: Context?, @Nullable videoId: String?): Boolean {
        if (context == null || videoId == null) {
            return false
        }

        val ms = toMs(getPrefs(context).all[videoId])

        return ms >= 0 && sClock.now() - ms <= KEEP_MS
    }

    /**
     * A sound of it was heard: not silent after all (e.g. a silent intro longer than MIN_PLAYED_MS, or its stream got its sound back)
     */
    @JvmStatic
    @Synchronized
    fun remove(@Nullable context: Context?, @Nullable videoId: String?) {
        if (context == null || videoId == null) {
            return
        }

        val prefs = getPrefs(context)

        if (prefs.contains(videoId)) {
            prefs.edit().remove(videoId).apply()
        }
    }

    /**
     * When it was found, -1 for a value not ours
     */
    private fun toMs(@Nullable value: Any?): Long {
        return if (value is Long) value else -1L
    }

    private fun getPrefs(context: Context): SharedPreferences {
        return context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    }
}
