package com.campsite1191.cove.playback.exoplayer.errors

import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import com.campsite1191.cove.playback.exoplayer.selector.FormatItem

import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31])
class DecoderErrorFallbackTest {
    @Test
    fun vp9_4k_fallsBackToAvc1080() {
        assertAvc(1920, 1080, DecoderErrorFallback.getVideoFormat(video(MimeTypes.VIDEO_VP9, "vp9", 3840, 2160)))
    }

    @Test
    fun av1_1080_fallsBackToAvcOfTheSameSize() {
        assertAvc(1920, 1080, DecoderErrorFallback.getVideoFormat(video(MimeTypes.VIDEO_AV1, "av01.0.09M.08", 1920, 1080)))
    }

    @Test
    fun vp9_720_isNotRaisedTo1080() {
        assertAvc(1280, 720, DecoderErrorFallback.getVideoFormat(video(MimeTypes.VIDEO_VP9, "vp9", 1280, 720)))
    }

    @Test
    fun ultraWide_isSizedByItsWidth() {
        // 2560x1066 is 1440p by the app's labels
        assertAvc(1920, 1080, DecoderErrorFallback.getVideoFormat(video(MimeTypes.VIDEO_VP9, "vp9", 2560, 1066)))
    }

    @Test
    fun avc_goesASizeDown() {
        assertAvc(1280, 720, DecoderErrorFallback.getVideoFormat(video(MimeTypes.VIDEO_H264, "avc1.64002A", 1920, 1080)))
        assertAvc(854, 480, DecoderErrorFallback.getVideoFormat(video(MimeTypes.VIDEO_H264, "avc1.4D401F", 1280, 720)))
    }

    @Test
    fun avc_360_hasNothingSmaller() {
        assertNull(DecoderErrorFallback.getVideoFormat(video(MimeTypes.VIDEO_H264, "avc1.4D401E", 640, 360)))
    }

    @Test
    fun vp9_240_hasNoAvcThatSmall() {
        assertNull(DecoderErrorFallback.getVideoFormat(video(MimeTypes.VIDEO_VP9, "vp9", 426, 240)))
    }

    @Test
    fun unknownSize_nonAvc_fallsBackToAvc1080() {
        assertAvc(1920, 1080, DecoderErrorFallback.getVideoFormat(video(MimeTypes.VIDEO_VP9, "vp9", Format.NO_VALUE, Format.NO_VALUE)))
    }

    @Test
    fun unknownSize_avc_goesASizeDownFrom1080() {
        assertAvc(1280, 720, DecoderErrorFallback.getVideoFormat(video(MimeTypes.VIDEO_H264, "avc1.64002A", Format.NO_VALUE, Format.NO_VALUE)))
    }

    @Test
    fun unknownVideoFormat_hasNoFallback() {
        assertNull(DecoderErrorFallback.getVideoFormat(null))
    }

    @Test
    fun opus_fallsBackToAacInTheSameLanguage() {
        val format = DecoderErrorFallback.getAudioFormat(audio(MimeTypes.AUDIO_OPUS, "opus"), "en")!!

        assertEquals(FormatItem.TYPE_AUDIO, format.type)
        assertEquals("mp4a", format.track!!.format!!.codecs)
        assertEquals("en", format.language)
    }

    @Test
    fun opus_withTheDefaultLanguage_fallsBackToAacInTheDefaultLanguage() {
        val format = DecoderErrorFallback.getAudioFormat(audio(MimeTypes.AUDIO_OPUS, "opus"), null)!!

        assertEquals("mp4a", format.track!!.format!!.codecs)
        assertNull(format.language)
    }

    @Test
    fun aac_hasNoFallback() {
        assertNull(DecoderErrorFallback.getAudioFormat(audio(MimeTypes.AUDIO_AAC, "mp4a.40.2"), "en"))
    }

    @Test
    fun unknownAudioFormat_hasNoFallback() {
        assertNull(DecoderErrorFallback.getAudioFormat(null, "en"))
    }

    private fun assertAvc(width: Int, height: Int, format: FormatItem?) {
        val item = format!!
        val trackFormat = item.track!!.format!!

        assertEquals(FormatItem.TYPE_VIDEO, item.type)
        assertEquals("avc", trackFormat.codecs)
        assertEquals(width, item.width)
        assertEquals(height, item.height)
        assertEquals(60f, item.frameRate, 0f)
        // No id: matched as a limit, like a preset (see VideoTrack.inBounds)
        assertNull(trackFormat.id)
    }

    private fun video(mimeType: String, codecs: String, width: Int, height: Int): Format =
        Format.Builder().setId("id").setSampleMimeType(mimeType).setCodecs(codecs).setAverageBitrate(Format.NO_VALUE).setMaxInputSize(Format.NO_VALUE).setWidth(width).setHeight(height).setFrameRate(60f).build()

    private fun audio(mimeType: String, codecs: String): Format =
        Format.Builder().setId("id").setSampleMimeType(mimeType).setCodecs(codecs).setAverageBitrate(Format.NO_VALUE).setMaxInputSize(Format.NO_VALUE).setChannelCount(2).setSampleRate(48_000).setSelectionFlags(0).setLanguage("en").build()
}
