package com.google.android.exoplayer2.mediacodec;

import androidx.annotation.Nullable;

/**
 * Shim for Media3, whose codec renderer has no init-timing hook into the app: always unknown,
 * which the diagnostics already handle (see VideoStarts). Kept in ExoPlayer 2's package so
 * callers are unchanged.
 */
public final class CodecInitTimes {

    private CodecInitTimes() {
    }

    /** The last decoder init's split times for a track type, or null when not known. */
    @Nullable
    public static long[] last(int trackType) {
        return null;
    }
}
