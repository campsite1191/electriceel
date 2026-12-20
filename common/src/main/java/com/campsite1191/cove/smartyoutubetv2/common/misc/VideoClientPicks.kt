package com.campsite1191.cove.smartyoutubetv2.common.misc

import android.content.Context
import android.content.SharedPreferences

import androidx.annotation.VisibleForTesting

/**
 * The client a video was moved to after the one it came from refused it (e.g. TV's SABR answering sabr.no_video_selected, see
 * ErrorFixerController#applySabrProtocolErrorAction): opened again, it's asked of that one first, in this run and the next ones, for
 * a week. That video's only: the others go by the order (89HAAW4J, XWR8QQN7, F0SVV9N8: one video refused by TV in four runs, relearned
 * each time in 4-7 s, while TV played the other videos). Remembered once the video played on it, and forgotten once another client's
 * formats are the video's (see VideoLoaderController): H8ZP1GPV was sent to TV_SAMSUNG, remembered as it was picked, which answered 503
 * to every segment, then and when the video was opened again.
 */
class VideoClientPicks private constructor() {
    fun interface Clock {
        fun now(): Long
    }

    companion object {
        private const val PREFS = "video_client_picks"

        @VisibleForTesting
        const val KEEP_MS = 7 * 24 * 60 * 60 * 1_000L

        /**
         * The newest ones are kept
         */
        @VisibleForTesting
        const val MAX_VIDEOS = 50

        private const val SEPARATOR = '|'

        @VisibleForTesting
        @JvmField
        var sClock: Clock = Clock { System.currentTimeMillis() }

        /**
         * @param client e.g. TV_SAMSUNG, one of the order's (see MediaServiceData#getClientOrder)
         */
        @Synchronized
        @JvmStatic
        fun remember(context: Context?, videoId: String?, client: String?) {
            if (context == null || videoId == null || client == null) {
                return
            }

            val prefs = getPrefs(context)
            val editor = prefs.edit().putString(videoId, client + SEPARATOR + sClock.now())
            val all = prefs.all

            // The oldest one out (the one being put isn't counted twice)
            if (all.size >= MAX_VIDEOS && !all.containsKey(videoId)) {
                var oldest: String? = null
                var oldestTime = Long.MAX_VALUE

                for ((key, value) in all) {
                    val time = parseTime(value)

                    if (time < oldestTime) {
                        oldestTime = time
                        oldest = key
                    }
                }

                if (oldest != null) {
                    editor.remove(oldest)
                }
            }

            editor.apply()
        }

        /**
         * It failed the video (see VideoLoaderController): the order's clients again
         */
        @Synchronized
        @JvmStatic
        fun forget(context: Context?, videoId: String?) {
            if (context == null || videoId == null) {
                return
            }

            getPrefs(context).edit().remove(videoId).apply()
        }

        /**
         * The client the video was moved to, null for none or one a week old
         */
        @Synchronized
        @JvmStatic
        fun get(context: Context?, videoId: String?): String? {
            if (context == null || videoId == null) {
                return null
            }

            val prefs = getPrefs(context)
            val value = prefs.getString(videoId, null)

            if (value == null) {
                return null
            }

            val separator = value.lastIndexOf(SEPARATOR)

            if (separator <= 0 || sClock.now() - parseTime(value) > KEEP_MS) {
                prefs.edit().remove(videoId).apply()
                return null
            }

            return value.substring(0, separator)
        }

        private fun parseTime(value: Any?): Long {
            if (value !is String) {
                return 0
            }

            val separator = value.lastIndexOf(SEPARATOR)

            return try {
                if (separator >= 0) value.substring(separator + 1).toLong() else 0
            } catch (e: NumberFormatException) {
                0
            }
        }

        private fun getPrefs(context: Context): SharedPreferences =
            context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

        @VisibleForTesting
        @Synchronized
        @JvmStatic
        fun resetForTesting(context: Context, clock: Clock?) {
            getPrefs(context).edit().clear().commit()
            sClock = clock ?: Clock { System.currentTimeMillis() }
        }
    }
}
