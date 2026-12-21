package com.campsite1191.cove.smartyoutubetv2.common.exoplayer.other

import android.content.Context
import android.content.SharedPreferences
import androidx.annotation.VisibleForTesting

/**
 * The format bigger than the display that last dropped frames on it (see ErrorFixerController#applyDisplaySizeLowering): its codec, size
 * and frame rate, and the display's size then. Kept across runs, as the kinds of FrameDropCodecs are: the display and the decoder are the
 * same in every run, and each run paid a video of drops to learn it again. An HKC 720p TV with 903 MB, whose runs last about an hour,
 * dropped frames on AVC 1080p seven times in two days (9WYQHBKT #3, 6QD5CYSK #1, ZKVH81BK #1, 5V8MA9ZF #1-#2, 6MA40PDA #1, MR5Y9GWG
 * #1: the last two five hours apart), lowered to 720p each time it was caught; a Skyworth 720p TV twice (WECNAS0Y #1, N72E5HEY #3).
 * Kept KEEP_MS (e.g. a firmware update may mend the decoder), and for the display it was told on: another one has its own.
 */
object DisplaySizeDrops {
    private const val PREFS = "display_size_drops"
    private const val KEY_CODEC = "codec"
    private const val KEY_SIZE = "size"
    private const val KEY_FRAME_RATE = "frame_rate"
    private const val KEY_DISPLAY_SIZE = "display_size"
    private const val KEY_TIME = "time"

    @JvmField
    @VisibleForTesting
    val KEEP_MS = 30L * 24 * 60 * 60 * 1_000

    @JvmField
    @VisibleForTesting
    var clock: Clock = Clock { System.currentTimeMillis() }

    /**
     * @param size the format's shorter side
     * @param displaySize the longest side of the display's biggest mode (see DeviceCapabilities#getLargestModeSize)
     */
    @JvmStatic
    @Synchronized
    fun remember(context: Context?, codec: String?, size: Int, frameRate: Float, displaySize: Int) {
        if (context == null || codec == null || size <= 0 || displaySize <= 0) {
            return
        }

        getPrefs(context).edit()
            .putString(KEY_CODEC, codec)
            .putInt(KEY_SIZE, size)
            .putFloat(KEY_FRAME_RATE, frameRate)
            .putInt(KEY_DISPLAY_SIZE, displaySize)
            .putLong(KEY_TIME, clock.now())
            .apply()
    }

    /**
     * The one kept for the display, within KEEP_MS: null for none
     *
     * @param displaySize as #remember's
     */
    @JvmStatic
    @Synchronized
    fun get(context: Context?, displaySize: Int): Drop? {
        if (context == null || displaySize <= 0) {
            return null
        }

        val prefs = getPrefs(context)
        val codec = prefs.getString(KEY_CODEC, null)
        val size = prefs.getInt(KEY_SIZE, -1)
        val time = prefs.getLong(KEY_TIME, 0)

        if (codec == null || size <= 0 || prefs.getInt(KEY_DISPLAY_SIZE, -1) != displaySize ||
            clock.now() - time > KEEP_MS
        ) {
            return null
        }

        return Drop(codec, size, prefs.getFloat(KEY_FRAME_RATE, 0f))
    }

    private fun getPrefs(context: Context): SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    @JvmStatic
    @VisibleForTesting
    @Synchronized
    fun resetForTesting(context: Context) {
        getPrefs(context).edit().clear().commit()
    }

    /**
     * Of a format that dropped frames on a display smaller than it
     */
    class Drop(
        @JvmField val codec: String,
        /**
         * The format's shorter side, as 1080 of 1920x1080
         */
        @JvmField val size: Int,
        @JvmField val frameRate: Float
    )

    fun interface Clock {
        fun now(): Long
    }
}
