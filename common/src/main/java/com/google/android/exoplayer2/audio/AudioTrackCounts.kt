package com.google.android.exoplayer2.audio

import androidx.annotation.Nullable

/**
 * Shim for Media3, whose audio sink has no counting hook: the counts stay unknown (0), which the
 * diagnostics already handle as "not told". Kept in ExoPlayer 2's package so callers are unchanged.
 */
object AudioTrackCounts {

    /** Told of each track built, refused and failed, e.g. to count them since the device booted. */
    interface Listener {

        fun onBuilt()

        fun onRefused()

        fun onFailed()
    }

    /** One listener, null for none. */
    @JvmStatic
    fun setListener(@Nullable newListener: Listener?) {
        // Nothing to count from on Media3.
    }

    /** Built since the process started: unknown on Media3. */
    @JvmStatic
    fun getBuilt(): Int = 0

    /** Refused since the process started: unknown on Media3. */
    @JvmStatic
    fun getRefused(): Int = 0

    /** Refused past the retries since the process started: unknown on Media3. */
    @JvmStatic
    fun getFailed(): Int = 0

    /** Built and not released yet: unknown on Media3 (read as none open). */
    @JvmStatic
    fun getOpen(): Int = 0

    /** Let go and not released yet: unknown on Media3. */
    @JvmStatic
    fun getReleasing(): Int = 0
}
