package com.campsite1191.cove.media.youtubeapi.videoinfo

import android.util.Log
import androidx.core.view.isNotEmpty
import com.campsite1191.cove.di.GlobalPreferencesEntryPoint
import com.campsite1191.cove.media.googlecommon.common.locale.LocaleManager
import com.campsite1191.cove.media.youtubeapi.app.nsigsolver.common.CacheService
import com.campsite1191.cove.media.youtubeapi.app.nsigsolver.common.CachedData
import com.campsite1191.cove.media.youtubeapi.videoinfo.models.TranslationLanguage
import com.campsite1191.cove.util.prefs.GlobalPreferences
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/**
 * The languages that subtitles translate to are the same for every video: they're kept between the runs, and a video doesn't wait for
 * a request of its own to get them (see VideoInfoService#applyFixesIfNeeded). For the language of the app, which names them. Each run
 * checks them again on its own thread (see VideoInfoService#checkTranslationLanguages).
 */
internal object TranslationLanguagesCache {
    private val TAG = TranslationLanguagesCache::class.java.simpleName
    private const val SECTION = "translation-languages"
    private const val KEY = "languages"
    private val json = Json { ignoreUnknownKeys = true }

    fun load(): List<TranslationLanguage>? {
        if (!GlobalPreferencesEntryPoint.isInitialized()) {
            return null
        }

        return try {
            val cached = CacheService.load(SECTION, KEY) ?: return null

            if (cached.version != getLanguage()) {
                return null
            }

            json.decodeFromString<List<List<String?>>>(cached.code)
                .mapNotNull { pair -> pair.getOrNull(0)?.let { TranslationLanguage(it, pair.getOrNull(1)) } }
                .takeIf { it.isNotEmpty() }
        } catch (e: Exception) {
            Log.e(TAG, String.format("Can't load the translation languages: %s", e.message))
            null
        }
    }

    fun store(languages: List<TranslationLanguage>) {
        if (!GlobalPreferencesEntryPoint.isInitialized()) {
            return
        }

        try {
            val code = json.encodeToString(languages.map { listOf(it.languageCode, it.languageName) })
            CacheService.store(SECTION, KEY, CachedData(code, getLanguage()))
        } catch (e: Exception) {
            Log.e(TAG, String.format("Can't store the translation languages: %s", e.message))
        }
    }

    private fun getLanguage(): String? = LocaleManager.instance().getLanguage()
}
