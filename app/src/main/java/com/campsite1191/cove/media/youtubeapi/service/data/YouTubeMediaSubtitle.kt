package com.campsite1191.cove.media.youtubeapi.service.data

import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaSubtitle
import com.campsite1191.cove.media.youtubeapi.videoinfo.models.CaptionTrack

class YouTubeMediaSubtitle : MediaSubtitle {
    private var mBaseUrl: String? = null
    private var mIsTranslatable: Boolean = false
    private var mLanguageCode: String? = null
    private var mVssId: String? = null
    private var mName: String? = null
    private var mType: String? = null
    private var mMimeType: String? = null
    private var mCodecs: String? = null
    private var mIsOriginal: Boolean = false
    private var mIsOriginalAuto: Boolean = false
    private var mIsAutoDub: Boolean = false

    override val baseUrl: String? get() = mBaseUrl

    override val isTranslatable: Boolean get() = mIsTranslatable

    override val languageCode: String? get() = mLanguageCode

    override val vssId: String? get() = mVssId

    override val name: String? get() = mName

    override val mimeType: String get() = mMimeType ?: ""

    override val codecs: String get() = mCodecs ?: ""

    override val type: String? get() = mType

    override val isOriginal: Boolean get() = mIsOriginal

    override val isOriginalAuto: Boolean get() = mIsOriginalAuto

    override val isAutoDub: Boolean get() = mIsAutoDub

    companion object {
        @JvmStatic
        fun from(track: CaptionTrack): MediaSubtitle {
            val subtitle = YouTubeMediaSubtitle()

            subtitle.mBaseUrl = track.getBaseUrl()
            subtitle.mIsTranslatable = track.isTranslatable()
            subtitle.mLanguageCode = track.getLanguageCode()
            subtitle.mVssId = track.getVssId()
            subtitle.mName = track.getName()
            subtitle.mType = track.getType()
            subtitle.mMimeType = track.getMimeType()
            subtitle.mCodecs = track.getCodecs()
            subtitle.mIsOriginal = track.isOriginal()
            subtitle.mIsOriginalAuto = track.isOriginalAuto()
            // Of the track's own URL: a translation has none (see TranslatedCaptionTrack#getBaseUrl)
            subtitle.mIsAutoDub = track.isDubTranscript()

            return subtitle
        }
    }
}
