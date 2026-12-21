package com.campsite1191.cove.media.googlecommon.common.locale

import android.os.Build.VERSION
import java.util.Date
import java.util.Locale
import java.util.TimeZone

class LocaleManager private constructor() {
    private var mLang: String? = null
    private var mCountry: String? = null
    private var mOffsetFromUtcMinutes: Int = 0

    init {
        initLang()
        initUtcOffset()
    }

    fun getLanguage(): String? = mLang

    /**
     * Used in tests only
     */
    fun setLanguage(lang: String?) {
        mLang = lang
    }

    fun getCountry(): String? = mCountry

    /**
     * Used in tests only
     */
    fun setCountry(country: String?) {
        mCountry = country
    }

    fun getUtcOffsetMinutes(): Int = mOffsetFromUtcMinutes

    private fun initLang() {
        val locale = getLocale()

        if (VERSION.SDK_INT >= 21) {
            // Use BCP-47 code for language code to get content with correct language.
            // For example, BCP-47 has zn-CN for simplified Chinese and zh-TW for traditional Chinese.
            mLang = locale.toLanguageTag()
        } else {
            mLang = locale.language
        }

        mCountry = locale.country
    }

    private fun initUtcOffset() {
        val tz = TimeZone.getDefault()
        val now = Date()
        mOffsetFromUtcMinutes = tz.getOffset(now.time) / 1_000 / 60
    }

    private fun getLocale(): Locale = Locale.getDefault()

    companion object {
        private var sInstance: LocaleManager? = null

        @JvmStatic
        fun instance(): LocaleManager {
            if (sInstance == null) {
                sInstance = LocaleManager()
            }

            return sInstance!!
        }

        @JvmStatic
        fun unhold() {
            sInstance = null
        }
    }
}
