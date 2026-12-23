package com.campsite1191.cove.config.settingssearch

import android.app.Application
import com.campsite1191.cove.R
import com.campsite1191.cove.di.AppDialogEntryPoint
import com.campsite1191.cove.manager.AppDataSourceManager
import com.campsite1191.cove.model.SettingsItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowToast

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31])
class SettingsCatalogTest {
    @Test
    fun build_findsTheSettings() {
        val catalog = SettingsCatalog.build(RuntimeEnvironment.getApplication())

        assertTrue("Only " + catalog.entries.size, catalog.entries.size > 150)
    }

    /**
     * Read from what the cards declare: no panel is made by its presenter (e.g. Backup isn't held, its auto-backups wait while it
     * is), no screen started, no message
     */
    @Test
    fun build_opensNothing() {
        val app = RuntimeEnvironment.getApplication()

        SettingsCatalog.build(app)

        assertNull(Shadows.shadowOf(app).getNextStartedActivity())
        assertEquals(0, ShadowToast.shownToastCount())
        assertTrue(AppDialogEntryPoint.from(app).isEmpty())
    }

    /**
     * Each card declares what it opens, a section or a panel, so the search finds what's in it. Not the two whose rows are loaded
     * in the background: Accounts, Android channels.
     */
    @Test
    fun cards_declareWhatTheyOpen() {
        val app = RuntimeEnvironment.getApplication()
        val loaded = HashSet<String>()
        loaded.add(app.getString(R.string.settings_accounts))
        loaded.add(app.getString(R.string.home_screen_channels))
        val missing = ArrayList<String>()

        checkCards(app, AppDataSourceManager.instance().getSettingItems(app), loaded, missing)

        assertTrue(missing.toString(), missing.isEmpty())
    }

    /**
     * Not the rows of a menu greyed out in its panel: Categories, without a key of the Data API, can't be opened
     */
    @Test
    fun build_notInGreyedOutMenus() {
        val app = RuntimeEnvironment.getApplication()
        val catalog = SettingsCatalog.build(app)
        val categories = app.getString(R.string.hide_content_categories)
        var isListed = false

        for (entry in catalog.entries) {
            assertFalse(entry.toString(), categories == entry.menuItemTitle)
            isListed = isListed or (categories == entry.title)
        }

        // The row itself is
        assertTrue(isListed)
    }

    @Test
    fun search_findsSubtitles() {
        val catalog = SettingsCatalog.build(RuntimeEnvironment.getApplication())

        val found = SettingsSearch.find(catalog.entries, "subtitles", 10)

        assertFalse(found.isEmpty())
        assertTrue(found[0].toString(), found[0].toString().lowercase().contains("subtitle"))
    }

    /**
     * Names that start with the text typed first, any case; the words in any order find the same settings
     */
    @Test
    fun search_matchesTheWordsInAnyOrder() {
        val catalog = SettingsCatalog.build(RuntimeEnvironment.getApplication())
        val entries = catalog.entries

        val shorts = SettingsSearch.find(entries, "  HIDE   Shorts ", 50)
        assertFalse(shorts.isEmpty())
        assertTrue(shorts[0].title, shorts[0].title.lowercase().startsWith("hide shorts"))

        val all = SettingsSearch.find(entries, "hide shorts", entries.size)
        val reversed = SettingsSearch.find(entries, "shorts hide", entries.size)
        assertEquals(HashSet(all), HashSet(reversed))
        assertTrue(SettingsSearch.find(entries, "zzqx", 50).isEmpty())

        // Music isn't a setting's name: a choice of Set-up sections
        assertFalse(SettingsSearch.find(entries, "music", 50).isEmpty())
    }

    /**
     * In the menu a row of a panel opens: Hide content, then Shorts
     */
    @Test
    fun build_rowsOfMenus() {
        val catalog = SettingsCatalog.build(RuntimeEnvironment.getApplication())
        var everywhere: SettingEntry? = null

        for (entry in catalog.entries) {
            if (entry.title == "Hide shorts everywhere") {
                everywhere = entry
            }
        }

        assertNotNull(everywhere)
        assertEquals("Shorts", everywhere!!.menuItemTitle)
        assertEquals(SettingEntry.KIND_TOGGLE, everywhere.kind)
        assertEquals("Hide shorts everywhere", SettingsSearch.find(catalog.entries, "hide shorts everywhere", 3)[0].title)
    }

