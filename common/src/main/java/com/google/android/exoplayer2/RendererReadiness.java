package com.google.android.exoplayer2;

/**
 * Shim for Media3, whose renderers have no readiness hook into the app: the listener is kept
 * but never called, so renderer-wait diagnostics (see VideoStarts) stay unknown. Kept in
 * ExoPlayer 2's package so callers are unchanged.
 */
public final class RendererReadiness {

    /** Told when a renderer becomes (un)ready to play (see VideoStarts). */
    public interface Listener {

        void onReadiness(int trackType, boolean isReady);
    }

    private RendererReadiness() {
    }

    /** One listener, null for none. */
    public static void setListener(Listener listener) {
        // Nothing to report from on Media3.
    }
}
