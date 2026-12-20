package com.campsite1191.cove.smartyoutubetv2.common.exoplayer.selector

import android.text.TextUtils
import androidx.media3.common.Format
import androidx.media3.common.Metadata
import androidx.media3.common.MimeTypes
import com.campsite1191.cove.sharedutils.helpers.Helpers
import com.campsite1191.cove.smartyoutubetv2.common.exoplayer.selector.track.MediaTrack
import com.campsite1191.cove.smartyoutubetv2.common.exoplayer.selector.track.SubtitleTrack
import com.campsite1191.cove.smartyoutubetv2.sabr.parser.models.SabrFormatMetadata
import java.util.Set

class ExoFormatItem : FormatItem {
    private var kind = 0
    private var idValue = 0
    private var titleValue: CharSequence? = null
    private var trackValue: MediaTrack? = null
    private var selected = false
    private var defaultValue = false
    private var frameRateValue = 0f
    private var measuredFrameRateValue = -1f
    private var widthValue = 0
    private var heightValue = 0
    private var codecsValue: String? = null
    private var languageValue: String? = null
    private var formatKey: String? = null
    private var preset = false
    private var drc = false
    private var vb = false

    override val id: Int get() = idValue

    override val formatId: String? get() = formatKey

    override val title: CharSequence? get() = titleValue

    override val isDefault: Boolean get() = defaultValue

    override val isSelected: Boolean get() = selected

    override val isPreset: Boolean get() = preset

    override val frameRate: Float get() = frameRateValue

    override val measuredFrameRate: Float get() = measuredFrameRateValue

    fun setMeasuredFrameRate(frameRate: Float) {
        measuredFrameRateValue = frameRate
    }

    override val language: String? get() = languageValue

    override val width: Int get() = widthValue

    override val height: Int get() = heightValue

    override val type: Int get() = kind

    override val track: MediaTrack? get() = trackValue

    override fun toString(): String {
        var rendererIndex = -1
        var codecs: String? = ""
        var width = -1
        var height = -1
        var frameRate = -1f
        var language: String? = ""
        var id: String? = ""
        var isPreset = false
        var bitrate = -1
        var isDrc = false
        var isVb = false

        val track = trackValue
        if (track != null) {
            rendererIndex = track.rendererIndex
            isPreset = track.isPreset
            val format = track.format
            if (format != null) {
                id = format.id
                codecs = format.codecs
                width = format.width
                height = format.height
                frameRate = format.frameRate
                language = format.language
                bitrate = format.bitrate
                val sabrMetadata = SabrFormatMetadata.from(format)
                isDrc = sabrMetadata != null && sabrMetadata.isDrc
                isVb = TrackSelectorUtil.isVb(format)
            }
        }

        val spec = String.format(
            "%s,%s,%s,%s,%s,%s,%s,%s,%s,%s,%s",
            kind, rendererIndex, id, codecs, width, height, frameRate, language, isPreset, bitrate, isDrc
        )

        // Older versions accept only 11 fields. Add the voice boost field only when it's set.
        return if (isVb) "$spec,true" else spec
    }

