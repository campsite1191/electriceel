package com.campsite1191.cove.smartyoutubetv2.common.exoplayer.selector

import android.util.Log
import androidx.media3.exoplayer.mediacodec.MediaCodecInfo
import androidx.media3.exoplayer.mediacodec.MediaCodecSelector
import androidx.media3.exoplayer.mediacodec.MediaCodecUtil
import com.campsite1191.cove.smartyoutubetv2.common.exoplayer.renderer.TvRenderersFactory

/**
 * Selects the device's software decoders when software decoding is forced (see
 * [TvRenderersFactory]): Media3's MediaCodecInfo#softwareOnly, the platform's own flag on Android 10+, rather than a list of
 * hardware codec name prefixes.
 */
class SoftwareMediaCodecSelector : MediaCodecSelector {
    override fun getDecoderInfos(
        mimeType: String,
        requiresSecureDecoder: Boolean,
        requiresTunnelingDecoder: Boolean
    ): List<MediaCodecInfo> {
        val codecInfos = MediaCodecUtil.getDecoderInfos(mimeType, requiresSecureDecoder, requiresTunnelingDecoder)
        val filteredCodecInfos = ArrayList<MediaCodecInfo>()

        for (codecInfo in codecInfos) {
            Log.d(TAG, "Checking codec: $codecInfo")

            if (codecInfo.softwareOnly) {
                filteredCodecInfos.add(codecInfo)
            }
        }

        return filteredCodecInfos
    }

    private companion object {
        const val TAG = "SoftwareMediaCodecSelector"
    }
}
