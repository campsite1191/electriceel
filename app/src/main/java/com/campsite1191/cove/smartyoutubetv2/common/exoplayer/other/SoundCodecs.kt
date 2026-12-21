package com.campsite1191.cove.smartyoutubetv2.common.exoplayer.other

import android.content.Context
import android.content.SharedPreferences
import androidx.annotation.VisibleForTesting

/**
 * The audio codecs (e.g. "audio/opus") whose sound the device played, decoded with sound in it (see SilenceDetector): a stream of one
 * silent from its start is then the video's (e.g. a silent intro), not the device's decoding or output of the codec, and another codec
 * of it isn't tried (see ErrorFixerController#applySilentAudioFallback). Kept across runs, KEEP_MS each (e.g. a firmware update may
 * break a decoder).
 */
object SoundCodecs {
    private const val PREFS = "sound_codecs"

    @JvmField
    @VisibleForTesting
    val KEEP_MS = 30L * 24 * 60 * 60 * 1_000

    /**
     * Heard again sooner than this, it isn't written again: each play would write it
     */
    private const val REWRITE_MS = 24 * 60 * 60 * 1_000L

    @JvmField
    @VisibleForTesting
    var clock: Clock = Clock { System.currentTimeMillis() }

    /**
     * The codec's sound was heard
     *
     * @param mimeType of the format, e.g. "audio/opus"
     */
    @JvmStatic
    @Synchronized
    fun onSound(context: Context?, mimeType: String?) {
        if (context == null || mimeType == null) {
            return
        }

        val prefs = getPrefs(context)
        val now = clock.now()
        val heardMs = prefs.getLong(mimeType, -1)

        if (heardMs > 0 && now >= heardMs && now - heardMs < REWRITE_MS) {
            return
        }

        prefs.edit().putLong(mimeType, now).apply()
    }

    /**
     * How long ago the codec's sound was last heard (see #onSound), -1 for not within KEEP_MS
     */
    @JvmStatic
    @Synchronized
    fun getHeardAgoMs(context: Context?, mimeType: String?): Long {
        if (context == null || mimeType == null) {
            return -1
        }

        val heardMs = getPrefs(context).getLong(mimeType, -1)
        val agoMs = clock.now() - heardMs

        return if (heardMs > 0 && agoMs >= 0 && agoMs <= KEEP_MS) agoMs else -1
    }

    private fun getPrefs(context: Context): SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun interface Clock {
        fun now(): Long
    }
}
