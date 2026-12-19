package com.liskovsoft.smartyoutubetv2.tv.ui.modern.playback

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * What the player overlay shows, from media3's [Player] and nothing else: the overlay is a function of it.
 */
data class PlayerState(
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val positionMs: Long = 0,
    val durationMs: Long = 0,
    val bufferedMs: Long = 0,
    val speed: Float = 1f,
    val error: String? = null,
) {
    val remainingMs: Long get() = (durationMs - positionMs).coerceAtLeast(0)
}

/**
 * The [Player] as UI state: its events become a [StateFlow], the UI's commands go back to it.
 */
class PlayerViewModel : ViewModel() {
    private val _state = MutableStateFlow(PlayerState())
    val state: StateFlow<PlayerState> = _state.asStateFlow()
    private var player: Player? = null
    private val listener = object : Player.Listener {
        override fun onEvents(player: Player, events: Player.Events) {
            update(player)
        }

        override fun onPlayerError(error: PlaybackException) {
            _state.update { it.copy(error = error.message) }
        }
    }

    init {
        // The position isn't an event: read while the player runs
        viewModelScope.launch {
            while (isActive) {
                player?.let { update(it) }
                delay(POSITION_TICK_MS)
            }
        }
    }

    fun attach(player: Player) {
        detach()
        this.player = player
        player.addListener(listener)
        update(player)
    }

    fun detach() {
        player?.removeListener(listener)
        player = null
    }

    fun playPause() {
        val player = player ?: return
        if (player.isPlaying) player.pause() else player.play()
    }

    fun seekTo(positionMs: Long) {
        player?.seekTo(positionMs.coerceAtLeast(0))
    }

    fun seekBy(deltaMs: Long) {
        val player = player ?: return
        seekTo((player.currentPosition + deltaMs).coerceIn(0, player.duration.coerceAtLeast(0)))
    }

    fun setSpeed(speed: Float) {
        player?.setPlaybackSpeed(speed)
    }

    private fun update(player: Player) {
        _state.update {
            it.copy(
                isPlaying = player.isPlaying,
                isBuffering = player.playbackState == Player.STATE_BUFFERING,
                positionMs = player.currentPosition,
                durationMs = player.duration.coerceAtLeast(0),
                bufferedMs = player.bufferedPosition,
                speed = player.playbackParameters.speed,
            )
        }
    }

    override fun onCleared() {
        detach()
    }

    private companion object {
        private const val POSITION_TICK_MS = 500L
    }
}
