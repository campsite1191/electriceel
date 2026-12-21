package com.campsite1191.cove.smartyoutubetv2.common.exoplayer.selector

import com.campsite1191.cove.smartyoutubetv2.common.exoplayer.selector.track.MediaTrack
import com.campsite1191.cove.smartyoutubetv2.common.exoplayer.selector.track.SubtitleTrack

interface FormatItem {
    val id: Int
    val formatId: String?
    val title: CharSequence?
    val isDefault: Boolean
    val isSelected: Boolean
    val isPreset: Boolean
    val frameRate: Float

    /**
     * Timed from the video's frames (see FrameRateMeter): e.g. 59.94 for one told as 60. 0 while not known, -1 if not timed (e.g. the
     * AFR off as the video loaded).
     */
    val measuredFrameRate: Float

    val language: String?
    val width: Int
    val height: Int
    val type: Int
    val track: MediaTrack?

    class VideoPreset(@JvmField val name: String?, presetSpec: String) {
        @JvmField
        val format: FormatItem? = ExoFormatItem.fromVideoSpec(presetSpec, true)

        fun isVP9Preset(): Boolean = name != null && name.contains("vp9")

        fun isAV1Preset(): Boolean = name != null && name.contains("av01")

        /**
         * E.g. "vp9+hdr", "av01+hdr"
         */
        fun isHdrPreset(): Boolean = name != null && name.contains("+hdr")

        val width: Int get() = format?.width ?: -1

        val height: Int get() = format?.height ?: -1
    }

    companion object {
        @JvmField
        val TYPE_VIDEO = 0

        @JvmField
        val TYPE_AUDIO = 1

        @JvmField
        val TYPE_SUBTITLE = 2

        @JvmField
        val NO_VIDEO: FormatItem = checkNotNull(ExoFormatItem.from(MediaTrack.forRendererIndex(TrackSelectorManager.RENDERER_INDEX_VIDEO)))

        @JvmField
        val NO_AUDIO: FormatItem = checkNotNull(ExoFormatItem.from(MediaTrack.forRendererIndex(TrackSelectorManager.RENDERER_INDEX_AUDIO)))

        @JvmField
        val VIDEO_AUTO: FormatItem = ExoFormatItem.fromVideoParams(-1, -1, -1)

        @JvmField
        val VIDEO_SUB_SD_AVC_30: FormatItem = checkNotNull(ExoFormatItem.fromVideoSpec("426,240,30,avc", false))

        @JvmField
        val VIDEO_SD_AVC_30: FormatItem = checkNotNull(ExoFormatItem.fromVideoSpec("640,360,30,avc", false))

        @JvmField
        val VIDEO_HD_AVC_30: FormatItem = checkNotNull(ExoFormatItem.fromVideoSpec("1280,720,30,avc", false))

        @JvmField
        val VIDEO_FHD_AVC_30: FormatItem = checkNotNull(ExoFormatItem.fromVideoSpec("1920,1080,30,avc", false))

        @JvmField
        val VIDEO_FHD_AVC_60: FormatItem = checkNotNull(ExoFormatItem.fromVideoSpec("1920,1080,60,avc", false))

        @JvmField
        val VIDEO_FHD_VP9_60: FormatItem = checkNotNull(ExoFormatItem.fromVideoSpec("1920,1080,60,vp9", false))

        @JvmField
        val VIDEO_4K_VP9_60: FormatItem = checkNotNull(ExoFormatItem.fromVideoSpec("3840,2160,60,vp9", false))

        @JvmField
        val SUBTITLE_NONE: FormatItem = ExoFormatItem.fromSubtitleParams(null)

        /**
         * "Original language" of the uploaded subtitles: of every video, its subtitles in the language it was made in (see
         * SubtitleTrack#ORIGINAL)
         */
        @JvmField
        val SUBTITLE_ORIGINAL: FormatItem = ExoFormatItem.originalSubtitles(SubtitleTrack.ORIGINAL)

        /**
         * "Original language" of the auto-generated subtitles: of every video, its auto-generated subtitles in the language it was made in
         * (see SubtitleTrack#ORIGINAL_AUTO)
         */
        @JvmField
        val SUBTITLE_ORIGINAL_AUTO: FormatItem = ExoFormatItem.originalSubtitles(SubtitleTrack.ORIGINAL_AUTO)

        // Note, 5.1 mp4a doesn't work in 5.1 mode
        @JvmField
        val AUDIO_HQ_MP4A: FormatItem = checkNotNull(ExoFormatItem.fromAudioSpecs(String.format("%s,null", "mp4a")))

        // Note, 5.1 mp4a doesn't work in 5.1 mode
        @JvmField
        val AUDIO_51_EC3: FormatItem = checkNotNull(ExoFormatItem.fromAudioSpecs(String.format("%s,null", "ec-3")))

        // Note, 5.1 mp4a doesn't work in 5.1 mode
        @JvmField
        val AUDIO_51_AC3: FormatItem = checkNotNull(ExoFormatItem.fromAudioSpecs(String.format("%s,null", "ac-3")))

        @JvmStatic
        fun checkFormat(format: FormatItem?, type: Int): FormatItem? =
            if (format != null && format.type == type) format else null

        @JvmStatic
        fun fromLanguage(langCode: String?): FormatItem = ExoFormatItem.fromSubtitleParams(langCode)

        @JvmStatic
        fun toMediaTrack(item: FormatItem?): MediaTrack? = item?.track

        /**
         * Of a video's subtitles, the ones an "Original language" pick shows (see #SUBTITLE_ORIGINAL, #SUBTITLE_ORIGINAL_AUTO): in the
         * language it was made in (see SubtitleTrack#isOriginal, SubtitleTrack#isOriginalAuto). Null for none.
         */
        @JvmStatic
        fun findOriginalSubtitles(formats: List<FormatItem>?, choice: FormatItem?): FormatItem? {
            if (formats == null || choice == null || !SubtitleTrack.isOriginalChoice(choice.language)) {
                return null
            }

            val isAuto = SubtitleTrack.ORIGINAL_AUTO == choice.language

            for (format in formats) {
                val track = toMediaTrack(format)

                if (track != null && (if (isAuto) SubtitleTrack.isOriginalAuto(track.format) else SubtitleTrack.isOriginal(track.format))) {
                    return format
                }
            }

            return null
        }
    }
}
