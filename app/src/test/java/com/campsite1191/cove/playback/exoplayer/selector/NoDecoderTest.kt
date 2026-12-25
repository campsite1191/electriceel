package com.campsite1191.cove.playback.exoplayer.selector

import android.media.MediaCodecInfo.CodecCapabilities
import android.media.MediaFormat
import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import androidx.media3.exoplayer.mediacodec.MediaCodecInfo
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.MediaCodecInfoBuilder.CodecCapabilitiesBuilder

/**
 * A video type the device has no decoder for is left out, even with every format unlocked (see TrackSelectorUtil#hasNoDecoder).
 * HYWXH932 #1-#3: an AV1 720p30 preset on a box with no video/av01 failed at decoder init 9 times.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31])
class NoDecoderTest {
    companion object {
        private val ALLWINNER_AVC = decoder("OMX.allwinner.video.decoder.avc", MimeTypes.VIDEO_H264)
        private val ALLWINNER_VP9 = decoder("OMX.allwinner.video.decoder.vp9", MimeTypes.VIDEO_VP9)

        private fun decoder(name: String, mimeType: String): MediaCodecInfo {
            val capabilities = CodecCapabilitiesBuilder.newBuilder()
                .setMediaFormat(MediaFormat.createVideoFormat(mimeType, 3840, 2160))
                .setColorFormats(intArrayOf(CodecCapabilities.COLOR_FormatYUV420Flexible))
                .build()

            return MediaCodecInfo.newInstance(name, mimeType, mimeType, capabilities, false, false, false, false, false)
        }
    }

    @Test
    fun av1OnABoxWithNone_hasNoDecoder() {
        assertTrue(TrackSelectorUtil.hasNoDecoder(emptyList(), listOf(ALLWINNER_AVC)))
    }

    @Test
    fun vp9WithItsDecoder_isKept() {
        assertFalse(TrackSelectorUtil.hasNoDecoder(listOf(ALLWINNER_VP9), listOf(ALLWINNER_AVC)))
    }

    /**
     * No AVC decoder listed either: the list says nothing (e.g. a test's), nothing's left out
     */
    @Test
    fun anEmptyList_saysNothing() {
        assertFalse(TrackSelectorUtil.hasNoDecoder(emptyList(), emptyList()))
        assertFalse(TrackSelectorUtil.hasNoDecoder(null, listOf(ALLWINNER_AVC)))
    }

    @Test
    fun audioAndDolbyVision_areNotChecked() {
        assertFalse(TrackSelectorUtil.hasNoDecoder(Format.Builder().setId("251").setSampleMimeType(MimeTypes.AUDIO_OPUS).setCodecs("opus").setAverageBitrate(160_000).setMaxInputSize(Format.NO_VALUE).setChannelCount(2).setSampleRate(48_000).setSelectionFlags(0).setLanguage("en").build()))
        assertFalse(TrackSelectorUtil.hasNoDecoder(Format.Builder().setId("dv").setSampleMimeType(MimeTypes.VIDEO_DOLBY_VISION).setCodecs("dvhe.05.06").setAverageBitrate(8_000_000).setMaxInputSize(Format.NO_VALUE).setWidth(3840).setHeight(2160).setFrameRate(24f).build()))
    }
}
