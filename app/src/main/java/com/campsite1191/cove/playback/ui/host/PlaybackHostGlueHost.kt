package com.campsite1191.cove.playback.ui.host

import android.view.View
import com.campsite1191.cove.playback.ui.glue.OnActionClickedListener
import com.campsite1191.cove.playback.ui.glue.PlaybackControlsRow
import com.campsite1191.cove.playback.ui.glue.PlaybackGlueHost
import com.campsite1191.cove.playback.ui.glue.PlaybackRowPresenter
import com.campsite1191.cove.playback.ui.glue.PlaybackSeekUi

/**
 * [PlaybackGlueHost] of the [PlaybackHostFragment]: the glue's controls and lifecycle go to
 * the fragment and the fragment forwards seeking events to the glue.
 */
open class PlaybackHostGlueHost(protected val fragment: PlaybackHostFragment) :
    PlaybackGlueHost(),
    PlaybackSeekUi {
    override fun setControlsOverlayAutoHideEnabled(enabled: Boolean) {
        fragment.setControlsOverlayAutoHideEnabled(enabled)
    }

    override fun isControlsOverlayAutoHideEnabled(): Boolean = fragment.isControlsOverlayAutoHideEnabled()

    override fun setOnKeyInterceptListener(onKeyListener: View.OnKeyListener?) {
        fragment.setOnKeyInterceptListener(onKeyListener)
    }

    override fun setOnActionClickedListener(listener: OnActionClickedListener?) {
        fragment.setOnActionClickedListener(listener)
    }

    override fun setHostCallback(callback: HostCallback?) {
        fragment.setHostCallback(callback)
    }

    override fun notifyPlaybackRowChanged() {
        fragment.notifyPlaybackRowChanged()
    }

    override fun setPlaybackRowPresenter(presenter: PlaybackRowPresenter?) {
        fragment.setPlaybackRowPresenter(presenter)
    }

    override fun setPlaybackRow(row: PlaybackControlsRow?) {
        fragment.setPlaybackRow(row)
    }

    override fun fadeOut() {
        fragment.fadeOut()
    }

    override fun isControlsOverlayVisible(): Boolean = fragment.isControlsOverlayVisible()

    override fun hideControlsOverlay(runAnimation: Boolean) {
        fragment.hideControlsOverlay(runAnimation)
    }

    override fun showControlsOverlay(runAnimation: Boolean) {
        fragment.showControlsOverlay(runAnimation)
    }

    override fun setPlaybackSeekUiClient(client: PlaybackSeekUi.Client?) {
        fragment.setPlaybackSeekUiClient(client)
    }

    override val playerCallback: PlayerCallback
        get() = fragment.playerGlueHostPlayerCallback
}
