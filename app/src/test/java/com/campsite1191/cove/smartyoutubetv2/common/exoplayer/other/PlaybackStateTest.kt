package com.campsite1191.cove.playback.exoplayer.other

import android.os.Looper
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.SimpleBasePlayer
import androidx.media3.common.Tracks
import androidx.media3.exoplayer.source.SinglePeriodTimeline
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The immutable snapshot the controls read: [PlaybackState.of] maps the player's state one to one.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31])
class PlaybackStateTest {
    @Test
    fun playingIsNotBufferingNorEnded() {
        val state = PlaybackState.of(
            player {
                setPlayWhenReady(true, Player.PLAY_WHEN_READY_CHANGE_REASON_USER_REQUEST)
                setPlaybackState(Player.STATE_READY)
            }
        )

        assertTrue(state.playWhenReady)
        assertTrue(state.isPlaying)
        assertFalse(state.isBuffering)
        assertFalse(state.hasEnded)
        assertEquals(Player.STATE_READY, state.playbackState)
    }

    @Test
    fun bufferingIsNotPlaying() {
        val state = PlaybackState.of(
            player {
                setPlayWhenReady(true, Player.PLAY_WHEN_READY_CHANGE_REASON_USER_REQUEST)
                setPlaybackState(Player.STATE_BUFFERING)
            }
        )

        assertFalse(state.isPlaying)
        assertTrue(state.isBuffering)
    }

    @Test
    fun ended() {
        val state = PlaybackState.of(
            player {
                setPlayWhenReady(true, Player.PLAY_WHEN_READY_CHANGE_REASON_USER_REQUEST)
                setPlaybackState(Player.STATE_ENDED)
            }
        )

        assertTrue(state.hasEnded)
        assertFalse(state.isBuffering)
    }

    @Test
    fun positionAndSpeed() {
        val state = PlaybackState.of(
            player {
                setPlaybackState(Player.STATE_READY)
                setContentPositionMs(42_000)
                setPlaybackParameters(PlaybackParameters(1.5f))
            }
        )

        assertEquals(42_000, state.positionMs)
        assertEquals(1.5f, state.speed, 0.001f)
    }

    private fun player(block: SimpleBasePlayer.State.Builder.() -> Unit): SimpleBasePlayer {
        // A playlist is required for any state but idle or ended
        val builder = SimpleBasePlayer.State.Builder()
            .setPlaylist(TIMELINE, Tracks.EMPTY, MediaMetadata.EMPTY)
            .setCurrentMediaItemIndex(0)
            .apply(block)

        return TestPlayer(builder.build())
    }

    private class TestPlayer(private val state: SimpleBasePlayer.State) : SimpleBasePlayer(Looper.getMainLooper()) {
        override fun getState(): SimpleBasePlayer.State = state
    }

    companion object {
        private val TIMELINE = SinglePeriodTimeline(
            60_000_000L,
            true,
            false,
            false,
            null,
            MediaItem.fromUri("https://example.com/video")
        )
    }
}
