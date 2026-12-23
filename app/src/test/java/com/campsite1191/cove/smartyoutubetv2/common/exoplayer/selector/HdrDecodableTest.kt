package com.campsite1191.cove.playback.exoplayer.selector

import android.media.MediaCodecInfo.CodecCapabilities
import android.media.MediaCodecInfo.CodecProfileLevel
import android.media.MediaFormat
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
 * Whether the HDR formats are shown: a hardware decoder lists VP9 profile 2 or AV1 Main 10 (see
 * TrackSelectorUtil#isVP9HdrDecodable). The decoders are shield2's (a darcy on Android 11, dumpsys media.player).
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31])
class HdrDecodableTest {
    companion object {
        private const val VP9_LEVEL_5 = 0x100
        private const val VP9_LEVEL_51 = 0x200
        private const val AV1_LEVEL_51 = 0x1000

        private fun decoder(name: String, mimeType: String, vararg profileLevels: CodecProfileLevel): MediaCodecInfo {
            val capabilities = CodecCapabilitiesBuilder.newBuilder()
                .setMediaFormat(MediaFormat.createVideoFormat(mimeType, 3840, 2160))
                .setColorFormats(intArrayOf(CodecCapabilities.COLOR_FormatYUV420Flexible))
                .setProfileLevels(profileLevels)
                .build()

            val softwareOnly = name.startsWith("OMX.google.") || name.startsWith("c2.android.")

            return MediaCodecInfo.newInstance(
                name, mimeType, mimeType, capabilities,
                !softwareOnly, softwareOnly, !softwareOnly, false, false
            )
        }

        private fun profile(profile: Int, level: Int): CodecProfileLevel {
            val result = CodecProfileLevel()
            result.profile = profile
            result.level = level
            return result
        }
    }

    @Test
    fun shieldVP9_profile0Only_noHdr() {
        val nvidia = decoder("OMX.Nvidia.vp9.decode", MimeTypes.VIDEO_VP9, profile(CodecProfileLevel.VP9Profile0, VP9_LEVEL_51))
        // Lists profile 2, but is software: 2048x2048 at most, in 8-bit colours
        val google = decoder(
            "OMX.google.vp9.decoder",
            MimeTypes.VIDEO_VP9,
            profile(CodecProfileLevel.VP9Profile0, VP9_LEVEL_5),
            profile(CodecProfileLevel.VP9Profile2, VP9_LEVEL_5),
            profile(CodecProfileLevel.VP9Profile2HDR, VP9_LEVEL_5),
            profile(CodecProfileLevel.VP9Profile2HDR10Plus, VP9_LEVEL_5)
        )

        assertFalse(TrackSelectorUtil.isVP9HdrDecodable(listOf(nvidia, google)))
    }

    @Test
    fun hardwareVP9Profile2_hdr() {
        assertTrue(TrackSelectorUtil.isVP9HdrDecodable(listOf(decoder("c2.amlogic.vp9.decoder", MimeTypes.VIDEO_VP9, profile(CodecProfileLevel.VP9Profile2, VP9_LEVEL_51)))))
        assertTrue(TrackSelectorUtil.isVP9HdrDecodable(listOf(decoder("c2.amlogic.vp9.decoder", MimeTypes.VIDEO_VP9, profile(CodecProfileLevel.VP9Profile2HDR, VP9_LEVEL_51)))))
    }

    /**
     * It says nothing: the formats are shown, as before
     */
    @Test
    fun hardwareWithoutProfiles_hdr() {
        assertTrue(TrackSelectorUtil.isVP9HdrDecodable(listOf(decoder("OMX.vendor.vp9.decoder", MimeTypes.VIDEO_VP9))))
    }

    @Test
    fun decodersUnread_hdr() {
        assertTrue(TrackSelectorUtil.isVP9HdrDecodable(null))
        assertTrue(TrackSelectorUtil.isAV1HdrDecodable(null))
    }

    /**
     * A Shield has no AV1 decoder
     */
    @Test
    fun noDecoder_noHdr() {
        assertFalse(TrackSelectorUtil.isAV1HdrDecodable(emptyList()))
    }

    @Test
    fun av1_main10() {
        assertFalse(
            TrackSelectorUtil.isAV1HdrDecodable(
                listOf(
                    decoder("c2.amlogic.av1.decoder", MimeTypes.VIDEO_AV1, profile(CodecProfileLevel.AV1ProfileMain8, AV1_LEVEL_51)),
                    decoder("c2.android.av1.decoder", MimeTypes.VIDEO_AV1, profile(CodecProfileLevel.AV1ProfileMain10, AV1_LEVEL_51))
                )
            )
        )
        assertTrue(TrackSelectorUtil.isAV1HdrDecodable(listOf(decoder("c2.amlogic.av1.decoder", MimeTypes.VIDEO_AV1, profile(CodecProfileLevel.AV1ProfileMain10HDR10, AV1_LEVEL_51)))))
    }
}
