package com.google.android.exoplayer2;

import androidx.annotation.Nullable;

/**
 * Shim for Media3, whose core has no start-playback check hook into the app: always unknown,
 * which the diagnostics already handle (see VideoStarts). Kept in ExoPlayer 2's package so
 * callers are unchanged.
 */
public final class StartPlaybackCheck {

    private StartPlaybackCheck() {
    }

    /** What held up the player's start, or null when not known. */
    @Nullable
    public static synchronized String describe() {
        return null;
    }
}
