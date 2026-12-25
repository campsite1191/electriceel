package com.campsite1191.cove.media.youtubeapi.service.data

import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaSubtitle
import com.campsite1191.cove.media.youtubeapi.videoinfo.models.CaptionTrack

class YouTubeMediaSubtitle : MediaSubtitle {
    private var baseUrlValue: String? = null
    private var isTranslatableValue: Boolean = false
    private var languageCodeValue: String? = null
    private var vssIdValue: String? = null
    private var nameValue: String? = null
    private var subtitleType: String? = null
    private var mimeTypeValue: String? = null
    private var codecsValue: String? = null
    private var isOriginalValue: Boolean = false
    private var isOriginalAutoValue: Boolean = false
    private var isAutoDubValue: Boolean = false

    override val baseUrl: String? get() = baseUrlValue

    override val isTranslatable: Boolean get() = isTranslatableValue

    override val languageCode: String? get() = languageCodeValue

    override val vssId: String? get() = vssIdValue

    override val name: String? get() = nameValue

    override val mimeType: String get() = mimeTypeValue ?: ""

    override val codecs: String get() = codecsValue ?: ""

    override val type: String? get() = subtitleType

    override val isOriginal: Boolean get() = isOriginalValue

    override val isOriginalAuto: Boolean get() = isOriginalAutoValue

    override val isAutoDub: Boolean get() = isAutoDubValue

    companion object {
        fun from(track: CaptionTrack): MediaSubtitle {
            val subtitle = YouTubeMediaSubtitle()

            subtitle.baseUrlValue = track.baseUrlProp
            subtitle.isTranslatableValue = track.isTranslatable()
            subtitle.languageCodeValue = track.languageCodeProp
            subtitle.vssIdValue = track.vssIdProp
            subtitle.nameValue = track.nameProp
            subtitle.subtitleType = track.typeValue
            subtitle.mimeTypeValue = track.mimeTypeValue
            subtitle.codecsValue = track.codecsValue
            subtitle.isOriginalValue = track.isOriginal()
            subtitle.isOriginalAutoValue = track.isOriginalAuto()
            // Of the track's own URL: a translation has none (see TranslatedCaptionTrack#getBaseUrl)
            subtitle.isAutoDubValue = track.isDubTranscript()

            return subtitle
        }
    }
}
