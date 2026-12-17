package com.liskovsoft.sharedutils.locale

import android.content.Context
import android.content.ContextWrapper
import android.os.Build.VERSION
import android.os.LocaleList
import android.util.DisplayMetrics
import java.util.Locale

/**
 * <a href="https://stackoverflow.com/questions/4985805/set-locale-programmatically">More info</a>
 */
open class LocaleContextWrapper(base: Context?) : ContextWrapper(base) {
    companion object {
        @JvmStatic
        fun wrap(context: Context?, newLocale: Locale?): Context? {
            return wrap(context, newLocale, null)
        }

        @JvmStatic
        @Suppress("DEPRECATION")
        fun wrap(context: Context?, newLocale: Locale?, customMetrics: DisplayMetrics?): Context? {
            if (newLocale == null) {
                return context
            }

            var ctx: Context = context!!
            val res = ctx.resources

            if (res == null) {
                return ctx
            }

            val configuration = res.configuration

            if (customMetrics != null) {
                configuration.densityDpi = (customMetrics.density * 160).toInt() // 160 is the baseline DPI
            }

            if (VERSION.SDK_INT >= 24) {
                configuration.setLocale(newLocale)

                val localeList = LocaleList(newLocale)
                LocaleList.setDefault(localeList)
                configuration.setLocales(localeList)

                ctx = ctx.createConfigurationContext(configuration)
            } else if (VERSION.SDK_INT >= 17) {
                configuration.setLocale(newLocale)
                ctx = ctx.createConfigurationContext(configuration)
            } else {
                configuration.locale = newLocale
                res.updateConfiguration(configuration, res.displayMetrics)
            }

            return ContextWrapper(ctx)
        }

        @JvmStatic
        @Suppress("DEPRECATION")
        fun applySavedLocale(context: Context?, newLocale: Locale?, customMetrics: DisplayMetrics?) {
            if (context == null) {
                return
            }

            if (newLocale == null) {
                return
            }

            val res = context.resources

            if (res == null) {
                return
            }

            val configuration = res.configuration

            if (customMetrics != null) {
                configuration.densityDpi = (customMetrics.density * 160).toInt() // 160 is the baseline DPI
            }

            configuration.locale = newLocale
            res.updateConfiguration(configuration, res.displayMetrics)
        }
    }
}
