package com.campsite1191.cove.media.youtubeapi.videoinfo.models

import com.campsite1191.cove.media.googlecommon.common.helpers.YouTubeHelper
import com.campsite1191.cove.util.helpers.Helpers

class TranslatedCaptionTrack(private val originTrack: CaptionTrack, private val language: TranslationLanguage) : CaptionTrack() {
    companion object {
        const val TRANSLATE_MARKER = "*"
    }

    override val baseUrlProp: String? get() {
        // Don't try to translate the same lang or you'll get a mess
        if (Helpers.equals(originTrack.languageCodeProp, language.languageCode)) {
            return originTrack.baseUrlProp
        }

        return originTrack.baseUrlProp + "&tlang=" + language.languageCode
    }

    override fun isTranslatable(): Boolean = originTrack.isTranslatable()

    override val languageCodeProp: String? get() = language.languageCode

    override val vssIdProp: String? get() = originTrack.vssIdProp

    override val nameProp: String get() {
        // NOTE: tag contain weird chars: (simplified) - chinese (simplified)
        // return mLanguage.languageName + (mTag != null ? " " + mTag : "") + TRANSLATE_MARKER;
        return YouTubeHelper.exoNameFix(language.languageName) + TRANSLATE_MARKER
    }

    override val typeValue: String? get() = originTrack.typeValue

    override val mimeTypeValue: String get() = originTrack.mimeTypeValue

    override val codecsValue: String get() = originTrack.codecsValue

    // Doesn't work!!!!
    private fun countryCodeToFlag(countryCode: String): String {
        val firstLetter = Character.codePointAt(countryCode, 0) - 0x41 + 0x1F1E6
        val secondLetter = Character.codePointAt(countryCode, 1) - 0x41 + 0x1F1E6
        return String(Character.toChars(firstLetter)) + String(Character.toChars(secondLetter))
    }
}
