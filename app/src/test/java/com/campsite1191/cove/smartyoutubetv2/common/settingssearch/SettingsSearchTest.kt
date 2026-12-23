package com.campsite1191.cove.config.settingssearch

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The search on settings made here: the words in any order, typos, the place, English names
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31])
class SettingsSearchTest {
    @Test
    fun words_anyOrder_eachOneNeeded() {
        val entries = listOf(entry("Hide shorts everywhere"), entry("Hide watched videos"), entry("Shorts shelf"))

        assertEquals(listOf("Hide shorts everywhere"), find(entries, "shorts hide"))
        assertEquals(listOf("Hide shorts everywhere"), find(entries, "everywhere SHORTS hide"))
        assertEquals(listOf("Hide shorts everywhere", "Hide watched videos"), find(entries, "hide"))
        assertTrue(find(entries, "hide shorts zzqx").isEmpty())
        assertTrue(find(entries, "zzqx").isEmpty())
    }

    @Test
    fun words_partOfAWord() {
        val entries = listOf(entry("Auto-frame rate"), entry("Video buffer"))

        assertEquals(listOf("Auto-frame rate"), find(entries, "fram aut"))
        assertEquals(listOf("Video buffer"), find(entries, "buf vid"))
    }

    /**
     * One typo from 5 letters, two from 9, none under 5; two letters swapped are one typo
     */
    @Test
    fun typos_byTheLengthOfTheWord() {
        val entries = listOf(entry("Video buffer"), entry("Notifications"), entry("Language"))

        assertEquals(listOf("Video buffer"), find(entries, "vidoe"))
        assertEquals(listOf("Video buffer"), find(entries, "buffr"))
        assertTrue(find(entries, "vdeo").isEmpty())
        assertTrue(find(entries, "vidoe bfufer zzqx").isEmpty())
        // Two typos from 9 letters
        assertEquals(listOf("Notifications"), find(entries, "notifcatons"))
        // Not under 9
        assertTrue(find(entries, "lnaguge").isEmpty())
        assertEquals(listOf("Language"), find(entries, "lnaguage"))
    }

    /**
     * The start of a word with a typo, as it's typed
     */
    @Test
    fun typos_whileTyping() {
        val entries = listOf(entry("Subtitles"), entry("Video buffer"))

        assertEquals(listOf("Subtitles"), find(entries, "subtitel"))
        assertEquals(listOf("Subtitles"), find(entries, "sbutit"))
    }

    @Test
    fun typos_pastAscii() {
        val entries = listOf(entry("Субтитры"), entry("Видеобуфер"), entry("Παράμετροι βίντεο"))

        assertEquals(listOf("Субтитры"), find(entries, "субтитрв"))
        assertEquals(listOf("Субтитры"), find(entries, "субтитыр"))
        assertEquals(listOf("Παράμετροι βίντεο"), find(entries, "παραμετορι"))
        assertTrue(find(entries, "субтвтрв").isEmpty())
    }

    /**
     * Names that start with the text, have it, have each word; a choice that has it; each word anywhere; the same with typos.
     * The order of the settings inside each.
     */
    @Test
    fun order_ofTheRanks() {
        val entries = listOf(
            entry("Size", "Buffer", "Vidoe"), // A typo, and a word only in the place
            entry("Vidoe bufer"), // Typos in the name
            entry("Video quality", "Player › Buffer"), // Each word, one only in the place
            entry("Network", "", "Video buffer large"), // A choice
            entry("Buffer for video"), // Each word in the name
            entry("Large video buffer"), // The name has the text
            entry("Video buffer size"), // The name starts with the text
            entry("Video buffer")
        )

        assertEquals(
            listOf(
                "Video buffer size",
                "Video buffer",
                "Large video buffer",
                "Buffer for video",
                "Network",
                "Video quality",
                "Vidoe bufer",
                "Size"
            ),
            find(entries, "video buffer")
        )
    }

