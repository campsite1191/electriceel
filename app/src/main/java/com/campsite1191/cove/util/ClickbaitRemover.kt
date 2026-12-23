package com.campsite1191.cove.util

import com.campsite1191.cove.model.Video
import com.campsite1191.cove.util.helpers.Helpers

class ClickbaitRemover private constructor() {
    companion object {
        const val THUMB_QUALITY_DEFAULT = 0
        const val THUMB_QUALITY_START = 1
        const val THUMB_QUALITY_MIDDLE = 2
        const val THUMB_QUALITY_END = 3

        // Also the variant of a thumbnail test (e.g. "sddefault_custom_2.jpg"): the frames are there with its query too
        private val THUMB_QUALITY_PATTERN = Regex("/(hq1|hq2|hq3|hqdefault|mqdefault|sddefault|hq720|maxresdefault)(_custom_\\d+)?\\.")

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

                fun updateThumbnail(video: Video?, thumbQuality: Int): String? {
            if (video == null) {
                return null
            }

            if (video.isLive || video.isUpcoming || video.altCardImageUrl != null) { // priority to DeArrow
                return video.preferredImageUrl()
            }

            return updateThumbnail(video.preferredImageUrl(), thumbQuality)
        }
    }
}
