package com.campsite1191.cove.playback.ui.glue

import android.view.View

/**
 * The fragment or activity hosting the player's controls and defining how the glue talks to
 * it. An app-owned replacement for the Leanback glue host.
 */
abstract class PlaybackGlueHost {
    internal var glue: PlaybackGlue? = null

    /**
     * Lifecycle of the host, forwarded to the attached glue.
     */
    open class HostCallback {
        open fun onHostStart() {
        }

        open fun onHostStop() {
        }

        open fun onHostPause() {
        }

        open fun onHostResume() {
        }

        open fun onHostDestroy() {
        }
    }

    /**
     * Player events the host reacts to (buffering, errors, video size).
     */
    open class PlayerCallback {
        open fun onVideoSizeChanged(videoWidth: Int, videoHeight: Int) {
        }

        open fun onBufferingStateChanged(start: Boolean) {
        }

        open fun onError(errorCode: Int, errorMessage: CharSequence?) {
        }
    }

    open fun setControlsOverlayAutoHideEnabled(enabled: Boolean) {
    }

    open fun isControlsOverlayAutoHideEnabled(): Boolean = false

    open fun fadeOut() {
    }

    open fun isControlsOverlayVisible(): Boolean = true

    open fun hideControlsOverlay(runAnimation: Boolean) {
    }

    open fun showControlsOverlay(runAnimation: Boolean) {
    }

    open fun setOnKeyInterceptListener(onKeyListener: View.OnKeyListener?) {
    }

    open fun setOnActionClickedListener(listener: OnActionClickedListener?) {
    }

    open fun setHostCallback(callback: HostCallback?) {
    }

    open fun notifyPlaybackRowChanged() {
    }

    open fun setPlaybackRowPresenter(presenter: PlaybackRowPresenter?) {
    }

    open fun setPlaybackRow(row: PlaybackControlsRow?) {
    }

    internal fun attachToGlue(glue: PlaybackGlue?) {
        if (this.glue != null) {
            this.glue?.onDetachedFromHost()
        }
        this.glue = glue
        if (this.glue != null) {
            this.glue?.onAttachedToHost(this)
        }
    }

    open val playerCallback: PlayerCallback?
        get() = null
}
