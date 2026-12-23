package com.campsite1191.cove.playback.exoplayer.selector

import androidx.media3.common.Format
import androidx.media3.common.TrackGroup
import androidx.media3.exoplayer.source.TrackGroupArray
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import androidx.media3.exoplayer.trackselection.ExoTrackSelection.Definition
import androidx.media3.common.MimeTypes
import com.campsite1191.cove.playback.exoplayer.selector.track.MediaTrack

import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame

/**
 * FARAJV5R #4: after a SABR reload, the video's selection was made with tracks of the source before (two groups, vp9 and avc) in the
 * new one's one group: ArrayIndexOutOfBoundsException, length=1, index=1. The tracks are the new groups'.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31])
class StaleRendererSelectionTest {
    private lateinit var mManager: TrackSelectorManager

    @Before
    fun setUp() {
        mManager = TrackSelectorManager(RuntimeEnvironment.getApplication())
    }

    @Test
    fun otherGroupsAreSelectedFromTheirOwnTracks() {
        val vp9 = video("247", MimeTypes.VIDEO_VP9, "vp9")
        val avc = video("136", MimeTypes.VIDEO_H264, "avc1.4d401f")
        mManager.selectTrack(savedAvc())

        val before = mManager.onSelectVideoTrack(
            TrackGroupArray(TrackGroup(vp9), TrackGroup(avc)), DefaultTrackSelector.Parameters.DEFAULT)

        assertNotNull(before)
        assertSame(avc, before!!.second.format)

        // The source after the reload: one group, avc again
        val reloaded = video("136", MimeTypes.VIDEO_H264, "avc1.4d401f")
        val after = mManager.onSelectVideoTrack(TrackGroupArray(TrackGroup(reloaded)),
            DefaultTrackSelector.Parameters.DEFAULT)

        assertNotNull(after)
        assertSame(reloaded, after!!.second.format)
    }

    /**
     * The track selected before isn't in the new groups: none of its own, the player's default (FARAJV5R #4's shape: index 1 of 1)
     */
    @Test
    fun aTrackNotInTheNewGroupsIsNoSelection() {
        val vp9 = video("247", MimeTypes.VIDEO_VP9, "vp9")
        val avc = video("136", MimeTypes.VIDEO_H264, "avc1.4d401f")
        mManager.selectTrack(savedAvc())
        mManager.onSelectVideoTrack(TrackGroupArray(TrackGroup(vp9), TrackGroup(avc)), DefaultTrackSelector.Parameters.DEFAULT)

        val after = mManager.onSelectVideoTrack(
            TrackGroupArray(TrackGroup(video("247", MimeTypes.VIDEO_VP9, "vp9"))), DefaultTrackSelector.Parameters.DEFAULT)

        assertNull(after)
    }

    /**
     * Fake format restored from the saved preferences
     */
    private fun savedAvc(): MediaTrack {
        val track = ExoFormatItem.fromVideoSpec("1280,720,30,avc", false)!!.track!!
        track.isSaved = true
        return track
    }

    private fun video(id: String, mimeType: String, codecs: String): Format =
        Format.Builder().setId(id).setSampleMimeType(mimeType).setCodecs(codecs).setAverageBitrate(2_000_000).setMaxInputSize(Format.NO_VALUE).setWidth(1280).setHeight(720).setFrameRate(30f).build()
}