    override fun equals(obj: Any?): Boolean {
        if (obj is ExoFormatItem) {
            when (kind) {
                FormatItem.TYPE_VIDEO, FormatItem.TYPE_AUDIO -> {
                    // NOTE: Don't compare subs by formatId (it's non-constant)
                    if (formatKey != null && obj.formatKey != null) {
                        return kind == obj.kind &&
                            drc == obj.drc && // drc audio
                            vb == obj.vb && // voice boost audio
                            Helpers.contains( // dubbed audio
                                SubtitleTrack.trim(languageValue),
                                SubtitleTrack.trim(obj.languageValue)
                            ) &&
                            Helpers.equals(formatKey, obj.formatKey) // instead of compare by bitrate
                    }
                    return preset == obj.preset &&
                        kind == obj.kind &&
                        drc == obj.drc &&
                        vb == obj.vb &&
                        frameRateValue == obj.frameRateValue &&
                        widthValue == obj.widthValue &&
                        heightValue == obj.heightValue &&
                        Helpers.equals(codecsValue, obj.codecsValue) &&
                        Helpers.contains(SubtitleTrack.trim(languageValue), SubtitleTrack.trim(obj.languageValue))
                }
                FormatItem.TYPE_SUBTITLE -> {
                    // "Original language" is no track's name: only itself (a track's name may be in it, e.g. a language code)
                    if (SubtitleTrack.isOriginalChoice(languageValue) || SubtitleTrack.isOriginalChoice(obj.languageValue)) {
                        return kind == obj.kind && Helpers.equals(languageValue, obj.languageValue)
                    }

                    return kind == obj.kind &&
                        Helpers.contains(SubtitleTrack.trim(languageValue), SubtitleTrack.trim(obj.languageValue))
                }
            }
        }

        return super.equals(obj)
    }

