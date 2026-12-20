package com.campsite1191.cove.smartyoutubetv2.common.utils

import com.campsite1191.cove.sharedutils.helpers.Helpers
import com.campsite1191.cove.smartyoutubetv2.common.app.models.data.Video
import java.util.regex.Pattern

class ClickbaitRemover private constructor() {
    companion object {
        const val THUMB_QUALITY_DEFAULT = 0
        const val THUMB_QUALITY_START = 1
        const val THUMB_QUALITY_MIDDLE = 2
        const val THUMB_QUALITY_END = 3

        // Also the variant of a thumbnail test (e.g. "sddefault_custom_2.jpg"): the frames are there with its query too
        private val THUMB_QUALITY_PATTERN: Pattern = Pattern.compile("/(hq1|hq2|hq3|hqdefault|mqdefault|sddefault|hq720|maxresdefault)(_custom_\\d+)?\\.")

        @JvmStatic
        fun updateThumbnail(thumbUrl: String?, thumbQuality: Int): String? {
            if (thumbUrl == null || thumbQuality == THUMB_QUALITY_DEFAULT) {
                return thumbUrl
            }

            val quality = when (thumbQuality) {
                THUMB_QUALITY_START -> "hq1"
                THUMB_QUALITY_MIDDLE -> "hq2"
                THUMB_QUALITY_END -> "hq3"
                else -> "hqdefault"
            }

            return Helpers.replace(thumbUrl, THUMB_QUALITY_PATTERN, "/$quality.")
        }

        @JvmStatic
        fun updateThumbnail(video: Video?, thumbQuality: Int): String? {
            if (video == null) {
                return null
            }

            if (video.isLive || video.isUpcoming || video.altCardImageUrl != null) { // priority to DeArrow
                return video.getCardImageUrl()
            }

            return updateThumbnail(video.getCardImageUrl(), thumbQuality)
        }
    }
}
