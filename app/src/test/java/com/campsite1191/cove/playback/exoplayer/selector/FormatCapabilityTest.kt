package com.campsite1191.cove.playback.exoplayer.selector

import android.media.MediaCodecInfo.CodecCapabilities
import android.media.MediaCodecInfo.CodecProfileLevel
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
 * Media3's decoder capability checks: profile/level from the codec string and size/rate, hardware flag from MediaCodecInfo rather
 * than a codec name prefix (see TrackSelectorUtil#isFormatSupportedByHardwareDecoder and #isHdrFormatDecodable).
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31])
class FormatCapabilityTest {
    companion object {
        private const val VP9_LEVEL_51 = 0x200
        private const val AV1_LEVEL_51 = 0x1000

        private fun video(mimeType: String, codecs: String): Format = Format.Builder()
            .setSampleMimeType(mimeType)
            .setCodecs(codecs)
            .build()

        private fun hdrVideo(id: String, mimeType: String, codecs: String): Format = Format.Builder()
            .setId(id)
            .setSampleMimeType(mimeType)
            .setCodecs(codecs)
            .build()

        private fun decoder(
            name: String,
            mimeType: String,
            width: Int,
            height: Int,
            vararg profileLevels: CodecProfileLevel
        ): MediaCodecInfo {
            val capabilities = CodecCapabilitiesBuilder.newBuilder()
                .setMediaFormat(MediaFormat.createVideoFormat(mimeType, width, height))
                .setColorFormats(intArrayOf(CodecCapabilities.COLOR_FormatYUV420Flexible))
                .setProfileLevels(profileLevels)
                .build()
            val softwareOnly = name.startsWith("OMX.google.") || name.startsWith("c2.android.")

            return MediaCodecInfo.newInstance(
                name, mimeType, mimeType, capabilities,
                !softwareOnly, softwareOnly, !softwareOnly, false, false
            )
        }

        private fun profile(profile: Int, level: Int): CodecProfileLevel = CodecProfileLevel().apply {
            this.profile = profile
            this.level = level
        }
    }

    @Test
    fun hardwareDecoderRequired() {
        val format = video(MimeTypes.VIDEO_VP9, "vp9")

        assertTrue(
            TrackSelectorUtil.isFormatSupportedByHardwareDecoder(
                null,
                format,
                listOf(decoder("c2.amlogic.vp9.decoder", MimeTypes.VIDEO_VP9, 3840, 2160))
            )
        )
        assertFalse(
            TrackSelectorUtil.isFormatSupportedByHardwareDecoder(
                null,
                format,
                listOf(decoder("c2.android.vp9.decoder", MimeTypes.VIDEO_VP9, 3840, 2160))
            )
        )
    }

    @Test
    fun unreadDecoderListKeepsFormat() {
        val format = video(MimeTypes.VIDEO_VP9, "vp9")

        assertTrue(TrackSelectorUtil.isFormatSupportedByHardwareDecoder(null, format, null))
        assertTrue(TrackSelectorUtil.isHdrFormatDecodable(null, hdrVideo("337", MimeTypes.VIDEO_VP9, "vp9.2"), null))
    }

    /**
     * YouTube's HDR VP9 codec string is "vp9.2", which Media3 can't parse: the decoder's profile decides
     */
    @Test
    fun vp9HdrNeedsHardwareProfile2() {
        val format = hdrVideo("337", MimeTypes.VIDEO_VP9, "vp9.2")

        assertTrue(
            TrackSelectorUtil.isHdrFormatDecodable(
                null,
                format,
                listOf(
                    decoder(
                        "c2.amlogic.vp9.decoder",
                        MimeTypes.VIDEO_VP9,
                        3840,
                        2160,
                        profile(CodecProfileLevel.VP9Profile2, VP9_LEVEL_51)
                    )
                )
            )
        )
        assertFalse(
            TrackSelectorUtil.isHdrFormatDecodable(
                null,
                format,
                listOf(
                    decoder(
                        "OMX.Nvidia.vp9.decode",
                        MimeTypes.VIDEO_VP9,
                        3840,
                        2160,
                        profile(CodecProfileLevel.VP9Profile0, VP9_LEVEL_51)
                    )
                )
            )
        )
        // Software decoders don't count, even when they list profile 2
        assertFalse(
            TrackSelectorUtil.isHdrFormatDecodable(
                null,
                format,
                listOf(
                    decoder(
                        "OMX.google.vp9.decoder",
                        MimeTypes.VIDEO_VP9,
                        3840,
                        2160,
                        profile(CodecProfileLevel.VP9Profile2, VP9_LEVEL_51)
                    )
                )
            )
        )
    }

    @Test
    fun av1HdrNeedsMain10Hardware() {
        val format = hdrVideo("699", MimeTypes.VIDEO_AV1, "av01.0.08M.10")

        assertTrue(
            TrackSelectorUtil.isHdrFormatDecodable(
                null,
                format,
                listOf(
                    decoder(
                        "c2.amlogic.av1.decoder",
                        MimeTypes.VIDEO_AV1,
                        3840,
                        2160,
                        profile(CodecProfileLevel.AV1ProfileMain10, AV1_LEVEL_51)
                    )
                )
            )
        )
        assertFalse(
            TrackSelectorUtil.isHdrFormatDecodable(
                null,
                format,
                listOf(
                    decoder(
                        "c2.amlogic.av1.decoder",
                        MimeTypes.VIDEO_AV1,
                        3840,
                        2160,
                        profile(CodecProfileLevel.AV1ProfileMain8, AV1_LEVEL_51)
                    ),
                    decoder(
                        "c2.android.av1.decoder",
                        MimeTypes.VIDEO_AV1,
                        3840,
                        2160,
                        profile(CodecProfileLevel.AV1ProfileMain10, AV1_LEVEL_51)
                    )
                )
            )
        )
    }

    @Test
    fun decoderWithoutProfilesIsTaken() {
        val format = hdrVideo("337", MimeTypes.VIDEO_VP9, "vp9.2")

        assertTrue(
            TrackSelectorUtil.isHdrFormatDecodable(
                null,
                format,
                listOf(
                    decoder("OMX.vendor.vp9.decoder", MimeTypes.VIDEO_VP9, 3840, 2160)
                )
            )
        )
    }
}
