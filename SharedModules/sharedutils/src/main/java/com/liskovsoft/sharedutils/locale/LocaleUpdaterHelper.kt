package com.liskovsoft.sharedutils.locale

import android.content.Context
import android.os.Build.VERSION
import android.os.LocaleList
import com.liskovsoft.sharedutils.helpers.Helpers
import java.util.Locale
import java.util.StringTokenizer

open class LocaleUpdaterHelper {
    companion object {
        private const val LOCALE_EN_US = "en_US"
        private const val LOCALE_RU = "ru_RU"
        private val rusPackages = arrayOf("dkc.androidtv.tree", "dkc.video.fsbox", "dkc.video.hdbox", "dkc.video.uatv")

        @JvmStatic
        fun guessLocale(context: Context?): String? {
            if (isRussianPackagesInstalled(context)) {
                return LOCALE_RU
            }

            if (isChineseDevice()) {
                return LOCALE_EN_US
            }

            return null
        }

        @JvmStatic
        private fun isRussianPackagesInstalled(context: Context?): Boolean {
            for (info in Helpers.getInstalledPackages(context)) {
                if (isRussianPackage(info.packageName)) {
                    return true
                }
            }

            return false
        }

        @JvmStatic
        private fun isRussianPackage(pkgName: String?): Boolean {
            for (rusPackage in rusPackages) {
                if (rusPackage == pkgName) {
                    return true
                }
            }
            return false
        }

        @JvmStatic
        private fun isChineseDevice(): Boolean {
            val deviceName = Helpers.getDeviceName()

            when (deviceName) {
                "ChangHong Android TV (full_mst638)" -> return true
            }

            return false
        }

        @JvmStatic
        private fun isChineseLocale(context: Context?): Boolean {
            val script = LocaleUtility.getScript(Locale.getDefault())

            if (isChineseScript(script)) {
                return true
            }

            return false
        }

        @JvmStatic
        private fun isChineseScript(script: String?): Boolean {
            return when (script) {
                "Hani", "Hans", "Hant" -> true
                null -> throw NullPointerException()
                else -> false
            }
        }

        // short lang code. ex: "ru"
        @JvmStatic
        @Suppress("DEPRECATION")
        fun forceLocale(context: Context?, langCode: String?) {
            if (langCode.isNullOrEmpty()) {
                return
            }

            val locale = parseLangCode(langCode)!!
            val oldLocale = Locale.getDefault()
            if (oldLocale == locale) {
                return
            }

            Locale.setDefault(locale)
            val resources = context!!.getResources()
            val config = resources.configuration
            config.locale = locale

            if (VERSION.SDK_INT >= 24) {
                config.setLocales(LocaleList(locale))
            }

            resources.updateConfiguration(config, resources.displayMetrics)
        }

        @JvmStatic
        @Suppress("DEPRECATION")
        fun parseLangCode(langCode: String?): Locale? {
            if (langCode == null) {
                return null
            }

            val tokenizer = StringTokenizer(langCode, "_")
            val lang = tokenizer.nextToken()
            val country = if (tokenizer.hasMoreTokens()) tokenizer.nextToken() else ""
            return Locale(lang, country)
        }

        @JvmStatic
        fun getDefaultLocale(): String {
            val defaultLocale = Locale.getDefault()
            val lang = defaultLocale.language
            val country: String? = defaultLocale.country

            if (country == null || country.isEmpty()) {
                return String.format("%s", lang)
            }

            return String.format("%s_%S", lang, country)
        }
    }
}
