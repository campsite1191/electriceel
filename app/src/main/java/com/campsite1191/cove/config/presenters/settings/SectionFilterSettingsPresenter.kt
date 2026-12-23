package com.campsite1191.cove.config.presenters.settings

import android.content.Context
import com.campsite1191.cove.R
import com.campsite1191.cove.config.prefs.CategoryFilterData
import com.campsite1191.cove.config.prefs.CollaborationsData
import com.campsite1191.cove.config.prefs.ExploreTopicsData
import com.campsite1191.cove.config.prefs.FilterExclusionData
import com.campsite1191.cove.config.prefs.MembersData
import com.campsite1191.cove.config.prefs.SectionFilterData
import com.campsite1191.cove.config.prefs.ShowsData
import com.campsite1191.cove.config.prefs.StreamedData
import com.campsite1191.cove.config.prefs.TopChannelsData
import com.campsite1191.cove.config.prefs.WatchLaterData
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaGroup
import com.campsite1191.cove.model.SettingsPanel
import com.campsite1191.cove.model.SettingsRows
import com.campsite1191.cove.playback.models.ui.OptionCategory
import com.campsite1191.cove.playback.models.ui.OptionItem
import com.campsite1191.cove.playback.models.ui.UiOptionItem
import com.campsite1191.cove.presenter.AppDialogPresenter
import com.campsite1191.cove.presenter.base.BasePresenter
import com.campsite1191.cove.presenter.service.SidebarService
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Makes the cards of the Content Filtering settings that show, mark or hide a filter's videos: each section as picked for it, the
 * color of the label, the channels excluded from the hiding and the quick toggle of the hiding
 * (e.g. Collaborations, Watch later, Shows, Member videos, Streamed or Live, Top channels you watch, Explore more topics, a category of Home)
 */
