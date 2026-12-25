package com.campsite1191.cove.playback.ui.glue

import android.content.Context

/**
 * Base class of the player glue: associates a [PlayerAdapter] with a [PlaybackGlueHost],
 * forwards the host's lifecycle and keeps the glue's callbacks.
 */
abstract class PlaybackGlue(val context: Context) {
    /**
     * Client for the glue's prepared, play and completion state.
     */
    open class PlayerCallback {
        open fun onPreparedStateChanged(glue: PlaybackGlue) {
        }

        open fun onPlayStateChanged(glue: PlaybackGlue) {
        }

        open fun onPlayCompleted(glue: PlaybackGlue) {
        }
    }

    private val playerCallbacks = ArrayList<PlayerCallback>()
    private var playbackGlueHost: PlaybackGlueHost? = null

    /**
     * The host the glue is attached to, null when detached.
     */
    val host: PlaybackGlueHost?
        get() = playbackGlueHost

    fun addPlayerCallback(playerCallback: PlayerCallback) {
        playerCallbacks.add(playerCallback)
    }

    fun removePlayerCallback(callback: PlayerCallback) {
        playerCallbacks.remove(callback)
    }

    protected val playerCallbacksValue: List<PlayerCallback>? get() = if (playerCallbacks.isEmpty()) null else ArrayList(playerCallbacks)

    open fun isPrepared(): Boolean = true

    open fun isPlaying(): Boolean = false

    open fun play() {
    }

    open fun playWhenPrepared() {
        if (isPrepared()) {
            play()
        } else {
            addPlayerCallback(object : PlayerCallback() {
                override fun onPreparedStateChanged(glue: PlaybackGlue) {
                    if (glue.isPrepared()) {
                        removePlayerCallback(this)
                        play()
                    }
                }
            })
        }
    }

    open fun pause() {
    }

    open fun next() {
    }

    open fun previous() {
    }

    fun updateHost(host: PlaybackGlueHost?) {
        if (playbackGlueHost === host) {
            return
        }
        playbackGlueHost?.attachToGlue(null)
        playbackGlueHost = host
        host?.attachToGlue(this)
    }

    protected open fun onHostStart() {
    }

    protected open fun onHostStop() {
    }

    protected open fun onHostResume() {
    }

    protected open fun onHostPause() {
    }

    open fun onAttachedToHost(host: PlaybackGlueHost) {
        playbackGlueHost = host
        host.updateHostCallback(object : PlaybackGlueHost.HostCallback() {
            override fun onHostStart() = this@PlaybackGlue.onHostStart()

            override fun onHostStop() = this@PlaybackGlue.onHostStop()

            override fun onHostResume() = this@PlaybackGlue.onHostResume()

            override fun onHostPause() = this@PlaybackGlue.onHostPause()

            override fun onHostDestroy() = updateHost(null)
        })
    }

    open fun onDetachedFromHost() {
        playbackGlueHost?.updateHostCallback(null)
        playbackGlueHost = null
    }
}
