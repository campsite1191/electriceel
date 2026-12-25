package com.campsite1191.cove.media.googlecommon.common.locale

import java.util.Locale
import java.util.TimeZone

class LocaleManager private constructor() {
    private var languageTag: String? = null
    private var countryCode: String? = null
    private var offsetFromUtcMinutes: Int = 0

    init {
        initLang()
        initUtcOffset()
    }

    val language: String? get() = languageTag

    /**
     * Used in tests only
     */
    fun updateLanguage(lang: String?) {
        languageTag = lang
    }

    val country: String? get() = countryCode

    /**
     * Used in tests only
     */
    fun updateCountry(country: String?) {
        countryCode = country
    }

    val utcOffsetMinutes: Int get() = offsetFromUtcMinutes

    private fun initLang() {
        val locale = localeValue

        // Use BCP-47 code for language code to get content with correct language.
        // For example, BCP-47 has zn-CN for simplified Chinese and zh-TW for traditional Chinese.
        languageTag = locale.toLanguageTag()

        countryCode = locale.country
    }

    private fun initUtcOffset() {
        val tz = TimeZone.getDefault()
        offsetFromUtcMinutes = tz.getOffset(System.currentTimeMillis()) / 1_000 / 60
    }

    private val localeValue: Locale get() = Locale.getDefault()

    companion object {
        private var singleton: LocaleManager? = null

        val instance: LocaleManager
            get() {

                if (singleton == null) {
                    singleton = LocaleManager()
                }

                return requireNotNull(singleton)
                    }

        fun unhold() {
            singleton = null
        }
    }
}
