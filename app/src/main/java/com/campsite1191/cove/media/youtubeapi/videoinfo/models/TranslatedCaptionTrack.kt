package com.campsite1191.cove.media.youtubeapi.videoinfo.models

import com.campsite1191.cove.media.googlecommon.common.helpers.YouTubeHelper
import com.campsite1191.cove.util.helpers.Helpers

class TranslatedCaptionTrack(private val originTrack: CaptionTrack, private val language: TranslationLanguage) : CaptionTrack() {
    companion object {
        const val TRANSLATE_MARKER = "*"
    }

    override fun getBaseUrl(): String? {
        // Don't try to translate the same lang or you'll get a mess
        if (Helpers.equals(originTrack.getLanguageCode(), language.languageCode)) {
            return originTrack.getBaseUrl()
        }

        return originTrack.getBaseUrl() + "&tlang=" + language.languageCode
    }

    override fun isTranslatable(): Boolean = originTrack.isTranslatable()

    override fun getLanguageCode(): String? = language.languageCode

    override fun getVssId(): String? = originTrack.getVssId()

    override fun getName(): String {
        // NOTE: tag contain weird chars: (simplified) - chinese (simplified)
        // return mLanguage.languageName + (mTag != null ? " " + mTag : "") + TRANSLATE_MARKER;
        return YouTubeHelper.exoNameFix(language.languageName) + TRANSLATE_MARKER
    }

    override fun getType(): String? = originTrack.getType()

    override fun getMimeType(): String = originTrack.getMimeType()

    override fun getCodecs(): String = originTrack.getCodecs()

    // Doesn't work!!!!
    private fun countryCodeToFlag(countryCode: String): String {
        val firstLetter = Character.codePointAt(countryCode, 0) - 0x41 + 0x1F1E6
        val secondLetter = Character.codePointAt(countryCode, 1) - 0x41 + 0x1F1E6
        return String(Character.toChars(firstLetter)) + String(Character.toChars(secondLetter))
    }
}
