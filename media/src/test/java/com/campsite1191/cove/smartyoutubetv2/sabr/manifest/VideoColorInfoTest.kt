package com.campsite1191.cove.smartyoutubetv2.sabr.manifest

import androidx.media3.common.C
import androidx.media3.common.ColorInfo
import androidx.media3.common.MimeTypes
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [31])
class VideoColorInfoTest {
    @Test
    fun sdrIsBt709Limited() {
        assertEquals(
            ColorInfo.SDR_BT709_LIMITED,
            VideoColorInfo.of("137", "avc1.640028", MimeTypes.VIDEO_H264)
        )
    }

    @Test
    fun hdrIsBt2020PqTenBit() {
        val info = VideoColorInfo.of("337", "vp9.2", MimeTypes.VIDEO_VP9)

        assertEquals(C.COLOR_SPACE_BT2020, info.colorSpace)
        assertEquals(C.COLOR_RANGE_LIMITED, info.colorRange)
        assertEquals(C.COLOR_TRANSFER_ST2084, info.colorTransfer)
        assertEquals(10, info.lumaBitdepth)
        assertEquals(10, info.chromaBitdepth)
    }

    @Test
    fun hdrItagRangesAndCodecStrings() {
        assertEquals(C.COLOR_TRANSFER_ST2084, VideoColorInfo.of("330", "vp9", MimeTypes.VIDEO_VP9).colorTransfer)
        assertEquals(C.COLOR_TRANSFER_ST2084, VideoColorInfo.of("694", "av01.0.08M.10", MimeTypes.VIDEO_AV1).colorTransfer)
        assertEquals(C.COLOR_TRANSFER_ST2084, VideoColorInfo.of(null, "av01.0.08M.10.0.110.09.16.09.0", MimeTypes.VIDEO_AV1).colorTransfer)
        assertEquals(
            ColorInfo.SDR_BT709_LIMITED,
            VideoColorInfo.of("248", "vp9", MimeTypes.VIDEO_VP9)
        )
    }

    @Test
    fun dolbyVisionIsHdr() {
        val info = VideoColorInfo.of("778", "dvhe.05.06", MimeTypes.VIDEO_DOLBY_VISION)

        assertEquals(C.COLOR_SPACE_BT2020, info.colorSpace)
        assertEquals(C.COLOR_TRANSFER_ST2084, info.colorTransfer)
        assertEquals(10, info.lumaBitdepth)
    }
}
