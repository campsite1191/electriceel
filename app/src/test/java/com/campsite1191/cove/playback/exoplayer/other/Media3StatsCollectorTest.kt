package com.campsite1191.cove.playback.exoplayer.other

import android.app.Application
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.analytics.AnalyticsListener
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.Mockito.any
import org.mockito.Mockito.mock
import org.mockito.Mockito.times
import org.mockito.Mockito.verify
import org.mockito.Mockito.`when`
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class Media3StatsCollectorTest {
    @Test
    fun attachesListenersOnlyWhileEnabledAndDetachesOnRelease() {
        val collector = Media3StatsCollector(
            context = RuntimeEnvironment.getApplication(),
            protocolProvider = { "SABR" },
            videoRendererProvider = { null },
            afrHelperProvider = { null }
        )
        val player = mock(ExoPlayer::class.java)

        collector.onPlayerCreated(player)
        verify(player, times(0)).addAnalyticsListener(any(AnalyticsListener::class.java))
        assertFalse(collector.snapshot.value.visible)

        collector.updateEnabled(true)
        verify(player, times(2)).addAnalyticsListener(any(AnalyticsListener::class.java))
        assertTrue(collector.snapshot.value.visible)

        collector.updateEnabled(false)
        verify(player, times(2)).removeAnalyticsListener(any(AnalyticsListener::class.java))
        assertFalse(collector.snapshot.value.visible)

        collector.updateEnabled(true)
        collector.onPlayerReleased()
        verify(player, times(4)).removeAnalyticsListener(any(AnalyticsListener::class.java))
    }

    @Test
    fun formatHelpersHandleHdrBitrateAndTunneledRendering() {
        assertEquals("HDR10/PQ", formatHdrTransfer(C.COLOR_TRANSFER_ST2084))
        assertEquals("HLG", formatHdrTransfer(C.COLOR_TRANSFER_HLG))
        assertEquals("SDR", formatHdrTransfer(C.COLOR_TRANSFER_SDR))
        assertEquals("—", formatBitrate(0L))
        assertEquals("500 kbps", formatBitrate(500_000L))
        assertEquals("12.5 Mbps", formatBitrate(12_500_000L))
        assertEquals("2500.0 Mbps", formatBitrate(2_500_000_000L))

        val decoder = formatDecoderStats("c2.mtk.avc.decoder", 59.9f, 2, tunneled = true)
        assertTrue(decoder.contains("Tunneled"))
        assertTrue(decoder.contains("Dropped: 2"))

        val format = Format.Builder()
            .setWidth(3840)
            .setHeight(2160)
            .setFrameRate(60f)
            .setCodecs("av01.0.12M.08")
            .setAverageBitrate(15_000_000)
            .setId("399")
            .build()
        val video = formatVideoStats(format)
        assertTrue(video.contains("3840×2160@60"))
        assertTrue(video.contains("av01.0.12M.08"))
        assertTrue(video.contains("[399]"))
    }

    @Test
    fun bufferedAheadSentinelsRenderDashAndEos() {
        val renderer = mock(com.campsite1191.cove.playback.exoplayer.renderer.DebugInfoMediaCodecVideoRenderer::class.java)
        val player = mock(ExoPlayer::class.java)
        `when`(player.bufferedPosition).thenReturn(10_000L)
        `when`(player.currentPosition).thenReturn(5_000L)
        `when`(renderer.bufferedAheadUs).thenReturn(C.TIME_UNSET)

        val collector = Media3StatsCollector(
            context = RuntimeEnvironment.getApplication(),
            protocolProvider = { "SABR" },
            videoRendererProvider = { renderer },
            afrHelperProvider = { null }
        )
        collector.onPlayerCreated(player)
        collector.updateEnabled(true)
        assertTrue(collector.snapshot.value.bufferSummary.contains("Video —"))

        `when`(renderer.bufferedAheadUs).thenReturn(C.TIME_END_OF_SOURCE)
        collector.updateEnabled(false)
        collector.updateEnabled(true)
        assertTrue(collector.snapshot.value.bufferSummary.contains("Video EOS"))
    }
}
