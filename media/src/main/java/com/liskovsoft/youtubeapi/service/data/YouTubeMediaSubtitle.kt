package com.liskovsoft.youtubeapi.service.data

import com.liskovsoft.mediaserviceinterfaces.data.MediaSubtitle
import com.liskovsoft.youtubeapi.videoinfo.models.CaptionTrack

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

    override fun getBaseUrl(): String? = mBaseUrl

    override fun isTranslatable(): Boolean = mIsTranslatable

    override fun getLanguageCode(): String? = mLanguageCode

    override fun getVssId(): String? = mVssId

    override fun getName(): String? = mName

    override fun getMimeType(): String = mMimeType ?: ""

    override fun getCodecs(): String = mCodecs ?: ""

    override fun getType(): String? = mType

    override fun isOriginal(): Boolean = mIsOriginal

    override fun isOriginalAuto(): Boolean = mIsOriginalAuto

    override fun isAutoDub(): Boolean = mIsAutoDub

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
