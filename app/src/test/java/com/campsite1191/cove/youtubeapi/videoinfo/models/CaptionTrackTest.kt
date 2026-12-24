package com.campsite1191.cove.media.youtubeapi.videoinfo.models

import java.lang.reflect.Field
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * A caption track's URL is built once per format: its translations (one per language, ~156 per video) each ask for it
 */
class CaptionTrackTest {
    @After
    fun resetFormat() {
        CaptionTrack.sFormat = CaptionTrack.CaptionFormat.VTT
    }

    @Test
    fun theUrlHasTheFormat() {
        val url = track(BASE_URL).getBaseUrl()!!

        assertTrue(url, url.contains("fmt=vtt"))
        assertTrue(url, url.contains("signature=ABC123"))
        assertTrue(url, url.contains("lang=en"))
    }

    @Test
    fun theUrlIsBuiltOnce() {
        val track = track(BASE_URL)

        assertSame(track.getBaseUrl(), track.getBaseUrl())
    }

    @Test
    fun anotherFormatBuildsTheUrlAgain() {
        val track = track(BASE_URL)
        val vtt = track.getBaseUrl()!!

        CaptionTrack.sFormat = CaptionTrack.CaptionFormat.TTML
        val ttml = track.getBaseUrl()!!

        assertTrue(ttml, ttml.contains("fmt=ttml"))
        assertEquals(vtt.replace("fmt=vtt", "fmt=ttml"), ttml)

        CaptionTrack.sFormat = CaptionTrack.CaptionFormat.VTT
        assertEquals(vtt, track.getBaseUrl())
    }

    /**
     * The same as before the URL was kept: the origin's URL with the language asked for
     */
    @Test
    fun aTranslationIsTheOriginsUrlWithItsLanguage() {
        val origin = track(BASE_URL)
        val german = TranslatedCaptionTrack(origin, language("de"))

        assertEquals(origin.getBaseUrl() + "&tlang=de", german.getBaseUrl())
    }

    @Test
    fun aTranslationToTheOriginsLanguageIsTheOrigin() {
        val origin = track(BASE_URL)
        set(origin, "languageCodeValue", "en")

        assertEquals(origin.getBaseUrl(), TranslatedCaptionTrack(origin, language("en")).getBaseUrl())
    }

    /**
     * The mweb client's are relative
     */
    @Test
    fun aRelativeUrlGetsTheHost() {
        val url = track("/api/timedtext?v=nP7-2PuUl7o&lang=en").getBaseUrl()!!

        assertTrue(url, url.startsWith("https://www.youtube.com/api/timedtext?"))
    }

    @Test
    fun noBaseUrlHasNoUrl() {
        assertNull(track(null).getBaseUrl())
    }

    private fun track(baseUrl: String?): CaptionTrack {
        val track = CaptionTrack()
        set(track, "baseUrlValue", baseUrl)
        set(track, "languageCodeValue", "en")
        return track
    }

    private fun language(code: String): TranslationLanguage = TranslationLanguage(code, code)

    private fun set(target: Any, name: String, value: Any?) {
        var type: Class<*>? = target.javaClass

        while (type != null) {
            try {
                val field: Field = type.getDeclaredField(name)
                field.isAccessible = true
                field.set(target, value)
                return
            } catch (e: NoSuchFieldException) {
                type = type.superclass
            }
        }

        throw NoSuchFieldException(name)
    }

    private companion object {
        const val BASE_URL = "https://www.youtube.com/api/timedtext?v=nP7-2PuUl7o&caps=asr&xorp=true&expire=1794470000" +
            "&sparams=caps%2Cv%2Cxorp%2Cexpire&signature=ABC123&key=yt8&kind=asr&lang=en"
    }
}
