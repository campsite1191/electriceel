package com.campsite1191.cove.media.youtubeapi.videoinfo.models

import com.campsite1191.cove.media.googlecommon.common.helpers.YouTubeHelper
import com.campsite1191.cove.sharedutils.helpers.Helpers

class TranslatedCaptionTrack(private val mOriginTrack: CaptionTrack, private val mLanguage: TranslationLanguage) : CaptionTrack() {
    companion object {
        const val TRANSLATE_MARKER = "*"
    }

    override fun getBaseUrl(): String? {
        // Don't try to translate the same lang or you'll get a mess
        if (Helpers.equals(mOriginTrack.getLanguageCode(), mLanguage.languageCode)) {
            return mOriginTrack.getBaseUrl()
        }

        return mOriginTrack.getBaseUrl() + "&tlang=" + mLanguage.languageCode
    }

    override fun isTranslatable(): Boolean {
        return mOriginTrack.isTranslatable()
    }

    override fun getLanguageCode(): String? {
        return mLanguage.languageCode
    }

    override fun getVssId(): String? {
        return mOriginTrack.getVssId()
    }

    override fun getName(): String {
        // NOTE: tag contain weird chars: (simplified) - chinese (simplified)
        //return mLanguage.languageName + (mTag != null ? " " + mTag : "") + TRANSLATE_MARKER;
        return YouTubeHelper.exoNameFix(mLanguage.languageName) + TRANSLATE_MARKER
    }

    override fun getType(): String? {
        return mOriginTrack.getType()
    }

    override fun getMimeType(): String {
        return mOriginTrack.getMimeType()
    }

    override fun getCodecs(): String {
        return mOriginTrack.getCodecs()
    }

    // Doesn't work!!!!
    private fun countryCodeToFlag(countryCode: String): String {
        val firstLetter = Character.codePointAt(countryCode, 0) - 0x41 + 0x1F1E6
        val secondLetter = Character.codePointAt(countryCode, 1) - 0x41 + 0x1F1E6
        return String(Character.toChars(firstLetter)) + String(Character.toChars(secondLetter))
    }
}