    companion object {
        const val RESOLUTION_FHD = 3
        const val RESOLUTION_HD = 2
        const val RESOLUTION_SD = 1
        const val RESOLUTION_LD = 0
        const val FORMAT_AVC = 0
        const val FORMAT_VP9 = 1
        const val FORMAT_MP4A = 2
        const val FPS_30 = 0

        @JvmStatic
        fun from(mediaTracks: Set<MediaTrack>?): List<FormatItem>? {
            if (mediaTracks == null) {
                return null
            }

            val formats = ArrayList<FormatItem>()

            for (track in mediaTracks) {
                from(track)?.let { formats.add(it) }
            }

            return formats
        }

        @JvmStatic
        fun from(track: MediaTrack?, isPreset: Boolean): ExoFormatItem? {
            if (track == null) {
                return null
            }

            track.isPreset = isPreset
            return from(track)
        }

        @JvmStatic
        fun from(track: MediaTrack?): ExoFormatItem? {
            if (track == null) {
                return null
            }

            val videoFormatItem = from(track.format)

            videoFormatItem.kind = track.rendererIndex
            videoFormatItem.selected = track.isSelected
            videoFormatItem.trackValue = track
            videoFormatItem.preset = track.isPreset

            return videoFormatItem
        }

        @JvmStatic
        fun from(format: Format?): ExoFormatItem {
            val formatItem = ExoFormatItem()

            if (format != null) {
                formatItem.titleValue = TrackSelectorUtil.buildTrackNameShort(format)
                // Workaround with LIVE streams. Where no fps info present.
                formatItem.frameRateValue = if (format.frameRate == -1f) 30f else format.frameRate
                formatItem.widthValue = format.width
                formatItem.heightValue = format.height
                formatItem.codecsValue = format.codecs
                formatItem.languageValue = format.language
                formatItem.kind = getType(format)

                val id = format.id
                if (id != null) {
                    formatItem.idValue = id.hashCode()
                    formatItem.formatKey = id
                    val sabrMetadata = SabrFormatMetadata.from(format)
                    formatItem.drc = sabrMetadata != null && sabrMetadata.isDrc
                    formatItem.vb = TrackSelectorUtil.isVb(format)
                }
            } else {
                formatItem.defaultValue = true // fake auto track
            }

            return formatItem
        }

        @JvmStatic
        fun from(
            type: Int,
            rendererIndex: Int,
            id: String?,
            codecs: String?,
            width: Int,
            height: Int,
            frameRate: Float,
            language: String?,
            isPreset: Boolean,
            bitrate: Int,
            isDrc: Boolean,
            isVb: Boolean
        ): ExoFormatItem? {
            val mediaTrack = MediaTrack.forRendererIndex(rendererIndex)

            if (mediaTrack == null) {
                return null
            }

            mediaTrack.isPreset = isPreset

            // audio/video disabled
            if (TextUtils.isEmpty(id) && TextUtils.isEmpty(codecs)) {
                return from(mediaTrack)
            }

            // NOTE: Create fake format. It's used in app internal comparison routine.
            when (type) {
                FormatItem.TYPE_VIDEO -> mediaTrack.format = Format.Builder()
                    .setId(id)
                    .setCodecs(codecs)
                    .setWidth(width)
                    .setHeight(height)
                    .setFrameRate(frameRate)
                    .build()
                FormatItem.TYPE_AUDIO -> {
                    var format = Format.Builder()
                        .setId(id)
                        .setCodecs(codecs)
                        .setAverageBitrate(bitrate)
                        .setChannelCount(0)
                        .setSampleRate(0)
                        .setLanguage(language)
                        .build()
                    if (isDrc || isVb) {
                        format = format.buildUpon()
                            .setMetadata(Metadata(SabrFormatMetadata(null, null, Format.NO_VALUE.toLong(), isDrc, isVb)))
                            .build()
                    }
                    mediaTrack.format = format
                }
                FormatItem.TYPE_SUBTITLE -> mediaTrack.format = Format.Builder()
                    .setId(id)
                    .setLanguage(language)
                    .build()
            }

            return from(mediaTrack)
        }

        @JvmStatic
        fun from(spec: String?): ExoFormatItem? {
            if (spec == null) {
                return null
            }

            var split = spec.split(",").toTypedArray()

            // Upgrade older specs one field at a time
            if (split.size == 9) {
                split = Helpers.appendArray(split, arrayOf("-1")) // bitrate
            }

            if (split.size == 10) {
                split = Helpers.appendArray(split, arrayOf("false")) // isDrc
            }

            if (split.size == 11) {
                split = Helpers.appendArray(split, arrayOf("false")) // isVb
            }

            if (split.size != 12) {
                return null
            }

            val type = Helpers.parseInt(split[0])
            val rendererIndex = Helpers.parseInt(split[1])
            val id = Helpers.parseStr(split[2])
            val codecs = Helpers.parseStr(split[3])
            val width = Helpers.parseInt(split[4])
            val height = Helpers.parseInt(split[5])
            val frameRate = Helpers.parseFloat(split[6])
            val language = Helpers.parseStr(split[7])
            val isPreset = Helpers.parseBoolean(split[8])
            val bitrate = Helpers.parseInt(split[9])
            val isDrc = Helpers.parseBoolean(split[10])
            val isVb = Helpers.parseBoolean(split[11])

            return from(
                type, rendererIndex, id, codecs, width, height, frameRate, language, isPreset, bitrate, isDrc, isVb
            )
        }

        /**
         * "2560,1440,30,vp9"
         */
        @JvmStatic
        fun fromVideoSpec(spec: String?, isPreset: Boolean): ExoFormatItem? {
            if (spec == null) {
                return null
            }

            val split = spec.split(",").toTypedArray()

            if (split.size != 4) {
                return null
            }

            val width = Helpers.parseInt(split[0])
            val height = Helpers.parseInt(split[1])
            val frameRate = Helpers.parseFloat(split[2])
            val codec = split[3]

            return from(
                FormatItem.TYPE_VIDEO, TrackSelectorManager.RENDERER_INDEX_VIDEO, null, codec, width, height,
                frameRate, null, isPreset, -1, false, false
            )
        }

        @JvmStatic
        fun fromVideoParams(resolution: Int, format: Int, frameRate: Int): FormatItem {
            val formatItem = ExoFormatItem()
            val mediaTrack = checkNotNull(MediaTrack.forRendererIndex(TrackSelectorManager.RENDERER_INDEX_VIDEO))
            formatItem.trackValue = mediaTrack
            formatItem.kind = FormatItem.TYPE_VIDEO

            var width = Int.MAX_VALUE
            var height = Int.MAX_VALUE
            var codec: String? = null
            var fps = 30

            when (resolution) {
                RESOLUTION_FHD -> {
                    width = 1920
                    height = 1080
                }
                RESOLUTION_HD -> {
                    width = 1280
                    height = 720
                }
                RESOLUTION_SD -> {
                    width = 640
                    height = 360
                }
                RESOLUTION_LD -> {
                    width = 426
                    height = 240
                }
            }

            when (format) {
                FORMAT_AVC -> codec = "avc"
            }

            when (frameRate) {
                FPS_30 -> fps = 30
            }

            // Fake format. It's used in app internal comparison routine.
            mediaTrack.format = Format.Builder()
                .setCodecs(codec)
                .setWidth(width)
                .setHeight(height)
                .setFrameRate(fps.toFloat())
                .build()

            return formatItem
        }

        @JvmStatic
        fun fromAudioData(format: Int): ExoFormatItem {
            val formatItem = ExoFormatItem()
            val mediaTrack = checkNotNull(MediaTrack.forRendererIndex(TrackSelectorManager.RENDERER_INDEX_AUDIO))
            formatItem.trackValue = mediaTrack
            formatItem.kind = FormatItem.TYPE_AUDIO

            val codec: String? = when (format) {
                FORMAT_MP4A -> "mp4a"
                else -> "mp4a"
            }

            // Fake format. It's used in app internal comparison routine.
            mediaTrack.format = Format.Builder()
                .setCodecs(codec)
                .setChannelCount(0)
                .setSampleRate(0)
                .build()

            return formatItem
        }

        /**
         * Codec and language (lower case) delimited by comma
         * @param spec codec, language
         */
        @JvmStatic
        fun fromAudioSpecs(spec: String?): ExoFormatItem? {
            if (spec == null) {
                return null
            }

            val split = spec.split(",").toTypedArray()

            if (split.size != 2) {
                return null
            }

            val codec = Helpers.parseStr(split[0])
            val language = Helpers.parseStr(split[1])

            return from(
                FormatItem.TYPE_AUDIO, TrackSelectorManager.RENDERER_INDEX_AUDIO, null, codec, 0, 0, 0f,
                language, false, -1, false, false
            )
        }

        @JvmStatic
        fun fromSubtitleParams(langCode: String?): FormatItem {
            val language = langCode?.split("_")?.get(0)

            val formatItem = ExoFormatItem()
            val mediaTrack = checkNotNull(MediaTrack.forRendererIndex(TrackSelectorManager.RENDERER_INDEX_SUBTITLE))
            formatItem.trackValue = mediaTrack
            formatItem.kind = FormatItem.TYPE_SUBTITLE
            formatItem.languageValue = language
            formatItem.defaultValue = language == null

            mediaTrack.format = Format.Builder().setLanguage(language).build()

            return formatItem
        }

        /**
         * An "Original language" pick (see SubtitleTrack#ORIGINAL, SubtitleTrack#ORIGINAL_AUTO). Of an id: saved without an id or
         * codecs, a format is read back as none (see [from]).
         *
         * @param original SubtitleTrack#ORIGINAL or SubtitleTrack#ORIGINAL_AUTO
         */
        @JvmStatic
        fun originalSubtitles(original: String): FormatItem {
            val formatItem = ExoFormatItem()
            val mediaTrack = checkNotNull(MediaTrack.forRendererIndex(TrackSelectorManager.RENDERER_INDEX_SUBTITLE))
            formatItem.trackValue = mediaTrack
            formatItem.kind = FormatItem.TYPE_SUBTITLE
            formatItem.languageValue = original
            formatItem.formatKey = original

            mediaTrack.format = Format.Builder().setId(original).setLanguage(original).build()

            return formatItem
        }

        private fun getType(format: Format): Int {
            val sampleMimeType = format.sampleMimeType

            return if (MimeTypes.isVideo(sampleMimeType)) {
                FormatItem.TYPE_VIDEO
            } else if (MimeTypes.isAudio(sampleMimeType)) {
                FormatItem.TYPE_AUDIO
            } else {
                FormatItem.TYPE_SUBTITLE
            }
        }
    }
}
