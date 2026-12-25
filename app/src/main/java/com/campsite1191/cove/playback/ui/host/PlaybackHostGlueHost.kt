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
    override fun updateControlsOverlayAutoHideEnabled(enabled: Boolean) {
        fragment.updateControlsOverlayAutoHideEnabled(enabled)
    }

    override fun isControlsOverlayAutoHideEnabled(): Boolean = fragment.isControlsOverlayAutoHideEnabled()

    override fun updateOnKeyInterceptListener(onKeyListener: View.OnKeyListener?) {
        fragment.updateOnKeyInterceptListener(onKeyListener)
    }

    override fun updateOnActionClickedListener(listener: OnActionClickedListener?) {
        fragment.updateOnActionClickedListener(listener)
    }

    override fun updateHostCallback(callback: HostCallback?) {
        fragment.updateHostCallback(callback)
    }

    override fun notifyPlaybackRowChanged() {
        fragment.notifyPlaybackRowChanged()
    }

    override fun updatePlaybackRowPresenter(presenter: PlaybackRowPresenter?) {
        fragment.updatePlaybackRowPresenter(presenter)
    }

    override fun updatePlaybackRow(row: PlaybackControlsRow?) {
        fragment.updatePlaybackRow(row)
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

    override fun updatePlaybackSeekUiClient(client: PlaybackSeekUi.Client?) {
        fragment.updatePlaybackSeekUiClient(client)
    }

    override val playerCallback: PlayerCallback
        get() = fragment.playerGlueHostPlayerCallback
}
