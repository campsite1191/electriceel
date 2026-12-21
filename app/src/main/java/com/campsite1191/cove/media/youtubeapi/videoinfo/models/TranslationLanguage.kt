package com.campsite1191.cove.media.youtubeapi.videoinfo.models

import com.campsite1191.cove.media.googlecommon.common.converters.jsonpath.JsonPath
import com.campsite1191.cove.media.googlecommon.common.models.V2.TextItem

class TranslationLanguage {
    @JsonPath("$.languageCode")
    private var mLanguageCode: String? = null

    @JsonPath("$.languageName")
    private var mLanguageName: TextItem? = null

    /**
     * Of one kept between the runs (see TranslationLanguagesCache)
     */
    private var mKeptLanguageName: String? = null

    constructor()

    constructor(languageCode: String?, languageName: String?) {
        mLanguageCode = languageCode
        mKeptLanguageName = languageName
    }

    val languageCode: String?
        get() = mLanguageCode

    val languageName: String?
        get() = if (mLanguageName != null) mLanguageName.toString() else mKeptLanguageName
}
