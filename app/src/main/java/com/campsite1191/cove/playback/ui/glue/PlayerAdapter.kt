package com.campsite1191.cove.playback.ui.glue

/**
 * The player surface the glue and host talk to: play/pause/seek and the callbacks of the
 * underlying player's state. An app-owned replacement for the Leanback adapter.
 */
abstract class PlayerAdapter {
    /**
     * Receives the player's events. Every method has a no-op default, so an adapter only
     * implements what its player reports.
     */
    open class Callback {
        open fun onPlayStateChanged(adapter: PlayerAdapter) {
        }

        open fun onPreparedStateChanged(adapter: PlayerAdapter) {
        }

        open fun onPlayCompleted(adapter: PlayerAdapter) {
        }

        open fun onCurrentPositionChanged(adapter: PlayerAdapter) {
        }

        open fun onBufferedPositionChanged(adapter: PlayerAdapter) {
        }

        open fun onDurationChanged(adapter: PlayerAdapter) {
        }

        open fun onVideoSizeChanged(adapter: PlayerAdapter, width: Int, height: Int) {
        }

        open fun onError(adapter: PlayerAdapter, errorCode: Int, errorMessage: String?) {
        }

        open fun onBufferingStateChanged(adapter: PlayerAdapter, start: Boolean) {
        }

        open fun onMetadataChanged(adapter: PlayerAdapter) {
        }
    }

    var callback: Callback? = null
        private set

    fun updateCallback(callback: Callback?) {
        this.callback = callback
    }

    open fun isPrepared(): Boolean = true

    abstract fun play()

    abstract fun pause()

    open fun next() {
    }

    open fun previous() {
    }

    open fun seekTo(positionInMs: Long) {
    }

    open fun updateProgressUpdatingEnabled(enable: Boolean) {
    }

    open fun isPlaying(): Boolean = false

    open val duration: Long get() = 0

    open val supportedActions: Long get() = 0x40L

    open val currentPosition: Long get() = 0

    open val bufferedPosition: Long get() = 0

    open fun onAttachedToHost(host: PlaybackGlueHost) {
    }

    open fun onDetachedFromHost() {
    }
}
