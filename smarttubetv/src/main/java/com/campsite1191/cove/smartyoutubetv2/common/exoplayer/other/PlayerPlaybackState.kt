package com.campsite1191.cove.smartyoutubetv2.common.exoplayer.other

import androidx.media3.common.Player
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * The playback state as a Flow: every player event (see [PlaybackState.of]), and the position
 * ticked every [tickMs] only while playing - a position is continuous, it has no change event.
 */
fun Player.playbackState(tickMs: Long = 500): Flow<PlaybackState> = callbackFlow {
    val player = this@playbackState

    fun push() {
        trySend(PlaybackState.of(player))
    }

    val listener = object : Player.Listener {
        override fun onEvents(player: Player, events: Player.Events) {
            push()
        }
    }

    addListener(listener)

    val ticker = launch {
        while (isActive) {
            delay(tickMs)
            if (player.isPlaying) {
                push()
            }
        }
    }

    push()

    awaitClose {
        removeListener(listener)
        ticker.cancel()
    }
}.conflate().distinctUntilChanged()

/**
 * Collects the playback state for the Java side, which has no coroutine scope of its own:
 * [observe] from the UI thread, [release] when the player is released.
 */
class PlaybackStateWatcher(
    private val player: Player,
    private val tickMs: Long = 500,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    fun observe(onState: (PlaybackState) -> Unit): Job = scope.launch {
        player.playbackState(tickMs).collect { onState(it) }
    }

    fun release() {
        scope.cancel()
    }
}
