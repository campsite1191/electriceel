package com.campsite1191.cove.playback.ui.glue

/**
 * Seeking interface between the glue and the host: the glue registers its [Client] on the
 * host, which forwards the host's seeking UI events to it.
 */
interface PlaybackSeekUi {
    /**
     * Client the glue registers with the host.
     */
    open class Client {
        open fun isSeekEnabled(): Boolean = false

        open fun onSeekStarted() {
        }

        open val playbackSeekDataProvider: PlaybackSeekDataProvider? get() = null

        open fun onSeekPositionChanged(pos: Long) {
        }

        open fun onSeekFinished(cancelled: Boolean) {
        }
    }

    fun updatePlaybackSeekUiClient(client: Client?)
}
