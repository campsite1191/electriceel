package com.campsite1191.cove.smartyoutubetv2.sabr.manifest

import androidx.media3.common.C
import androidx.media3.common.ColorInfo
import androidx.media3.common.MimeTypes
import com.campsite1191.cove.sharedutils.helpers.Helpers

/**
 * Color metadata for YouTube's video formats: Media3 passes it to the decoder (see
 * MediaFormatUtil#maybeSetColorInfo) and reads the transfer and bit depth for its HDR handling
 * (see MediaCodecVideoRenderer). SDR formats are BT.709 limited; YouTube's HDR formats are
 * BT.2020 PQ, 10-bit, Dolby Vision included.
 */
object VideoColorInfo {
    private val HDR_BT2020_PQ_10BIT = ColorInfo.Builder()
        .setColorSpace(C.COLOR_SPACE_BT2020)
        .setColorRange(C.COLOR_RANGE_LIMITED)
        .setColorTransfer(C.COLOR_TRANSFER_ST2084)
        .setLumaBitdepth(10)
        .setChromaBitdepth(10)
        .build()

    @JvmStatic
    fun of(id: String?, codecs: String?, sampleMimeType: String?): ColorInfo =
        if (isHdr(id, codecs, sampleMimeType)) HDR_BT2020_PQ_10BIT else ColorInfo.SDR_BT709_LIMITED

    @JvmStatic
    fun isHdr(id: String?, codecs: String?, sampleMimeType: String?): Boolean =
        isDolbyVision(codecs, sampleMimeType) || isHdrFormat(id, codecs)

    /**
     * Same rule as TrackSelectorUtil#isHdrFormat: an id takes precedence, its HDR ranges being
     * YouTube's webm (330-337) and mp4 (694-701) HDR itags; without one the codec string is read.
     */
    @JvmStatic
    fun isHdrFormat(id: String?, codecs: String?): Boolean {
        if (id == null) {
            return isHdrCodec(codecs)
        }

        val parsed = Helpers.parseInt(id)

        return parsed in 330..337 || parsed in 694..701
    }

    @JvmStatic
    fun isHdrCodec(codecs: String?): Boolean {
        if (codecs == null) {
            return false
        }

        return codecs == "vp9.2"
            || Helpers.endsWithAny(codecs, "10.0.110.09.18.09.0", "10.0.110.09.16.09.0", "hdr")
    }

    @JvmStatic
    fun isDolbyVision(codecs: String?, sampleMimeType: String?): Boolean =
        MimeTypes.VIDEO_DOLBY_VISION == sampleMimeType || isDvCodec(codecs)

    private fun isDvCodec(codecs: String?): Boolean {
        val codec = codecs?.lowercase() ?: return false

        return codec.startsWith("dvh1") || codec.startsWith("dvhe") || codec.startsWith("dvav")
    }
}
