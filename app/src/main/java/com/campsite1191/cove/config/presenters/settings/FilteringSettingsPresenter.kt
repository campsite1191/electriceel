package com.campsite1191.cove.config.presenters.settings

import android.content.Context
import com.campsite1191.cove.R
import com.campsite1191.cove.config.prefs.CategoryFilterData
import com.campsite1191.cove.manager.VideoCategoryManager
import com.campsite1191.cove.model.SettingsPanel
import com.campsite1191.cove.model.SettingsRows
import com.campsite1191.cove.playback.models.ui.OptionItem
import com.campsite1191.cove.playback.models.ui.UiOptionItem
import com.campsite1191.cove.presenter.AppDialogPresenter
import com.campsite1191.cove.presenter.base.BasePresenter
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * The Hide or mark content card of the Content Filtering settings: Collaborations, Watch later, Shows, Streamed or Live,
 * Top channels you watch, Explore more topics and the categories of Home
 */
@Singleton
class FilteringSettingsPresenter @Inject constructor(
    @ApplicationContext context: Context,
    private val sectionFilterSettingsPresenter: SectionFilterSettingsPresenter,
    private val appDialogPresenter: AppDialogPresenter,
    private val categoryFilterData: Array<CategoryFilterData>
) : BasePresenter<Void>(context) {

    fun show() {
        // The caller's context localizes the panel it opens (see BasePresenter.context)
        appDialogPresenter.context = context
        appDialogPresenter.showPanel(
            requireNotNull(context).getString(R.string.content_filtering_filtering),
            object : SettingsPanel {
                override fun appendRows(rows: SettingsRows) {
                    this@FilteringSettingsPresenter.appendRows(rows)
                }
            },
            null
        )
    }

    /**
     * The rows of the panel show shows (see SettingsPanel)
     */
    fun appendRows(presenter: SettingsRows) {
        val options = mutableListOf<OptionItem>()
        options.add(
            createMenuItem(
                R.string.collaborations,
                R.string.collaborations_desc,
                { sectionFilterSettingsPresenter.collaborations(requireNotNull(context)).show() },
                settingsPanel { rows -> sectionFilterSettingsPresenter.collaborations(requireNotNull(context)).appendRows(rows) }
            )
        )
        options.add(
            createMenuItem(
                R.string.watch_later,
                R.string.watch_later_desc,
                { sectionFilterSettingsPresenter.watchLater(requireNotNull(context)).show() },
                settingsPanel { rows -> sectionFilterSettingsPresenter.watchLater(requireNotNull(context)).appendRows(rows) }
            )
        )
        options.add(
            createMenuItem(
                R.string.shows,
                R.string.shows_desc,
                { sectionFilterSettingsPresenter.shows(requireNotNull(context)).show() },
                settingsPanel { rows -> sectionFilterSettingsPresenter.shows(requireNotNull(context)).appendRows(rows) }
            )
        )
        options.add(
            createMenuItem(
                R.string.members,
                R.string.members_desc,
                { sectionFilterSettingsPresenter.members(requireNotNull(context)).show() },
                settingsPanel { rows -> sectionFilterSettingsPresenter.members(requireNotNull(context)).appendRows(rows) }
            )
        )
        options.add(
            createMenuItem(
                R.string.streamed,
                R.string.streamed_desc,
                { sectionFilterSettingsPresenter.streamed(requireNotNull(context)).show() },
                settingsPanel { rows -> sectionFilterSettingsPresenter.streamed(requireNotNull(context)).appendRows(rows) }
            )
        )
        options.add(
            createMenuItem(
                R.string.top_channels,
                R.string.top_channels_desc,
                { sectionFilterSettingsPresenter.topChannels(requireNotNull(context)).show() },
                settingsPanel { rows -> sectionFilterSettingsPresenter.topChannels(requireNotNull(context)).appendRows(rows) }
            )
        )
        options.add(
            createMenuItem(
                R.string.explore_topics,
                R.string.explore_topics_desc,
                { sectionFilterSettingsPresenter.exploreTopics(requireNotNull(context)).show() },
                settingsPanel { rows -> sectionFilterSettingsPresenter.exploreTopics(requireNotNull(context)).appendRows(rows) }
            )
        )

        val categories = createMenuItem(
            R.string.hide_content_categories,
            R.string.categories_desc,
            { showCategoriesMenu() },
            settingsPanel { rows -> appendCategoriesMenuRows(rows) }
        )
        options.add(categories)
        appendCategoriesKeyNote(categories, options)

        val title = requireNotNull(context).getString(R.string.content_filtering_filtering)
        presenter.appendCheckedCategory(title, options)
    }

    /**
     * Music, gaming, sports, news and tech in Home. Only with the user's own Data API key (see VideoCategoryManager).
     */
    private fun showCategoriesMenu() {
        // The caller's context localizes the panel it opens (see BasePresenter.context)
        appDialogPresenter.context = context
        appDialogPresenter.showPanel(
            requireNotNull(context).getString(R.string.hide_content_categories),
            object : SettingsPanel {
                override fun appendRows(rows: SettingsRows) {
                    this@FilteringSettingsPresenter.appendCategoriesMenuRows(rows)
                }
            },
            null
        )
    }

    /**
     * The rows of the menu showCategoriesMenu shows (see SettingsPanel)
     */
    private fun appendCategoriesMenuRows(presenter: SettingsRows) {
        val options = mutableListOf<OptionItem>()

        for (data in categoryFilterData) {
            options.add(
                createMenuItem(
                    data.titleResId,
                    data.descResId,
                    { sectionFilterSettingsPresenter.category(requireNotNull(context), data).show() },
                    settingsPanel { rows -> sectionFilterSettingsPresenter.category(requireNotNull(context), data).appendRows(rows) }
                )
            )
        }

        presenter.appendCheckedCategory(requireNotNull(context).getString(R.string.hide_content_categories), options)
    }

    /**
     * @param panel the rows of the menu, for the settings search
     */
    private fun createMenuItem(titleResId: Int, descriptionResId: Int, onSelect: Runnable, panel: SettingsPanel): OptionItem {
        val item = UiOptionItem.from(requireNotNull(context).getString(titleResId), requireNotNull(context).getString(descriptionResId)) { onSelect.run() }
        item.updateMenu(true)
        item.updatePanel(panel)
        return item
    }

    /**
     * Without the user's own Data API key (see VideoCategoryManager), greys out the categories and adds the note below them.
     * They're last in the list: the rows above stay where they are. Also the Categories of Hide content.
     */
    fun appendCategoriesKeyNote(categories: OptionItem, options: MutableList<OptionItem>) {
        if (VideoCategoryManager.isAvailable()) {
            return
        }

        categories.updateEnabled(false)
        val note = UiOptionItem.from(requireNotNull(context).getString(R.string.hide_content_categories_needs_key))
        note.updateNote(true)
        options.add(note)
    }
}

private fun settingsPanel(block: (SettingsRows) -> Unit): SettingsPanel = object : SettingsPanel {
    override fun appendRows(rows: SettingsRows) = block(rows)
}
