package com.campsite1191.cove.smartyoutubetv2.common.exoplayer.selector;

import androidx.media3.exoplayer.mediacodec.MediaCodecInfo;
import androidx.media3.exoplayer.mediacodec.MediaCodecSelector;
import androidx.media3.exoplayer.mediacodec.MediaCodecUtil;
import android.util.Log;
import com.campsite1191.cove.smartyoutubetv2.common.exoplayer.renderer.TvRenderersFactory;

import java.util.ArrayList;
import java.util.List;

/**
 * Selects the device's software decoders when software decoding is forced (see
 * {@link TvRenderersFactory}): Media3's MediaCodecInfo#softwareOnly, the platform's own flag on Android 10+, rather than a list of
 * hardware codec name prefixes.
 */
public class SoftwareMediaCodecSelector implements MediaCodecSelector {
    private static final String TAG = SoftwareMediaCodecSelector.class.getSimpleName();

    @Override
    public List<MediaCodecInfo> getDecoderInfos(String mimeType, boolean requiresSecureDecoder, boolean requiresTunnelingDecoder) throws MediaCodecUtil.DecoderQueryException {
        List<MediaCodecInfo> codecInfos = MediaCodecUtil.getDecoderInfos(
                mimeType, requiresSecureDecoder, requiresTunnelingDecoder);
        List<MediaCodecInfo> filteredCodecInfos = new ArrayList<>();

        for (MediaCodecInfo codecInfo : codecInfos) {
            Log.d(TAG, "Checking codec: " + codecInfo);

            if (codecInfo.softwareOnly) {
                filteredCodecInfos.add(codecInfo);
            }
        }

        return filteredCodecInfos;
    }
}