package com.campsite1191.cove.media.youtubeapi.videoinfo.V2

import com.campsite1191.cove.di.GlobalPreferencesEntryPoint

import com.campsite1191.cove.media.googlecommon.common.locale.LocaleManager
import com.campsite1191.cove.util.prefs.GlobalPreferences
import com.campsite1191.cove.media.youtubeapi.app.nsigsolver.common.CacheService
import com.campsite1191.cove.media.youtubeapi.app.nsigsolver.common.CachedData
import com.campsite1191.cove.media.youtubeapi.videoinfo.models.TranslationLanguage
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

/**
 * The languages that subtitles translate to, kept between the runs (see VideoInfoService#hasFullTranslationLanguages)
 */
@RunWith(RobolectricTestRunner::class)
class TranslationLanguagesCacheTest {
    private var language: String? = null

    @Before
    fun setUp() {
        GlobalPreferencesEntryPoint.from(RuntimeEnvironment.getApplication())
        language = LocaleManager.instance().getLanguage()
        LocaleManager.instance().setLanguage("en")
    }

    @After
    fun tearDown() {
        LocaleManager.instance().setLanguage(language)
        CacheService.clear("translation-languages")
    }

    @Test
    fun theKeptLanguagesComeBack() {
        TranslationLanguagesCache.store(listOf(TranslationLanguage("af", "Afrikaans"), TranslationLanguage("ak", "Akan")))

        val languages = TranslationLanguagesCache.load()!!

        assertEquals(listOf("af", "ak"), languages.map { it.languageCode })
        assertEquals(listOf("Afrikaans", "Akan"), languages.map { it.languageName })
    }

    /**
     * They're named in the app's language
     */
    @Test
    fun anotherLanguageHasNone() {
        TranslationLanguagesCache.store(listOf(TranslationLanguage("af", "Afrikaans")))
        LocaleManager.instance().setLanguage("de")

        assertNull(TranslationLanguagesCache.load())
    }

    /**
     * However long ago they were kept: each run checks them again on its own thread (see VideoInfoService#checkTranslationLanguages)
     */
    @Test
    fun theKeptOnesAreTakenHoweverOld() {
        val monthAgo = System.currentTimeMillis() - 30 * 24 * 60 * 60 * 1_000L
        CacheService.store("translation-languages", "languages", CachedData("""[["af","Afrikaans"]]""", "en", monthAgo.toString()))

        assertEquals("Afrikaans", TranslationLanguagesCache.load()!![0].languageName)
    }

    @Test
    fun noneKeptHasNone() {
        assertNull(TranslationLanguagesCache.load())
    }
}
