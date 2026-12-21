package com.campsite1191.cove.smartyoutubetv2.sabr.manifest

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaFormat
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaItemFormatInfo
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.Mockito.`when`
import org.mockito.Mockito.mock
import org.robolectric.annotation.Config

/**
 * A live stream with its DVR turned off (YouTube's "Station" is one) is played at one position only, 10 s behind its head: a rewind
 * of 80 s held the picture for 3.8 s and played on from the live edge (upstream SmartTube #6597, 2026-12-09). The manifest says so
 * from its answer (see SabrManifest#isPinnedToLiveEdge), and the app makes no seek back on it.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [31])
class SabrManifestPinnedLiveTest {
    @Test
    fun aLiveStreamWithItsDvrOffIsPinned() {
        assertTrue(manifest(true, true).isPinnedToLiveEdge())
    }

    @Test
    fun aLiveStreamWithItsDvrOnIsntPinned() {
        assertFalse(manifest(true, false).isPinnedToLiveEdge())
    }

    /**
     * E.g. one that ended, played as a video: it's rewound as any video
     */
    @Test
    fun aVideoThatIsntLiveIsntPinned() {
        assertFalse(manifest(false, true).isPinnedToLiveEdge())
        assertFalse(manifest(false, false).isPinnedToLiveEdge())
    }

    /**
     * Its audio format as TV answers it (no URL, no index range)
     */
    private fun manifest(isLive: Boolean, isLiveDvrDisabled: Boolean): SabrManifest {
        val format = mock(MediaFormat::class.java)
        `when`(format.iTag).thenReturn("140")
        `when`(format.mimeType).thenReturn("audio/mp4; codecs=\"mp4a.40.2\"")
        `when`(format.targetDurationSec).thenReturn(if (isLive) 5 else 0)
        `when`(format.globalSegmentList).thenReturn(null) // a mock's empty list is an OTF format's
        `when`(format.segmentUrlList).thenReturn(null)

        val formatInfo = mock(MediaItemFormatInfo::class.java)
        val clientInfo = mock(MediaItemFormatInfo.ClientInfo::class.java)
        `when`(clientInfo.clientName).thenReturn("TVHTML5")
        `when`(clientInfo.clientVersion).thenReturn("test")
        `when`(clientInfo.osName).thenReturn("")
        `when`(clientInfo.osVersion).thenReturn("")
        `when`(formatInfo.clientInfo).thenReturn(clientInfo)
        `when`(formatInfo.lengthSeconds).thenReturn(if (isLive) "0" else "60")
        `when`(formatInfo.isLive).thenReturn(isLive)
        `when`(formatInfo.isLiveDvrDisabled).thenReturn(isLiveDvrDisabled)
        `when`(formatInfo.videoId).thenReturn("iioKLQTmkIk")
        `when`(formatInfo.serverAbrStreamingUrl).thenReturn("https://media.example/videoplayback")
        `when`(formatInfo.videoPlaybackUstreamerConfig).thenReturn("Cg==")
        `when`(formatInfo.adaptiveFormats).thenReturn(listOf(format))
        `when`(formatInfo.subtitles).thenReturn(emptyList())
        `when`(formatInfo.startSegmentTimeUs).thenReturn(361_090_961_000L)
        `when`(formatInfo.startSegmentNum).thenReturn(72_217)
        `when`(formatInfo.segmentDurationUs).thenReturn(5_000_092)

        return SabrManifestBuilder().build(formatInfo)
    }
}
