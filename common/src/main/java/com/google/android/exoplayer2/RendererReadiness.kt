package com.google.android.exoplayer2

/**
 * Shim for Media3, whose renderers have no readiness hook into the app: the listener is kept
 * but never called, so renderer-wait diagnostics (see VideoStarts) stay unknown. Kept in
 * ExoPlayer 2's package so callers are unchanged.
 */
object RendererReadiness {

    /** Told when a renderer becomes (un)ready to play (see VideoStarts). */
    interface Listener {

        fun onReadiness(trackType: Int, isReady: Boolean)
    }

    /** One listener, null for none. */
    @JvmStatic
    fun setListener(listener: Listener?) {
        // Nothing to report from on Media3.
    }
}
