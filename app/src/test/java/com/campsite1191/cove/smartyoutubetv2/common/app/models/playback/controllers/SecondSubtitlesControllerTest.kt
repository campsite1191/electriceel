package com.campsite1191.cove.playback.models.controllers

import android.net.Uri
import androidx.media3.common.util.Util
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaSubtitle
import com.campsite1191.cove.playback.models.controllers.SecondSubtitlesController.Language
import com.campsite1191.cove.playback.models.controllers.SecondSubtitlesController.Source
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Which file the second subtitles come from, and the languages they can be in. The subtitles are as YouTube's player response lists
 * them (see CaptionTrack, TranslatedCaptionTrack): a track's name ends with "*" for automatic captions and translations.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31])
class SecondSubtitlesControllerTest {
    private companion object {
        const val BASE = "https://www.youtube.com/api/timedtext?v=dQw4w9WgXcQ&caps=asr&xoaf=5&expire=1765000000"
        const val VTT = "text/vtt"
        val ENGLISH_AUTO = Subtitle(BASE + "&kind=asr&lang=en&fmt=vtt", "en", "English (auto-generated)*", "asr", true)
        val SPANISH = Subtitle(BASE + "&lang=es&name=&fmt=vtt", "es", "Spanish", null, true)
        val GERMAN = translation(ENGLISH_AUTO, "de", "German")
        val ENGLISH = translation(ENGLISH_AUTO, "en", "English")
        val FRENCH = translation(ENGLISH_AUTO, "fr", "French")
        val SUBTITLES: List<MediaSubtitle> = listOf(ENGLISH_AUTO, SPANISH, ENGLISH, FRENCH, GERMAN)

        /**
         * As the player's track names it (see Format#language)
         */
        fun firstLanguageOf(subtitle: Subtitle): String? = Util.normalizeLanguageCode(subtitle.name!!)

        fun translation(origin: Subtitle, languageCode: String, languageName: String): Subtitle {
            val url = if (languageCode == origin.languageCode) origin.baseUrl else origin.baseUrl + "&tlang=" + languageCode
            return Subtitle(url, languageCode, "$languageName*", origin.type, origin.isTranslatable)
        }

        fun namesOf(languages: List<Language>): List<String> = languages.map { it.name }

        fun codesOf(languages: List<Language>): List<String> = languages.map { it.code }
    }

    @Test
    fun translation_ofTheFirst() {
        val source = SecondSubtitlesController.findSource(SUBTITLES, firstLanguageOf(ENGLISH_AUTO), "de")

        assertNotNull(source)
        val query = Uri.parse(source!!.url)
        assertEquals("de", query.getQueryParameter("tlang"))
        assertEquals("en", query.getQueryParameter("lang"))
        assertEquals("asr", query.getQueryParameter("kind"))
        assertEquals(VTT, source.mimeType)
    }

    /**
     * A translation is put in step with the first (see SubtitleAligner): the first's file is loaded too
     */
    @Test
    fun aTranslation_isAlignedWithTheFirst() {
        val source = SecondSubtitlesController.findSource(SUBTITLES, firstLanguageOf(ENGLISH_AUTO), "de")

        assertNotNull(source)
        assertEquals(ENGLISH_AUTO.baseUrl, source!!.firstUrl)
        assertEquals(VTT, source.firstMimeType)
        // Automatic captions roll
        assertTrue(source.isFirstRolling)

        val underSpanish = SecondSubtitlesController.findSource(SUBTITLES, firstLanguageOf(SPANISH), "de")
        assertNotNull(underSpanish)
        assertEquals(SPANISH.baseUrl, underSpanish!!.firstUrl)
        assertFalse(underSpanish.isFirstRolling)
    }

    /**
     * The video's own captions under automatic captions, and the original under its translation, are timed as made: shown as they
     * come
     */
    @Test
    fun notATranslation_isntAligned() {
        assertNull(SecondSubtitlesController.findSource(SUBTITLES, firstLanguageOf(ENGLISH_AUTO), "es")!!.firstUrl)
        assertNull(SecondSubtitlesController.findSource(SUBTITLES, firstLanguageOf(GERMAN), "en")!!.firstUrl)
    }

    /**
     * The video's own captions under a caption track: shifted into step with it when they're off by one time (see
     * SubtitleAligner#shift), not paired by sentences
     */
    @Test
    fun theVideosOwn_underACaptionTrack_shiftedIntoStep() {
        val english = Subtitle(BASE + "&lang=en&name=&fmt=vtt", "en", "English", null, true)
        val source = SecondSubtitlesController.findSource(listOf(english, SPANISH), firstLanguageOf(english), "es")

        assertNotNull(source)
        assertEquals(SPANISH.baseUrl, source!!.url)
        assertEquals(english.baseUrl, source.firstUrl)
        assertTrue(source.isOwn)
        assertFalse(source.isFirstRolling)
        assertTrue(SecondSubtitlesController.findSource(SUBTITLES, firstLanguageOf(ENGLISH_AUTO), "es")!!.isOwn)
        assertFalse(SecondSubtitlesController.findSource(SUBTITLES, firstLanguageOf(ENGLISH_AUTO), "de")!!.isOwn)
    }

    @Test
    fun theVideosOwn_overATranslation() {
        val source = SecondSubtitlesController.findSource(SUBTITLES, firstLanguageOf(ENGLISH_AUTO), "es")

        assertNotNull(source)
        assertEquals(SPANISH.baseUrl, source!!.url)
    }