    /**
     * A single word: as before the words, then typos
     */
    @Test
    fun order_singleWord() {
        val entries = listOf(
            entry("Seek with buttons"),
            entry("Network", "", "Seekbar"),
            entry("Speed"),
            entry("Seeking")
        )

        assertEquals(listOf("Seek with buttons", "Seeking", "Network"), find(entries, "seek"))
        // From 5 letters: a typo, after the names that have it
        assertEquals(listOf("Seeking", "Seek with buttons", "Network"), find(entries, "seeki"))
    }

    /**
     * The place only helps: one word at least in the name or a choice
     */
    @Test
    fun path_onlyHelps() {
        val entries = listOf(
            entry("Video buffer", "Player › Video"),
            entry("Player buttons", "Player › General"),
            entry("Seek", "Player › General")
        )

        assertEquals(listOf("Video buffer"), find(entries, "player buffer"))
        assertEquals(listOf("Player buttons"), find(entries, "player"))
        assertEquals(listOf("Seek"), find(entries, "general seek"))
        assertTrue(find(entries, "general").isEmpty())
    }

    @Test
    fun languages() {
        val entries = listOf(
            entry("Vidéo", "Lecteur"),
            entry("Video", "Player"),
            entry("隐藏短视频"),
            entry("ショートを非表示")
        )

        assertEquals(listOf("Vidéo", "Video"), find(entries, "video"))
        assertEquals(listOf("Vidéo", "Video"), find(entries, "VIDÉO"))
        assertEquals(listOf("隐藏短视频"), find(entries, "短视频"))
        assertEquals(listOf("ショートを非表示"), find(entries, "非表示"))
    }

    /**
     * A card and the untitled list of its panel are one setting; at most max
     */
    @Test
    fun sameSettingOnce_atMostMax() {
        val entries = listOf(
            entry("Video buffer", "Player"),
            entry("Video buffer", "Player › Video buffer"),
            entry("Video speed"),
            entry("Video quality")
        )

        assertEquals(listOf("Video buffer", "Video speed", "Video quality"), find(entries, "video"))
        assertEquals(listOf("Video buffer", "Video speed"), titles(SettingsSearch.find(entries, "video", 2)))
    }

    /**
     * When the app isn't in English, the English names: after the ones found in its language
     */
    @Test
    fun english_afterTheLanguageOfTheApp() {
        val map = HashMap<String, List<String>>()
        map["видеобуфер"] = listOf("video buffer")
        map["плеер"] = listOf("player")
        val english = SettingsEnglishNames(map)
        val entries = listOf(
            entry("Видеобуфер", "Плеер", english),
            entry("Large buffer", "", english),
            entry("Буфер", "", english)
        )

        assertEquals(listOf("Large buffer", "Видеобуфер"), find(entries, "buffer"))
        assertEquals(listOf("Видеобуфер"), find(entries, "player buffer"))
        assertEquals(listOf("Буфер", "Видеобуфер"), find(entries, "буфер"))
        assertNotNull(entries[0].withEnglish)
        assertNull(entries[2].withEnglish)
    }

    private companion object {
        private fun find(entries: List<SettingEntry>, text: String): List<String> = titles(SettingsSearch.find(entries, text, 50))

        private fun titles(entries: List<SettingEntry>): List<String> = entries.map { it.title }

        private fun entry(title: String): SettingEntry = entry(title, "")

        /**
         * @param path its parts separated by " › "
         */
        private fun entry(title: String, path: String, vararg choices: String): SettingEntry = entry(title, path, null, *choices)

        private fun entry(title: String, path: String, english: SettingsEnglishNames?, vararg choices: String): SettingEntry {
            val parts = if (path.isEmpty()) emptyList() else path.split(" › ")
            return SettingEntry(
                SettingEntry.KIND_TOGGLE, title, parts, choices.toList(), IntArray(0), true, null, title,
                null, null, english
            )
        }
    }
}