    /**
     * The items of the list a button opens to put in order: Settings isn't one of the Sidebar order, it's always last
     */
    @Test
    fun build_itemsOfOrderLists() {
        val catalog = SettingsCatalog.build(RuntimeEnvironment.getApplication())
        var order: SettingEntry? = null

        for (entry in catalog.entries) {
            if (entry.title == "Order of the sidebar") {
                order = entry
            }
        }

        assertNotNull(order)
        assertFalse(order!!.choices.isEmpty())
        assertTrue(order.choices.toString(), order.choices.contains("Home"))
        assertFalse(order.choices.contains("Settings"))
    }

    /**
     * The clocks of the player and the time of its controls bar are in the Time options of the player (were in the User interface's
     * Time options and the player's Show options). Home's clock stays in the User interface.
     */
    @Test
    fun build_timeOfThePlayerInItsTimeOptions() {
        val app = RuntimeEnvironment.getApplication()
        val catalog = SettingsCatalog.build(app)
        val player = app.getString(R.string.settings_player)
        val ui = app.getString(R.string.settings_main_ui)
        val time = app.getString(R.string.settings_time_options)

        for (titleId in intArrayOf(
            R.string.player_corner_clock,
            R.string.player_corner_ending_time,
            R.string.player_corner_clocks_auto_hide,
            R.string.player_corner_clocks_button,
            R.string.player_show_ending_time
        )) {
            val title = app.getString(titleId)
            var found = 0

            for (entry in catalog.entries) {
                if (entry.title == title) {
                    found++
                    assertEquals(entry.toString(), player, entry.path[0])
                    assertTrue(entry.toString(), entry.path.contains(time))
                    assertFalse(entry.toString(), entry.path.contains(app.getString(R.string.settings_show_options)))
                }
            }

            assertEquals(title, 1, found)
        }

        var homeClock: SettingEntry? = null

        for (entry in catalog.entries) {
            if (entry.title == app.getString(R.string.app_corner_clock)) {
                homeClock = entry
            }
        }

        assertNotNull(homeClock)
        assertEquals(homeClock!!.toString(), ui, homeClock.path[0])
        assertTrue(homeClock.toString(), homeClock.path.contains(time))
    }

    /**
     * The clocks button is in the player buttons too, as the other buttons
     */
    @Test
    fun build_clocksButtonInThePlayerButtons() {
        val app = RuntimeEnvironment.getApplication()
        val catalog = SettingsCatalog.build(app)
        var button: SettingEntry? = null

        for (entry in catalog.entries) {
            if (entry.title == app.getString(R.string.action_auto_hide_clocks)) {
                button = entry
            }
        }

        assertNotNull(button)
        assertEquals(SettingEntry.KIND_TOGGLE, button!!.kind)
        assertTrue(button.toString(), button.path.contains(app.getString(R.string.player_buttons)))
    }

    /**
     * The rows of the list a button opens: Music, in Set-up sections of the Sidebar
     */
    @Test
    fun build_rowsOfButtonLists() {
        val catalog = SettingsCatalog.build(RuntimeEnvironment.getApplication())
        var music: SettingEntry? = null

        for (entry in catalog.entries) {
            if (entry.title == "Music" && entry.path.contains("Set-up sections")) {
                music = entry
            }
        }

        assertNotNull(music)
        assertEquals("Set-up sections", music!!.menuItemTitle)
        assertEquals(SettingEntry.KIND_TOGGLE, music.kind)
    }

    /**
     * Only read when the app isn't in English
     */
    @Test
    fun englishNames_notInEnglish() {
        val app = RuntimeEnvironment.getApplication()

        assertNull(SettingsEnglishNames.create(app))

        for (entry in SettingsCatalog.build(app).entries) {
            assertNull(entry.toString(), entry.withEnglish)
        }
    }

    companion object {
        private fun checkCards(app: Application, cards: List<SettingsItem>, loaded: Set<String>, missing: MutableList<String>) {
            for (card in cards) {
                val cardCards = card.getCards()

                if (cardCards != null) {
                    checkCards(app, cardCards.getItems(app), loaded, missing)
                } else if (card.getPanel() == null && !loaded.contains(card.title)) {
                    missing.add(card.title)
                }
            }
        }

        private fun titles(entries: List<SettingEntry>): Set<String> {
            val result = HashSet<String>()

            for (entry in entries) {
                result.add(entry.title)
            }

            return result
        }
    }
}
