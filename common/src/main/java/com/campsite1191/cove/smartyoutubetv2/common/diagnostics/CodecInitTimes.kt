package com.campsite1191.cove.smartyoutubetv2.common.diagnostics

import androidx.annotation.Nullable

/**
 * Shim for Media3, whose codec renderer has no init-timing hook into the app: always unknown,
 * which the diagnostics already handle (see VideoStarts).
 */
object CodecInitTimes {

    /** The last decoder init's split times for a track type, or null when not known. */
    @Nullable
    @JvmStatic
    fun last(trackType: Int): LongArray? = null
}
