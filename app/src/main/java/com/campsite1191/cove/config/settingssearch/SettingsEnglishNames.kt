package com.campsite1191.cove.config.settingssearch

import android.annotation.SuppressLint
import android.content.Context
import android.content.res.Configuration
import android.util.Log
import com.campsite1191.cove.R
import com.campsite1191.cove.util.coroutines.Coroutines
import java.lang.reflect.Modifier
import java.util.Locale

/**
 * The English names of the settings when the app is in another language, so a setting is found by its English name too (e.g.
 * "buffer" while the app is in Russian: Видеобуфер). By their text: the strings of the app (R.string, with the strings of the
 * modules it uses) in its language, each to the same string in English. A name made of several strings or with a value in it
 * (e.g. "Exit from the player: Double back") isn't one of them: found in the language of the app only.<br></br>
 * A second catalog listed in English wouldn't do: most panels take their names from their presenters, in the language of the
 * app.
 */
internal class SettingsEnglishNames(english: Map<String, List<String>>) {
    /**
     * Normalized (see SettingsSearch.normalize): a text of the app to the English texts of its strings, when they differ
     */
    private val englishNamesByText: Map<String, List<String>> = english

    /**
     * @param texts normalized
     * @return the English texts of these, not among them
     */
    fun get(texts: List<String>): List<String> = texts.flatMap { englishNamesByText[it].orEmpty() }.filterNot { it in texts }.distinct()

    companion object {
        private val TAG = SettingsEnglishNames::class.java.simpleName

        /**
         * Of the language read last: the strings don't change while the app runs, the settings do (the catalog is listed again)
         */
        private var englishNamesCache: SettingsEnglishNames? = null
        private var cachedLocale: String? = null

        /**
         * Read in the background as the settings show (see [prefetch]), so the first search doesn't wait for them
         */
        fun prefetch(context: Context) {
            Coroutines.runAsync { create(context) }
        }

        /**
         * Read once per language, then kept. The settings listed on the main thread wait for a reading in the background to
         * end.
         *
         * @return null when the app is in English, or the strings can't be read
         */
        // Only reads strings in English, the default strings (values): in the app whatever its languages
        @SuppressLint("AppBundleLocaleChanges")
        @Synchronized
        fun create(context: Context): SettingsEnglishNames? {
            val resources = context.resources
            val locale = resources.configuration.locale

            if (locale == null || Locale.ENGLISH.language == locale.language) {
                return null
            }

            val cached = englishNamesCache

            if (cached != null && locale.toString() == cachedLocale) {
                return cached
            }

            try {
                val config = Configuration(resources.configuration)
                config.setLocale(Locale.ENGLISH)
                val english = context.createConfigurationContext(config).resources
                val result = HashMap<String, MutableList<String>>()

                R.string::class.java.fields
                    .filter { it.type == Int::class.javaPrimitiveType && Modifier.isStatic(it.modifiers) }
                    .forEach { field ->
                        val id = field.getInt(null)
                        val text = resources.getString(id)
                        val englishText = english.getString(id)

                        // Not translated
                        if (text == englishText) {
                            return@forEach
                        }

                        val normalizedText = SettingsSearch.normalize(text)
                        val normalizedEnglish = SettingsSearch.normalize(englishText)

                        if (normalizedText.isEmpty() || normalizedEnglish.isEmpty() || normalizedText == normalizedEnglish) {
                            return@forEach
                        }

                        result.getOrPut(normalizedText) { ArrayList(1) }
                            .let { if (normalizedEnglish !in it) it.add(normalizedEnglish) }
                    }

                val names = SettingsEnglishNames(result)
                englishNamesCache = names
                cachedLocale = locale.toString()
                return names
            } catch (e: IllegalAccessException) {
                Log.e(TAG, "Can't read the English names: $e")
                return null
            } catch (e: RuntimeException) {
                Log.e(TAG, "Can't read the English names: $e")
                return null
            }
        }
    }
}
