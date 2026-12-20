package com.liskovsoft.youtubeapi.videoinfo.models

import com.liskovsoft.googlecommon.common.converters.jsonpath.JsonPath
import com.liskovsoft.googlecommon.common.models.V2.TextItem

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
