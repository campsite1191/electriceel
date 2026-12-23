package com.campsite1191.cove.config.presenters.settings

import android.app.Application
import com.campsite1191.cove.R
import com.campsite1191.cove.di.PlayerDataEntryPoint
import com.campsite1191.cove.manager.AppDataSourceManager
import com.campsite1191.cove.model.SettingsItem
import com.campsite1191.cove.model.SettingsPanel
import com.campsite1191.cove.playback.models.controllers.AutoFrameRateController
import com.campsite1191.cove.playback.models.ui.OptionCategory
import com.campsite1191.cove.playback.models.ui.OptionItem
import com.campsite1191.cove.presenter.service.SidebarServiceTesting
import com.campsite1191.cove.util.AppDialogUtil
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/**
 * Menus open menus: the rows of Hide content's Shorts, of Hide or mark content's Collaborations and their Sections
 */
private const val MAX_MENU_DEPTH = 3

/**
 * The checked lists of the settings are switches, one per setting, but for the lists of what to hide (Content Filtering: Hide
 * content, Hide or mark content, AiSList) and Home rows: there a checkbox picks where or what, and only the quick toggles are switches.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31])
class SettingsTogglesTest {
    /**
     * The panels made the sidebar: dropped, or it writes its sidebar into the profiles of the tests run after this one (e.g.
     * AppPrefsSharedProfilesTest)
     */
    @After
    fun tearDown() {
        SidebarServiceTesting.reset()
    }

    @Test
    fun checkedLists_areSwitches_butTheHideLists() {
        val app = RuntimeEnvironment.getApplication()
        val hideCards = setOf(
            app.getString(R.string.hide_unwanted_content),
            app.getString(R.string.content_filtering_filtering),
            app.getString(R.string.aislist_provider),
        )
        // Picked from what can be in Home: checkboxes too
        val checkboxLists = setOf(app.getString(R.string.home_rows))
        val walk = Walk(app.getString(R.string.quick_toggle), hideCards, checkboxLists)

        walk.cards(app, AppDataSourceManager.instance().getSettingItems(app), "", false)

        assertTrue(walk.wrong.toString(), walk.wrong.isEmpty())
        // Each kind was looked at: the sweep can't pass on nothing found
        assertTrue("Switches: ${walk.switches}", walk.switches > 100)
        assertTrue("Checkboxes: ${walk.checkboxes}", walk.checkboxes > 20)
    }

    /**
     * The lists the player shows too, and the speed list's, opened from a button (not a declared panel)
     */
    @Test
    fun sharedLists_areSwitches() {
        val app = RuntimeEnvironment.getApplication()
        val lists = listOf(
            AutoFrameRateController.createAutoFrameRateCategory(app, PlayerDataEntryPoint.from(app)),
            AppDialogUtil.createAudioDelayCategory(app),
            AppDialogUtil.createSpeedMiscCategory(app),
        )

        for (list in lists) {
            assertTrue(list.title.toString(), list.type == OptionCategory.TYPE_CHECKBOX_LIST && !list.options.isNullOrEmpty())

            for (item in list.options!!) {
                assertTrue("${list.title}: ${item.getTitle()}", item.isToggle())
            }
        }
    }

    private class Walk(
        private val quickToggle: String,
        private val hideCards: Set<String>,
        private val checkboxLists: Set<String>,
    ) {
        val wrong: MutableList<String> = ArrayList()
        var switches = 0
        var checkboxes = 0

        fun cards(app: Application, cards: List<SettingsItem>, path: String, isHide: Boolean) {
            for (card in cards) {
                val cardPath = "$path/${card.title}"
                val isHideCard = isHide || hideCards.contains(card.title)

                if (card.getCards() != null) {
                    cards(app, card.getCards()!!.getItems(app), cardPath, isHideCard)
                } else if (card.getPanel() != null) {
                    panel(card.getPanel()!!, cardPath, isHideCard, 0)
                }
            }
        }

        private fun panel(panel: SettingsPanel, path: String, isHide: Boolean, depth: Int) {
            for (category in SettingsPanel.collect(panel)) {
                val options = category.options ?: continue

                for (item in options) {
                    if (item.isMenu() && item.getPanel() != null && depth < MAX_MENU_DEPTH) {
                        panel(item.getPanel()!!, "$path/${item.getTitle()}", isHide, depth + 1)
                    }

                    if (category.type != OptionCategory.TYPE_CHECKBOX_LIST || !isCheckable(item)) {
                        continue
                    }

                    val where = "$path/${category.title}: ${item.getTitle()}"
                    val isCheckboxList = isHide || checkboxLists.contains(category.title.toString())

                    if (item.isToggle()) {
                        switches++

                        // Only the quick toggles are switches among what to hide
                        if (isCheckboxList && quickToggle != item.getTitle()?.toString()) {
                            wrong.add("switch $where")
                        }
                    } else {
                        checkboxes++

                        if (!isCheckboxList) {
                            wrong.add("checkbox $where")
                        }
                    }
                }
            }
        }

        companion object {
            private fun isCheckable(item: OptionItem): Boolean {
                return !item.isNote() && !item.isSeparator() && !item.isLabel() && !item.isMenu() && item.getRadio() == null
            }
        }
    }
}
