package com.liskovsoft.youtubeapi.formatbuilders.utils

import com.liskovsoft.mediaserviceinterfaces.data.MediaFormat
import com.liskovsoft.sharedutils.helpers.Helpers
import java.util.regex.Pattern

class MediaFormatUtils {
    companion object {
        const val MIME_WEBM_AUDIO = "audio/webm"
        const val MIME_WEBM_VIDEO = "video/webm"
        const val MIME_MP4_AUDIO = "audio/mp4"
        const val MIME_MP4_VIDEO = "video/mp4"
        private val CODECS_PATTERN = Pattern.compile(".*codecs=\\\"(.*)\\\"")

        @JvmStatic
        fun isDash(format: MediaFormat): Boolean {
            val iTag: String? = format.getITag()

            if (iTag == null) {
                return false
            }

            if (format.getGlobalSegmentList() != null) {
                return true
            }

            return Helpers.isDash(iTag)
        }

        @JvmStatic
        fun checkMediaUrl(format: MediaFormat?): Boolean {
            return format != null && format.getUrl() != null
        }

        @JvmStatic
        fun extractMimeType(format: MediaFormat): String? {
            if (format.getGlobalSegmentList() != null) {
                return format.getMimeType()
            }

            val codecs = extractCodecs(format)

            if (codecs.startsWith("vorbis") ||
                codecs.startsWith("opus")
            ) {
                return MIME_WEBM_AUDIO
            }

            if (codecs.startsWith("vp9") ||
                codecs.startsWith("vp09")
            ) {
                return MIME_WEBM_VIDEO
            }

            if (codecs.startsWith("mp4a") ||
                codecs.startsWith("ec-3") ||
                codecs.startsWith("ac-3")
            ) {
                return MIME_MP4_AUDIO
            }

            if (codecs.startsWith("avc") ||
                codecs.startsWith("av01")
            ) {
                return MIME_MP4_VIDEO
            }

            return null
        }

        @JvmStatic
        fun extractCodecs(format: MediaFormat): String {
            // input example: video/mp4;+codecs="avc1.640033"
            val matcher = CODECS_PATTERN.matcher(format.getMimeType()!!)
            matcher.find()
            return matcher.group(1)
        }

        @JvmStatic
        fun isLiveMedia(format: MediaFormat): Boolean {
            return isLiveMedia(format.getUrl()!!)
        }

        @JvmStatic
        fun isLiveMedia(url: String): Boolean {
            return url.contains("live=1") || url.contains("yt_live_broadcast")
        }

        @JvmStatic
        fun isAudio(mimeType: String?): Boolean {
            return Helpers.startsWith(mimeType, "audio")
        }

        @JvmStatic
        fun isVideo(mimeType: String?): Boolean {
            return Helpers.startsWith(mimeType, "video")
        }
    }
}