    @Test
    fun theFirstsLanguage_hasNone() {
        assertNull(SecondSubtitlesController.findSource(SUBTITLES, firstLanguageOf(ENGLISH_AUTO), "en"))
        assertNull(SecondSubtitlesController.findSource(SUBTITLES, firstLanguageOf(ENGLISH_AUTO), "en-GB"))
        assertNull(SecondSubtitlesController.findSource(SUBTITLES, firstLanguageOf(GERMAN), "de"))
    }

    /**
     * The original under its translation: the file the translation is made of
     */
    @Test
    fun underATranslation_theOriginal() {
        val source = SecondSubtitlesController.findSource(SUBTITLES, firstLanguageOf(GERMAN), "en")

        assertNotNull(source)
        val query = Uri.parse(source!!.url)
        assertNull(query.getQueryParameter("tlang"))
        assertEquals("en", query.getQueryParameter("lang"))
    }

    @Test
    fun underATranslation_anotherTranslationOfTheOriginal() {
        val source = SecondSubtitlesController.findSource(SUBTITLES, firstLanguageOf(GERMAN), "fr")

        assertNotNull(source)
        val query = Uri.parse(source!!.url)
        assertEquals("fr", query.getQueryParameter("tlang"))
        assertEquals("en", query.getQueryParameter("lang"))
    }

    @Test
    fun underTheVideosOwn_itsTranslation() {
        val source = SecondSubtitlesController.findSource(SUBTITLES, firstLanguageOf(SPANISH), "de")

        assertNotNull(source)
        val query = Uri.parse(source!!.url)
        assertEquals("de", query.getQueryParameter("tlang"))
        assertEquals("es", query.getQueryParameter("lang"))
    }

    @Test
    fun aFirstThatCantBeTranslated_takesAListedOne() {
        val korean = Subtitle(BASE + "&lang=ko&fmt=vtt", "ko", "Korean", null, false)
        val subtitles = listOf<MediaSubtitle>(korean, ENGLISH_AUTO)

        val source = SecondSubtitlesController.findSource(subtitles, firstLanguageOf(korean), "en")

        assertNotNull(source)
        assertEquals(ENGLISH_AUTO.baseUrl, source!!.url)
        assertNull(SecondSubtitlesController.findSource(subtitles, firstLanguageOf(korean), "de"))
    }

    @Test
    fun off_unknownFirst_orNoSubtitles_haveNone() {
        assertNull(SecondSubtitlesController.findSource(SUBTITLES, firstLanguageOf(ENGLISH_AUTO), null))
        assertNull(SecondSubtitlesController.findSource(SUBTITLES, null, "de"))
        assertNull(SecondSubtitlesController.findSource(SUBTITLES, Util.normalizeLanguageCode("Italian"), "de"))
        assertNull(SecondSubtitlesController.findSource(null, firstLanguageOf(ENGLISH_AUTO), "de"))
    }

    @Test
    fun languages_eachOnce_byName() {
        val languages = SecondSubtitlesController.listLanguages(SUBTITLES)

        assertEquals(listOf("English", "French", "German", "Spanish"), namesOf(languages))
        assertEquals(listOf("en", "fr", "de", "es"), codesOf(languages))
    }

    /**
     * An auto-dubbed video's automatic captions of a dub: not a second German beside the translation's
     */
    @Test
    fun languages_leaveOutTheAutomaticCaptionsOfALanguageListed() {
        val dub = Subtitle(BASE + "&kind=asr&lang=de-DE&variant=timing-optimized&fmt=vtt", "de-DE", "German (auto-generated)*", "asr", true)
        val subtitles = ArrayList(SUBTITLES)
        subtitles.add(dub)

        assertEquals(listOf("English", "French", "German", "Spanish"), namesOf(SecondSubtitlesController.listLanguages(subtitles)))
    }

    @Test
    fun languages_withoutTranslations_areTheTracks() {
        val korean = Subtitle(BASE + "&lang=ko&fmt=vtt", "ko", "Korean", null, false)
        val languages = SecondSubtitlesController.listLanguages(listOf(korean, ENGLISH_AUTO))

        assertEquals(listOf("English", "Korean"), namesOf(languages))
        assertTrue(SecondSubtitlesController.listLanguages(null).isEmpty())
    }

    @Test
    fun sameLanguage() {
        assertTrue(SecondSubtitlesController.isSameLanguage("en", "EN"))
        assertTrue(SecondSubtitlesController.isSameLanguage("en", "en-GB"))
        assertTrue(SecondSubtitlesController.isSameLanguage("pt_BR", "pt-br"))
        assertFalse(SecondSubtitlesController.isSameLanguage("zh-Hans", "zh-Hant"))
        assertFalse(SecondSubtitlesController.isSameLanguage("en", "de"))
        assertFalse(SecondSubtitlesController.isSameLanguage(null, "de"))
    }

    private class Subtitle(
        private val url: String?,
        private val code: String?,
        private val captionName: String?,
        private val captionType: String?,
        private val translatable: Boolean,
    ) : MediaSubtitle {
        override val baseUrl: String? get() = url
        override val isTranslatable: Boolean get() = translatable
        override val languageCode: String? get() = code
        override val vssId: String? get() = "a.$code"
        override val name: String? get() = captionName
        override val mimeType: String get() = VTT
        override val codecs: String get() = "wvtt"
        override val type: String? get() = captionType
    }
}
