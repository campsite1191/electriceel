package com.campsite1191.cove.config.presenters.settings

import android.app.Application
import com.campsite1191.cove.R
import com.campsite1191.cove.config.prefs.CategoryFilterData
import com.campsite1191.cove.config.prefs.CollaborationsData
import com.campsite1191.cove.config.prefs.SectionFilterData
import com.campsite1191.cove.di.CategoryFilterDataEntryPoint
import com.campsite1191.cove.di.CollaborationsDataEntryPoint
import com.campsite1191.cove.di.GlobalPreferencesEntryPoint
import com.campsite1191.cove.di.SectionFilterSettingsPresenterEntryPoint
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaGroup
import com.campsite1191.cove.model.SettingsPanel
import com.campsite1191.cove.model.SettingsRows
import com.campsite1191.cove.playback.models.ui.OptionCategory
import com.campsite1191.cove.playback.models.ui.OptionItem
import com.campsite1191.cove.presenter.service.SidebarServiceTesting
import com.campsite1191.cove.util.Utils
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/**
 * A row per section, each with the mode picked for it (Show, Mark or Hide), and a single mode for a filter of one section
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31])
class SectionFilterSettingsPresenterTest {
    private lateinit var app: Application
    private lateinit var presenter: SectionFilterSettingsPresenter
    private lateinit var collaborations: CollaborationsData

    @Before
    fun setUp() {
        app = RuntimeEnvironment.getApplication()
        presenter = SectionFilterSettingsPresenterEntryPoint.from(app)
        // Reaches this test application's graph: the legacy static helpers keep its context.
        GlobalPreferencesEntryPoint.from(app)
        collaborations = CollaborationsDataEntryPoint.from(app)
        collaborations.setMode(SectionFilterData.MODE_MARK) // the default
    }

    /**
     * The panels made the sidebar: dropped, or it writes its sidebar into the profiles of the tests run after this one
     */
    @After
    fun tearDown() {
        collaborations.setMode(SectionFilterData.MODE_MARK)
        collaborations.setQuickToggleEnabled(false)

        for (category in CategoryFilterDataEntryPoint.from(app)) {
            category.setMode(SectionFilterData.MODE_SHOW)
        }

        SidebarServiceTesting.reset()
        Utils.sHandler.removeCallbacksAndMessages(null)
    }

    @Test
    fun eachSectionHasARowOfItsMode() {
        collaborations.setMode(MediaGroup.TYPE_HOME, SectionFilterData.MODE_HIDE)
        collaborations.setMode(MediaGroup.TYPE_SEARCH, SectionFilterData.MODE_SHOW)
        val rows = collaborationsRows()

        assertModes(find(rows, R.string.header_home), R.string.collaborations_hide)
        assertModes(find(rows, R.string.header_subscriptions), R.string.collaborations_mark)
        assertModes(find(rows, R.string.subscription_groups), R.string.collaborations_mark)
        assertModes(find(rows, R.string.title_search), R.string.collaborations_show)
        assertModes(find(rows, R.string.channel_pages), R.string.collaborations_mark)
        assertModes(find(rows, R.string.suggestions), R.string.collaborations_mark)
        // A filter of several sections has no mode of its own
        assertNull(find(rows, R.string.content_block_action_type))
    }

    /**
     * Nothing is hidden from History: its row has no Hide
     */
    @Test
    fun historyHasNoHide() {
        val history = find(collaborationsRows(), R.string.header_history)

        assertNotNull(history)
        assertEquals(
            listOf(app.getString(R.string.collaborations_show), app.getString(R.string.collaborations_mark)),
            titles(history!!)
        )
    }

    @Test
    fun pickedModeIsTheSectionsOnly() {
        val home = find(collaborationsRows(), R.string.header_home)

        option(home!!, R.string.collaborations_hide)!!.onSelect(true)

        assertEquals(SectionFilterData.MODE_HIDE, collaborations.getMode(MediaGroup.TYPE_HOME))
        assertEquals(SectionFilterData.MODE_MARK, collaborations.getMode(MediaGroup.TYPE_SUBSCRIPTIONS))

        option(find(collaborationsRows(), R.string.header_subscriptions)!!, R.string.collaborations_show)!!.onSelect(true)

        assertEquals(SectionFilterData.MODE_SHOW, collaborations.getMode(MediaGroup.TYPE_SUBSCRIPTIONS))
        assertEquals(SectionFilterData.MODE_HIDE, collaborations.getMode(MediaGroup.TYPE_HOME))
    }

    /**
     * The quick toggle needs a section set to Hide, any of them; the label color a section set to Mark
     */
    @Test
    fun quickToggleNeedsAHideAndColorAMark() {
        val rows = collaborationsRows()
        val hides = ArrayList<OptionItem>()
        val marks = ArrayList<OptionItem>()

        for (row in rows) {
            if (row.type == OptionCategory.TYPE_RADIO_LIST && option(row, R.string.collaborations_mark) != null) {
                marks.add(option(row, R.string.collaborations_mark)!!)
                val hide = option(row, R.string.collaborations_hide)

                if (hide != null) {
                    hides.add(hide)
                }
            }
        }

        var quickToggle: OptionItem? = null

        for (row in rows) {
            if (row.type == OptionCategory.TYPE_SINGLE_SWITCH &&
                app.getString(R.string.quick_toggle) == row.options!![0].getTitle().toString()
            ) {
                quickToggle = row.options!![0]
            }
        }

        assertNotNull(quickToggle)
        assertTrue(hides.size > 5)
        assertEquals(marks.size - 1, hides.size) // all but History's
        assertEquals(hides, quickToggle!!.getRequired()!!.toList())

        val colors = find(rows, R.string.aislist_mark_color)!!

        for (color in colors.options!!) {
            assertEquals(marks, color.getRequired()!!.toList())
        }
    }

    /**
     * A category of Home has a section of its own alone: a single mode, the filter's
     */
    @Test
    fun filterOfOneSectionHasOneMode() {
        val music = CategoryFilterDataEntryPoint.from(app)[0]
        val rows = collect(presenter.category(app, music)::appendRows)
        val mode = find(rows, R.string.content_block_action_type)

        assertNotNull(mode)
        assertNull(find(rows, R.string.header_home))

        option(mode!!, R.string.categories_mark)!!.onSelect(true)

        assertEquals(SectionFilterData.MODE_MARK, music.getMode(MediaGroup.TYPE_HOME))
        assertEquals(SectionFilterData.MODE_MARK, music.getMode())
    }

    private fun collaborationsRows(): List<OptionCategory> = collect(presenter.collaborations(app)::appendRows)

    private fun collect(append: (SettingsRows) -> Unit): List<OptionCategory> =
        SettingsPanel.collect(object : SettingsPanel {
            override fun appendRows(rows: SettingsRows) {
                append(rows)
            }
        })

    /**
     * The one option of the row checked: the mode picked for the section
     */
    private fun assertModes(row: OptionCategory?, checkedResId: Int) {
        assertNotNull(row)
        assertEquals(OptionCategory.TYPE_RADIO_LIST, row!!.type)

        for (option in row.options!!) {
            assertEquals(
                option.getTitle().toString(),
                app.getString(checkedResId) == option.getTitle().toString(),
                option.isSelected()
            )
        }

        assertFalse(row.options!!.isEmpty())
    }

    private fun find(rows: List<OptionCategory>, titleResId: Int): OptionCategory? {
        for (row in rows) {
            if (row.title != null && app.getString(titleResId) == row.title.toString()) {
                return row
            }
        }

        return null
    }

    private fun option(row: OptionCategory, titleResId: Int): OptionItem? {
        for (option in row.options!!) {
            if (app.getString(titleResId) == option.getTitle().toString()) {
                return option
            }
        }

        return null
    }

    private fun titles(row: OptionCategory): List<String> {
        val titles = ArrayList<String>()

        for (option in row.options!!) {
            titles.add(option.getTitle().toString())
        }

        return titles
    }
}
