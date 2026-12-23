package com.campsite1191.cove.playback.ui.mod

import android.os.Bundle
import android.os.Handler
import androidx.leanback.widget.PlaybackSeekDataProvider
import androidx.leanback.widget.PlaybackSeekUi
import com.campsite1191.cove.util.helpers.Helpers

/**
 * Disables this behavior when seeking: <em>Show or hide other rows other than PlaybackRow.</em>
 */
open class SeekModePlaybackFragment : EventsOverridePlaybackFragment() {
    private companion object {
        private const val START_FADE_OUT = 1
    }

    private var seekUiClient: PlaybackSeekUi.Client? = null
    private var inSeek = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val chainedClient = Helpers.getField(this, "mChainedClient")

        if (chainedClient != null) {
            Helpers.setField(this, "mChainedClient", chainedClient2)
        }
    }

    /**
     * The bridge [PlaybackSupportFragment] forces: its glue host is a [PlaybackSeekUi], so the
     * player glue hands its seek client here (seek mode, position steps, resume on release). The
     * storyboard preview is not part of it: the Compose transport draws it (see TransportRow).
     */
    override fun setPlaybackSeekUiClient(client: PlaybackSeekUi.Client?) {
        seekUiClient = client
    }

    private val chainedClient2: PlaybackSeekUi.Client = object : PlaybackSeekUi.Client() {
        override fun isSeekEnabled(): Boolean {
            return seekUiClient?.isSeekEnabled() ?: false
        }

        override fun onSeekStarted() {
            seekUiClient?.onSeekStarted()
            setSeekMode(true)
        }

        override fun getPlaybackSeekDataProvider(): PlaybackSeekDataProvider? {
            return seekUiClient?.playbackSeekDataProvider
        }

        override fun onSeekPositionChanged(positionMs: Long) {
            seekUiClient?.onSeekPositionChanged(positionMs)
            this@SeekModePlaybackFragment.onSeekPositionChanged(positionMs)
        }

        override fun onSeekFinished(cancelled: Boolean) {
            seekUiClient?.onSeekFinished(cancelled)
            setSeekMode(false)
        }
    }

    protected open fun onSeekPositionChanged(positionMs: Long) {}

    /**
     * NOTE: MOD version. Removed part: hiding rows.<br/>
     * Show or hide other rows other than PlaybackRow.
     * @param inSeek True to make other rows visible, false to make other rows invisible.
     */
    private fun setSeekMode(inSeek: Boolean) {
        if (this.inSeek == inSeek) {
            return
        }
        this.inSeek = inSeek
        if (this.inSeek) {
            stopFadeTimer()
            // Show UI while seeking with FastForward/Rewind keys
            showControlsOverlay(false)
        }
    }

    private fun stopFadeTimer() {
        val handler = Helpers.getField(this, "mHandler")
        if (handler != null) {
            (handler as Handler).removeMessages(START_FADE_OUT)
        }
    }
}