@Singleton
class SectionFilterSettingsPresenter @Inject constructor(
    @ApplicationContext context: Context,
    private val mAppDialogPresenter: AppDialogPresenter,
    private val mSidebarService: SidebarService,
    private val mFilterExclusionData: FilterExclusionData,
    private val mCollaborationsData: CollaborationsData,
    private val mWatchLaterData: WatchLaterData,
    private val mShowsData: ShowsData,
    private val mMembersData: MembersData,
    private val mStreamedData: StreamedData,
    private val mTopChannelsData: TopChannelsData,
    private val mExploreTopicsData: ExploreTopicsData,
) : BasePresenter<Void>(context) {

    fun collaborations(context: Context): Panel =
        Panel(
            context, mCollaborationsData, R.string.collaborations,
            R.string.collaborations_show, R.string.collaborations_mark, R.string.collaborations_mark_desc, R.string.collaborations_hide,
            true, true, FilterExclusionData.FILTER_COLLABORATIONS, true
        )

    fun watchLater(context: Context): Panel =
        Panel(
            context, mWatchLaterData, R.string.watch_later,
            R.string.watch_later_show, R.string.watch_later_mark, R.string.watch_later_mark_desc, R.string.watch_later_hide,
            true, true, FilterExclusionData.FILTER_WATCH_LATER, true
        )

    fun shows(context: Context): Panel =
        Panel(
            context, mShowsData, R.string.shows,
            R.string.shows_show, R.string.shows_mark, R.string.shows_mark_desc, R.string.shows_hide,
            true, true, 0, false
        )

    /**
     * Hidden by default (see MembersData)
     */
    fun members(context: Context): Panel =
        Panel(
            context, mMembersData, R.string.members,
            R.string.members_show, R.string.members_mark, R.string.members_mark_desc, R.string.members_hide,
            true, true, 0, false
        )

    fun streamed(context: Context): Panel =
        Panel(
            context, mStreamedData, R.string.streamed,
            R.string.streamed_show, R.string.streamed_mark, R.string.streamed_mark_desc, R.string.streamed_hide,
            true, true, FilterExclusionData.FILTER_STREAMED, true
        )

    fun topChannels(context: Context): Panel =
        Panel(
            context, mTopChannelsData, R.string.top_channels,
            R.string.top_channels_show, R.string.top_channels_mark, R.string.top_channels_mark_desc, R.string.top_channels_hide,
            true, false, 0, false
        )

    /**
     * Home only (see CategoryFilterData)
     */
    fun category(context: Context, data: CategoryFilterData): Panel =
        Panel(
            context, data, data.getTitleResId(),
            R.string.categories_show, R.string.categories_mark, data.getMarkDescResId(), R.string.categories_hide,
            false, false, 0, false
        )

    fun exploreTopics(context: Context): Panel =
        Panel(
            context, mExploreTopicsData, R.string.explore_topics,
            R.string.explore_topics_show, R.string.explore_topics_mark, R.string.explore_topics_mark_desc, R.string.explore_topics_hide,
            true, false, 0, false
        )

    /**
     * A card of one filter, its sections as picked for it, the color of the label, the channels excluded from the hiding and the
     * quick toggle of the hiding
     */
    inner class Panel(
        context: Context,
        private val mData: SectionFilterData,
        private val mTitleResId: Int,
        showResId: Int,
        markResId: Int,
        private val mMarkDescResId: Int,
        hideResId: Int,
        private val mHasSections: Boolean,
        private val mHasPageSections: Boolean,
        private val mExclusionFilter: Int,
        private val mHasQuickToggle: Boolean
    ) : BasePresenter<Void>(context) {
        // Outside the sidebar: the title, the section id the filter knows it by (see VideoGroup.getFilterSectionId)
        private val pageSections = arrayOf(
            intArrayOf(R.string.title_search, MediaGroup.TYPE_SEARCH),
            intArrayOf(R.string.channel_pages, MediaGroup.TYPE_CHANNEL),
            intArrayOf(R.string.suggestions, MediaGroup.TYPE_SUGGESTIONS)
        )
        private val mModes: Array<IntArray> = arrayOf(
            intArrayOf(showResId, SectionFilterData.MODE_SHOW),
            intArrayOf(markResId, SectionFilterData.MODE_MARK),
            intArrayOf(hideResId, SectionFilterData.MODE_HIDE)
        )

        fun show() {
            // The caller's context localizes the panel it opens (see BasePresenter.context)
            mAppDialogPresenter.context = context
            mAppDialogPresenter.showPanel(
                context!!.getString(mTitleResId),
                object : SettingsPanel {
                    override fun appendRows(rows: SettingsRows) {
                        this@Panel.appendRows(rows)
                    }
                },
                null
            )
        }

        /**
         * The rows of the panel show shows (see SettingsPanel)
         */
        fun appendRows(presenter: SettingsRows) {
            val hideModes = mutableListOf<OptionItem>()
            val markModes = mutableListOf<OptionItem>()
            val modeCategories: List<OptionCategory> = if (mHasSections) createSectionCategories(hideModes, markModes)
                else listOf(createModeCategory(hideModes, markModes))

            appendQuickToggleSwitch(presenter, hideModes)

            for (category in modeCategories) {
                presenter.appendCategory(category)
            }

            appendMarkColorCategory(presenter, markModes)
            appendExcludedChannelsCategory(presenter)
        }

        /**
         * The mode of a filter of a single section, the filter's
         */
        private fun createModeCategory(hideModes: MutableList<OptionItem>, markModes: MutableList<OptionItem>): OptionCategory {
            val options = mutableListOf<OptionItem>()

            for (pair in mModes) {
                val option: OptionItem = UiOptionItem.from(
                    context!!.getString(pair[0]),
                    getModeDescription(pair[1]),
                    { mData.setMode(pair[1]) },
                    mData.getMode() == pair[1]
                )
                options.add(option)
                addMode(option, pair[1], hideModes, markModes)
            }

            // Titled as SponsorBlock's: not the filter's own name, which its page is titled with (e.g. a category of Home)
            return OptionCategory.radioList(context!!.getString(R.string.content_block_action_type), options)
        }

        /**
         * A row per section, the mode picked for it: the same sections as Hide videos older than, then Search, Channel pages and the
         * player's Suggestions for a filter of videos found there too, as far as it applies there (see SectionFilterData.isFilteredSection).
         * Such a filter has the sections of the subscription groups too, after Subscriptions.
         * History has no Hide: nothing is hidden from it, its videos are marked instead.
         */
        private fun createSectionCategories(hideModes: MutableList<OptionItem>, markModes: MutableList<OptionItem>): List<OptionCategory> {
            val titledSections = mutableListOf<IntArray>()

            for (section in mSidebarService.getDefaultSections().entries) {
                if (mData.isFilteredSection(section.value)) {
                    titledSections.add(intArrayOf(section.key, section.value))
                }

                if (mHasPageSections && section.value == MediaGroup.TYPE_SUBSCRIPTIONS) {
                    titledSections.add(intArrayOf(R.string.subscription_groups, SectionFilterData.SECTION_CHANNEL_GROUPS))
                }
            }

            if (mHasPageSections) {
                for (section in pageSections) {
                    if (mData.isFilteredSection(section[1])) {
                        titledSections.add(section)
                    }
                }
            }

            val categories = mutableListOf<OptionCategory>()

            for (section in titledSections) {
                val sectionId = section[1]
                val options = mutableListOf<OptionItem>()

                for (pair in mModes) {
                    if (pair[1] == SectionFilterData.MODE_HIDE && sectionId == MediaGroup.TYPE_HISTORY) {
                        continue
                    }

                    val option: OptionItem = UiOptionItem.from(
                        context!!.getString(pair[0]),
                        getModeDescription(pair[1]),
                        { optionItem ->
                            mData.setMode(sectionId, pair[1])

                            // A pick selects only the option picked: the others of the row are read later, when another row
                            // changes, to grey out the quick toggle and the label color (see their requirements)
                            for (other in options) {
                                if (other != optionItem) {
                                    other.setSelected(false)
                                }
                            }
                        },
                        mData.getMode(sectionId) == pair[1]
                    )
                    options.add(option)
                    addMode(option, pair[1], hideModes, markModes)
                }

                categories.add(OptionCategory.radioList(context!!.getString(section[0]), options))
            }

            return categories
        }

        private fun getModeDescription(mode: Int): String? =
            if (mode == SectionFilterData.MODE_MARK) context!!.getString(mMarkDescResId) else null

        /**
         * The button on the main screen that turns the hiding off and on, only for a filter that has one.
         * Greyed out while no section is set to Hide.
         */
        private fun appendQuickToggleSwitch(presenter: SettingsRows, hideModes: List<OptionItem>) {
            if (!mHasQuickToggle) {
                return
            }

            val quickToggle: OptionItem = UiOptionItem.from(
                context!!.getString(R.string.quick_toggle),
                { option ->
                    if (option.isSelected()) {
                        // Starts on: the videos are hidden as before
                        mData.setQuickToggleHiding(true)
                    }

                    mData.setQuickToggleEnabled(option.isSelected())
                },
                mData.isQuickToggleEnabled()
            )
            quickToggle.setRequired(*hideModes.toTypedArray())
            presenter.appendSingleSwitch(quickToggle)
        }

        /**
         * The colors of the AiSList marker. Greyed out while no section is set to Mark.
         */
        private fun appendMarkColorCategory(presenter: SettingsRows, markModes: List<OptionItem>) {
            val required = markModes.toTypedArray()
            val options = mutableListOf<OptionItem>()

            for (pair in AiSListSettingsPresenter.MARK_COLORS) {
                val option: OptionItem = UiOptionItem.from(
                    context!!.getString(pair[0]),
                    { mData.setMarkColor(pair[1]) },
                    mData.getMarkColor() == pair[1]
                )
                option.setRequired(*required)
                options.add(option)
            }

            presenter.appendRadioCategory(context!!.getString(R.string.aislist_mark_color), options)
        }

        /**
         * The channels excluded from the hiding in the video context menu (see FilterExclusionSettingsPresenter), only when there's one.
         * Unchecking includes a channel again. It stays in the list until the list is opened again, so it can be checked back.
         */
        private fun appendExcludedChannelsCategory(presenter: SettingsRows) {
            if (mExclusionFilter == 0) {
                return
            }

            val channels = mFilterExclusionData.getChannels(mExclusionFilter)

            if (channels.isEmpty()) {
                return
            }

            val options = mutableListOf<OptionItem>()

            for (channel in channels) {
                options.add(
                    UiOptionItem.from(
                        if (channel.second != null) channel.second else channel.first,
                        { option -> mFilterExclusionData.setExcluded(mExclusionFilter, channel.first, channel.second, option.isSelected()) },
                        true
                    )
                )
            }

            presenter.appendCheckedCategory(context!!.getString(R.string.excluded_channels), options)
        }

        private fun addMode(option: OptionItem, mode: Int, hideModes: MutableList<OptionItem>, markModes: MutableList<OptionItem>) {
            if (mode == SectionFilterData.MODE_HIDE) {
                hideModes.add(option)
            } else if (mode == SectionFilterData.MODE_MARK) {
                markModes.add(option)
            }
        }
    }
}
