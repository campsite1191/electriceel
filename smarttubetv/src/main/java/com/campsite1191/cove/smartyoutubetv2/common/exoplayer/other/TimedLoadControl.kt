package com.campsite1191.cove.smartyoutubetv2.common.exoplayer.other

import androidx.media3.exoplayer.LoadControl
import androidx.media3.exoplayer.analytics.PlayerId
import androidx.media3.exoplayer.source.TrackGroupArray
import androidx.media3.exoplayer.trackselection.ExoTrackSelection
import androidx.media3.exoplayer.upstream.Allocator

/**
 * The player's load control: a source that loads to be prepared always loads till its tracks are selected
 * (see #shouldContinueLoading).
 * On Media3's LoadControl: the player calls the PlayerId/Parameters forms, whose interface defaults delegate to the deprecated
 * no-arg ones and throw there, so they are the ones overridden here.
 */
class TimedLoadControl(private val loadControl: LoadControl) : LoadControl {
    /**
     * Since the player was prepared or stopped: the tracks were selected, so the byte target is the buffer's (see
     * DefaultLoadControl#onTracksSelected)
     */
    @Volatile
    private var isTracksSelected = false

    override fun onPrepared(playerId: PlayerId) {
        isTracksSelected = false
        loadControl.onPrepared(playerId)
    }

    override fun onTracksSelected(
        parameters: LoadControl.Parameters,
        trackGroups: TrackGroupArray,
        trackSelections: Array<ExoTrackSelection>
    ) {
        loadControl.onTracksSelected(parameters, trackGroups, trackSelections)
        isTracksSelected = true
    }

    override fun onStopped(playerId: PlayerId) {
        isTracksSelected = false
        loadControl.onStopped(playerId)
    }

    override fun onReleased(playerId: PlayerId) {
        isTracksSelected = false
        loadControl.onReleased(playerId)
    }

    override fun getAllocator(playerId: PlayerId): Allocator = loadControl.getAllocator(playerId)

    override fun getBackBufferDurationUs(playerId: PlayerId): Long = loadControl.getBackBufferDurationUs(playerId)

    override fun retainBackBufferFromKeyframe(playerId: PlayerId): Boolean =
        loadControl.retainBackBufferFromKeyframe(playerId)

    override fun shouldContinueLoading(parameters: LoadControl.Parameters): Boolean {
        var isLoading = loadControl.shouldContinueLoading(parameters)

        // Asked before the tracks are selected, the source still preparing: DefaultLoadControl's byte target is 0 till they are (see
        // DefaultLoadControl#reset), reached at 0 bytes, and the high buffers put the bytes before the time (see
        // PlayerFactory#applyByteLimit), so it says no. A DASH or SABR source is prepared without loading, an HLS one loads
        // its first segment to learn its tracks: with the high-bitrate HLS merged in (dash+hls), it never was. 20TP218P: four starts
        // after its playlists loaded, "loading held, buffered 0.0 s, 0 MB" for 11-59 s each, none played.
        if (!isLoading && !isTracksSelected) {
            isLoading = true
        }
        return isLoading
    }

    override fun shouldStartPlayback(parameters: LoadControl.Parameters): Boolean =
        loadControl.shouldStartPlayback(parameters)
}
