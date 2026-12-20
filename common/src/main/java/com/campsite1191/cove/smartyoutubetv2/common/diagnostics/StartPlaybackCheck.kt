package com.campsite1191.cove.smartyoutubetv2.common.diagnostics

import androidx.annotation.Nullable

/**
 * Shim for Media3, whose core has no start-playback check hook into the app: always unknown,
 * which the diagnostics already handle (see VideoStarts).
 */
object StartPlaybackCheck {

    /** What held up the player's start, or null when not known. */
    @Nullable
    @JvmStatic
    @Synchronized
    fun describe(): String? = null
}
