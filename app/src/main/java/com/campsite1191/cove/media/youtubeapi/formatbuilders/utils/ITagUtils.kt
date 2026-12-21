package com.campsite1191.cove.media.youtubeapi.formatbuilders.utils

class ITagUtils {
    companion object {
        const val AUDIO_68K_WEBM = "249"
        const val AUDIO_89K_WEBM = "250"
        const val AUDIO_133K_WEBM = "171"
        const val AUDIO_156K_WEBM = "251"
        const val AUDIO_48K_AAC = "139"
        const val AUDIO_128K_AAC = "140"
        const val VIDEO_144P_WEBM = "278"
        const val VIDEO_144P_AVC = "160"
        const val VIDEO_240P_WEBM = "242"
        const val VIDEO_240P_AVC = "133"
        const val VIDEO_360P_WEBM = "243"
        const val VIDEO_360P_AVC = "134"
        const val VIDEO_480P_WEBM = "244"
        const val VIDEO_480P_AVC = "135"
        const val VIDEO_720P_WEBM = "247"
        const val VIDEO_720P_WEBM_60FPS_HDR = "334"
        const val VIDEO_720P_AVC = "136"
        const val VIDEO_720P_AVC_60FPS = "298"
        const val VIDEO_1080P_WEBM = "248"
        const val VIDEO_1080P_WEBM_60FPS_HDR = "335"
        const val VIDEO_1080P_AVC = "137"
        const val VIDEO_1080P_AVC_60FPS = "299"
        const val VIDEO_1440P_WEBM = "271"
        const val VIDEO_1440P_WEBM_60FPS_HDR = "336"
        const val VIDEO_1440P_WEBM_60FPS = "308"
        const val VIDEO_1440P_AVC = "264"
        const val VIDEO_2160P_WEBM = "313"
        const val VIDEO_2160P_WEBM_60FPS_HDR = "337"
        const val VIDEO_2160P_WEBM_60FPS = "315"
        const val VIDEO_2160P_AVC = "266"
        const val VIDEO_2160P_AVC_HQ = "138"

        const val MUXED_360P_WEBM = "43"
        const val MUXED_360P_AVC = "18"
        const val MUXED_720P_AVC = "22"

        const val AVC = "AVC"
        const val WEBM = "VP9"

        private val sOrderedITagsAVC = listOf(
            MUXED_360P_AVC, MUXED_720P_AVC,
            AUDIO_48K_AAC, AUDIO_128K_AAC,
            VIDEO_144P_AVC, VIDEO_240P_AVC,
            VIDEO_360P_AVC, VIDEO_480P_AVC, VIDEO_720P_AVC, VIDEO_720P_AVC_60FPS,
            VIDEO_1080P_AVC, VIDEO_1080P_AVC_60FPS, VIDEO_1440P_AVC, VIDEO_2160P_AVC, VIDEO_2160P_AVC_HQ
        )

        private val sOrderedITagsWEBM = listOf(
            MUXED_360P_WEBM,
            AUDIO_68K_WEBM, AUDIO_89K_WEBM, AUDIO_133K_WEBM, AUDIO_156K_WEBM,
            VIDEO_144P_WEBM, VIDEO_240P_WEBM,
            VIDEO_360P_WEBM, VIDEO_480P_WEBM, VIDEO_720P_WEBM, VIDEO_720P_WEBM_60FPS_HDR,
            VIDEO_1080P_WEBM, VIDEO_1080P_WEBM_60FPS_HDR, VIDEO_1440P_WEBM, VIDEO_1440P_WEBM_60FPS_HDR, VIDEO_1440P_WEBM_60FPS,
            VIDEO_2160P_WEBM, VIDEO_2160P_WEBM_60FPS_HDR, VIDEO_2160P_WEBM_60FPS
        )

        private val sITagsContainer = listOf(sOrderedITagsAVC, sOrderedITagsWEBM)

        @JvmStatic
        fun compare(leftITag: String?, rightITag: String?): Int {
            for (iTags in sITagsContainer) {
                val left = iTags.indexOf(leftITag)
                val right = iTags.indexOf(rightITag)
                if (left != -1 && right != -1) {
                    return left - right
                }
            }

            // No list holds both tags: they can't be compared
            return 99
        }

        @JvmStatic
        fun belongsToType(type: String?, iTag: String?): Boolean {
            val realType = getRealType(iTag)
            return type == realType
        }

        @JvmStatic
        fun belongsToType(type: String?, iTag: Int): Boolean {
            val realType = getRealType(iTag.toString())
            return type == realType
        }

        private fun getRealType(iTag: String?): String {
            if (sOrderedITagsAVC.contains(iTag)) {
                return AVC
            }
            return WEBM
        }

        @JvmStatic
        fun getAudioRateByTag(iTag: String?): String {
            return when (iTag) {
                AUDIO_128K_AAC -> "44100"
                AUDIO_48K_AAC -> "22050"
                AUDIO_156K_WEBM -> "48000"
                AUDIO_133K_WEBM -> "44100"
                AUDIO_89K_WEBM -> "48000"
                AUDIO_68K_WEBM -> "48000"
                else -> "44100"
            }
        }
    }
}
