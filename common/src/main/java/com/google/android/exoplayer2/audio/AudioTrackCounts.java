package com.google.android.exoplayer2.audio;

import androidx.annotation.Nullable;

/**
 * Shim for Media3, whose audio sink has no counting hook: the counts stay unknown (0), which the
 * diagnostics already handle as "not told". Kept in ExoPlayer 2's package so callers are unchanged.
 */
public final class AudioTrackCounts {

    /** Told of each track built, refused and failed, e.g. to count them since the device booted. */
    public interface Listener {

        void onBuilt();

        void onRefused();

        void onFailed();
    }

    private AudioTrackCounts() {
    }

    /** One listener, null for none. */
    public static void setListener(@Nullable Listener newListener) {
        // Nothing to count from on Media3.
    }

    /* package */ static void onBuilt() {
        // Nothing to count from on Media3.
    }

    /* package */ static void onRefused() {
        // Nothing to count from on Media3.
    }

    /* package */ static void onFailed() {
        // Nothing to count from on Media3.
    }

    /* package */ static void onReleaseStarted() {
        // Nothing to count from on Media3.
    }

    /* package */ static void onReleased() {
        // Nothing to count from on Media3.
    }

    /** Built since the process started: unknown on Media3. */
    public static int getBuilt() {
        return 0;
    }

    /** Refused since the process started: unknown on Media3. */
    public static int getRefused() {
        return 0;
    }

    /** Refused past the retries since the process started: unknown on Media3. */
    public static int getFailed() {
        return 0;
    }

    /** Built and not released yet: unknown on Media3 (read as none open). */
    public static int getOpen() {
        return 0;
    }

    /** Let go and not released yet: unknown on Media3. */
    public static int getReleasing() {
        return 0;
    }
}
