package com.liskovsoft.sharedutils.locale

import android.content.Context
import android.util.Log
import com.liskovsoft.sharedutils.prefs.GlobalPreferences
import java.util.Locale
import java.util.StringTokenizer

open class LocaleUpdater(context: Context?) {
    private val mContext: Context? = context
    private val mPrefs: GlobalPreferences = GlobalPreferences.instance(context)

    open fun update() {
        val locale = getUpdatedLocale()

        Log.d(TAG, "Updating locale to " + locale)

        LocaleUpdaterHelper.forceLocale(mContext, locale)
    }

    private fun getUpdatedLocale(): String? {
        try {
            return createLocale()
        } catch (e: NullPointerException) {
            // NullPointerException: com.liskovsoft.sharedutils.locale.LocaleUtility.getCurrentLocale (LocaleUtility.java:772)
            e.printStackTrace()
        }

        return null
    }

    /**
     * Get locale in http format (e.g. zh, ru-RU etc)<br/>
     * Example: <code>ru,en-US;q=0.9,en;q=0.8,uk;q=0.7</code>
     * @return lang code
     */
    open fun getPreferredBrowserLocale(): String {
        var locale = getPreferredLanguage()

        if (locale.isEmpty()) {
            locale = LocaleUpdaterHelper.getDefaultLocale()
        }

        return locale.replace("_", "-").lowercase(Locale.getDefault())
    }

    /**
     * Get locale as lang code (e.g. zh, ru_RU etc)
     * @return lang code
     */
    open fun getPreferredLanguage(): String {
        val language: String? = mPrefs.getPreferredLanguage()

        return language ?: ""
    }

    /**
     * E.g. ru, uk, en
     * @param langCode lang
     */
    open fun setPreferredLanguage(langCode: String?) {
        mPrefs.setPreferredLanguage(langCode)
    }

    open fun getPreferredCountry(): String {
        val country: String? = mPrefs.getPreferredCountry()
        return country ?: ""
    }

    open fun setPreferredCountry(countryCode: String?) {
        mPrefs.setPreferredCountry(countryCode)
    }

    private fun createLocale(): String? {
        var langCode: String? = getPreferredLanguage()
        var countryCode: String? = getPreferredCountry()

        if (langCode != null && langCode.isNotEmpty() && LANG_COUNTRY_CODES.contains(langCode)) {
            return langCode // e.g. zh_TW (Traditional Chinese)
        }

        val isLangCodeEmpty = langCode == null || langCode.isEmpty()
        val isCountryCodeEmpty = countryCode == null || countryCode.isEmpty()

        if (isLangCodeEmpty && isCountryCodeEmpty) {
            return null
        }

        var currentLocale: Locale? = null

        if (isLangCodeEmpty || isCountryCodeEmpty) {
            currentLocale = LocaleUtility.getCurrentLocale(mContext!!)
        }

        if (isLangCodeEmpty) {
            langCode = currentLocale!!.language
        } else {
            val tokenizer = StringTokenizer(langCode, "_")
            langCode = tokenizer.nextToken()
        }

        if (isCountryCodeEmpty) {
            countryCode = currentLocale!!.country
        } else {
            val tokenizer = StringTokenizer(countryCode, "_")
            countryCode = tokenizer.nextToken()
            if (tokenizer.hasMoreTokens()) {
                countryCode = tokenizer.nextToken() // E.g. fr_BE
            }
        }

        return String.format("%s_%s", langCode, countryCode)
    }

    companion object {
        private val TAG = LocaleUpdater::class.java.simpleName
        private var sCachedLocale: Locale? = null
        private val LANG_COUNTRY_CODES = arrayOf(
            // Simplified Chinese: zh with another country (e.g. US, GB, AU) is Traditional on Android 7+, which matches by script
            "zh_CN",
            "zh_TW", // Traditional Chinese - Taiwan
            "zh_HK", // Traditional Chinese - Hong Kong
            "pt_BR", // Brazilian Portuguese
            "es_MX", // Mexican Spanish
            "es_AR", // Argentine Spanish
            "fr_CA", // Canadian French
            //"en_US", // American English
            //"en_GB", // British English
            "de_CH"  // Swiss German
        )

        @JvmStatic
        fun getSavedLocale(context: Context?): Locale? {
            if (sCachedLocale == null) {
                val updater = LocaleUpdater(context)
                val langCode = updater.getUpdatedLocale()
                sCachedLocale = LocaleUpdaterHelper.parseLangCode(langCode)
            }

            return sCachedLocale
        }

        @JvmStatic
        @Suppress("DEPRECATION")
        fun applySavedLocale(context: Context?) {
            if (context == null) {
                return
            }

            val newLocale = LocaleUpdater.getSavedLocale(context)

            if (newLocale == null) {
                return
            }

            val res = context.resources

            if (res == null) {
                return
            }

            val configuration = res.configuration

            configuration.locale = newLocale
            res.updateConfiguration(configuration, res.displayMetrics)
        }

        @JvmStatic
        fun clearCache() {
            sCachedLocale = null
        }
    }
}
