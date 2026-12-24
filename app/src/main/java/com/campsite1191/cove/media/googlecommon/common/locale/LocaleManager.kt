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

    fun getLanguage(): String? = languageTag

    /**
     * Used in tests only
     */
    fun setLanguage(lang: String?) {
        languageTag = lang
    }

    fun getCountry(): String? = countryCode

    /**
     * Used in tests only
     */
    fun setCountry(country: String?) {
        countryCode = country
    }

    fun getUtcOffsetMinutes(): Int = offsetFromUtcMinutes

    private fun initLang() {
        val locale = getLocale()

        // Use BCP-47 code for language code to get content with correct language.
        // For example, BCP-47 has zn-CN for simplified Chinese and zh-TW for traditional Chinese.
        languageTag = locale.toLanguageTag()

        countryCode = locale.country
    }

    private fun initUtcOffset() {
        val tz = TimeZone.getDefault()
        offsetFromUtcMinutes = tz.getOffset(System.currentTimeMillis()) / 1_000 / 60
    }

    private fun getLocale(): Locale = Locale.getDefault()

    companion object {
        private var instance: LocaleManager? = null

        fun instance(): LocaleManager {
            if (instance == null) {
                instance = LocaleManager()
            }

            return instance!!
        }

        fun unhold() {
            instance = null
        }
    }
}
