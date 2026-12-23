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
    private val mSectionFilterSettingsPresenter: SectionFilterSettingsPresenter,
    private val mAppDialogPresenter: AppDialogPresenter,
    private val mCategoryFilterData: Array<CategoryFilterData>,
) : BasePresenter<Void>(context) {

    fun show() {
        // The caller's context localizes the panel it opens (see BasePresenter.context)
        mAppDialogPresenter.context = context
        mAppDialogPresenter.showPanel(
            context!!.getString(R.string.content_filtering_filtering),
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
                Runnable { mSectionFilterSettingsPresenter.collaborations(context!!).show() },
                settingsPanel { rows -> mSectionFilterSettingsPresenter.collaborations(context!!).appendRows(rows) }
            )
        )
        options.add(
            createMenuItem(
                R.string.watch_later,
                R.string.watch_later_desc,
                Runnable { mSectionFilterSettingsPresenter.watchLater(context!!).show() },
                settingsPanel { rows -> mSectionFilterSettingsPresenter.watchLater(context!!).appendRows(rows) }
            )
        )
        options.add(
            createMenuItem(
                R.string.shows,
                R.string.shows_desc,
                Runnable { mSectionFilterSettingsPresenter.shows(context!!).show() },
                settingsPanel { rows -> mSectionFilterSettingsPresenter.shows(context!!).appendRows(rows) }
            )
        )
        options.add(
            createMenuItem(
                R.string.members,
                R.string.members_desc,
                Runnable { mSectionFilterSettingsPresenter.members(context!!).show() },
                settingsPanel { rows -> mSectionFilterSettingsPresenter.members(context!!).appendRows(rows) }
            )
        )
        options.add(
            createMenuItem(
                R.string.streamed,
                R.string.streamed_desc,
                Runnable { mSectionFilterSettingsPresenter.streamed(context!!).show() },
                settingsPanel { rows -> mSectionFilterSettingsPresenter.streamed(context!!).appendRows(rows) }
            )
        )
        options.add(
            createMenuItem(
                R.string.top_channels,
                R.string.top_channels_desc,
                Runnable { mSectionFilterSettingsPresenter.topChannels(context!!).show() },
                settingsPanel { rows -> mSectionFilterSettingsPresenter.topChannels(context!!).appendRows(rows) }
            )
        )
        options.add(
            createMenuItem(
                R.string.explore_topics,
                R.string.explore_topics_desc,
                Runnable { mSectionFilterSettingsPresenter.exploreTopics(context!!).show() },
                settingsPanel { rows -> mSectionFilterSettingsPresenter.exploreTopics(context!!).appendRows(rows) }
            )
        )

        val categories = createMenuItem(
            R.string.hide_content_categories,
            R.string.categories_desc,
            Runnable { showCategoriesMenu() },
            settingsPanel { rows -> appendCategoriesMenuRows(rows) }
        )
        options.add(categories)
        appendCategoriesKeyNote(categories, options)

        val title = context!!.getString(R.string.content_filtering_filtering)
        presenter.appendCheckedCategory(title, options)
    }

    /**
     * Music, gaming, sports, news and tech in Home. Only with the user's own Data API key (see VideoCategoryManager).
     */
    private fun showCategoriesMenu() {
        // The caller's context localizes the panel it opens (see BasePresenter.context)
        mAppDialogPresenter.context = context
        mAppDialogPresenter.showPanel(
            context!!.getString(R.string.hide_content_categories),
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

        for (data in mCategoryFilterData) {
            options.add(
                createMenuItem(
                    data.getTitleResId(),
                    data.getDescResId(),
                    Runnable { mSectionFilterSettingsPresenter.category(context!!, data).show() },
                    settingsPanel { rows -> mSectionFilterSettingsPresenter.category(context!!, data).appendRows(rows) }
                )
            )
        }

        presenter.appendCheckedCategory(context!!.getString(R.string.hide_content_categories), options)
    }

    /**
     * @param panel the rows of the menu, for the settings search
     */
    private fun createMenuItem(titleResId: Int, descriptionResId: Int, onSelect: Runnable, panel: SettingsPanel): OptionItem {
        val item = UiOptionItem.from(context!!.getString(titleResId), context!!.getString(descriptionResId)) { onSelect.run() }
        item.setMenu(true)
        item.setPanel(panel)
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

        categories.setEnabled(false)
        val note = UiOptionItem.from(context!!.getString(R.string.hide_content_categories_needs_key))
        note.setNote(true)
        options.add(note)
    }
}

private fun settingsPanel(block: (SettingsRows) -> Unit): SettingsPanel = object : SettingsPanel {
    override fun appendRows(rows: SettingsRows) = block(rows)
}
