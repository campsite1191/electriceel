package com.campsite1191.cove.smartyoutubetv2.common.diagnostics

/**
 * Shim for Media3, whose renderers have no readiness hook into the app: the listener is kept
 * but never called, so renderer-wait diagnostics (see VideoStarts) stay unknown.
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
