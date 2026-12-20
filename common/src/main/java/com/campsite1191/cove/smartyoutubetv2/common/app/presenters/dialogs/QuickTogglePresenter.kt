package com.campsite1191.cove.smartyoutubetv2.common.app.presenters.dialogs

import android.content.Context
import androidx.annotation.VisibleForTesting
import com.campsite1191.cove.mediaserviceinterfaces.data.MediaGroup
import com.campsite1191.cove.sharedutils.helpers.MessageHelpers
import com.campsite1191.cove.smartyoutubetv2.common.R
import com.campsite1191.cove.smartyoutubetv2.common.app.models.data.BrowseSection
import com.campsite1191.cove.smartyoutubetv2.common.app.models.data.VideoGroup
import com.campsite1191.cove.smartyoutubetv2.common.app.models.playback.ui.UiOptionItem
import com.campsite1191.cove.smartyoutubetv2.common.app.presenters.AppDialogPresenter
import com.campsite1191.cove.smartyoutubetv2.common.app.presenters.BrowsePresenter
import com.campsite1191.cove.smartyoutubetv2.common.app.presenters.base.BasePresenter
import com.campsite1191.cove.smartyoutubetv2.common.misc.AiSListManager
import com.campsite1191.cove.smartyoutubetv2.common.misc.OldVideoFilter
import com.campsite1191.cove.smartyoutubetv2.common.misc.ShownVideoFilter
import com.campsite1191.cove.smartyoutubetv2.common.prefs.AiSListFilterData
import com.campsite1191.cove.smartyoutubetv2.common.prefs.ChannelGroupFilterData
import com.campsite1191.cove.smartyoutubetv2.common.prefs.CollaborationsData
import com.campsite1191.cove.smartyoutubetv2.common.prefs.HideContentData
import com.campsite1191.cove.smartyoutubetv2.common.prefs.HomeRowsData
import com.campsite1191.cove.smartyoutubetv2.common.prefs.HomeRowsData.Row
import com.campsite1191.cove.smartyoutubetv2.common.prefs.OldVideosData
import com.campsite1191.cove.smartyoutubetv2.common.prefs.OpenedVideosData
import com.campsite1191.cove.smartyoutubetv2.common.prefs.SectionFilterData
import com.campsite1191.cove.smartyoutubetv2.common.prefs.StreamedData
import com.campsite1191.cove.smartyoutubetv2.common.prefs.WatchLaterData
import com.campsite1191.cove.youtubeapi.service.internal.MediaServiceData

/**
 * The quick toggle button on the main screen, next to the account button. It toggles the filters that have their quick toggle enabled:
 * Hide videos older than (Content Filtering | Hide content), the Shorts and the watched options (Content Filtering | Hide content |
 * Shorts, Watched), and the hiding of Watch later, AiSList, Streamed or Live and Collaborations (Content Filtering | Hide or mark
 * content, AiSList).
 * With one enabled, the button toggles it. With more, it opens a panel with a switch for each.
 */
class QuickTogglePresenter private constructor(context: Context) : BasePresenter<Void>(context) {
    /**
     * The quick toggle of the filter is enabled. The hiding of Hide or mark content and AiSList also has to be set to hide, and
     * a watched option has to be on: the toggle would change nothing otherwise.
     */
    fun isToggleEnabled(toggle: Int): Boolean {
        return when (toggle) {
            TOGGLE_OLD_VIDEOS -> OldVideosData.instance(context).isQuickToggleEnabled()
            TOGGLE_SHORTS -> MediaServiceData.instance().isShortsQuickToggleEnabled()
            TOGGLE_WATCHED -> MediaServiceData.instance().isWatchedQuickToggleEnabled() && isWatchedHidden()
            TOGGLE_AI -> {
                val aiData = AiSListFilterData.instance(context)
                aiData.isQuickToggleEnabled() && aiData.isSetToHide()
            }
            else -> {
                val data = getFilterData(toggle)
                data.isQuickToggleEnabled() && data.getMode() == SectionFilterData.MODE_HIDE
            }
        }
    }

    /**
     * The button is shown
     */
    fun isEnabled(): Boolean = enabledToggles.isNotEmpty()

    /**
     * The toggle the button turns off and on, or -1 when it opens the panel (or isn't shown)
     */
    fun getSingleToggle(): Int {
        val toggles = enabledToggles

        return if (toggles.size == 1) toggles[0] else -1
    }

    /**
     * The toggle is on: its filter hides the videos, as it's set
     */
    fun isHiding(toggle: Int): Boolean {
        return when (toggle) {
            TOGGLE_OLD_VIDEOS -> OldVideosData.instance(context).isEnabled()
            TOGGLE_SHORTS -> MediaServiceData.instance().isShortsQuickToggleHiding()
            TOGGLE_WATCHED -> MediaServiceData.instance().isWatchedQuickToggleHiding()
            TOGGLE_AI -> AiSListFilterData.instance(context).isQuickToggleHiding()
            else -> getFilterData(toggle).isQuickToggleHiding()
        }
    }

    private fun setHiding(toggle: Int, hide: Boolean) {
        when (toggle) {
            TOGGLE_OLD_VIDEOS -> OldVideosData.instance(context).setEnabled(hide)
            TOGGLE_SHORTS -> HideContentData.instance(context).setShortsQuickToggleHiding(hide)
            TOGGLE_WATCHED -> HideContentData.instance(context).setWatchedQuickToggleHiding(hide)
            TOGGLE_AI -> AiSListFilterData.instance(context).setQuickToggleHiding(hide)
            else -> getFilterData(toggle).setQuickToggleHiding(hide)
        }
    }

    /**
     * The button toggles its filter, or opens the panel with a switch for each
     */
    fun onClick() {
        val toggles = enabledToggles

        if (toggles.size > 1) {
            showToggles(toggles)
        } else if (toggles.size == 1) {
            val toggle = toggles[0]
            setHiding(toggle, !isHiding(toggle))
            MessageHelpers.showMessage(context, getState(toggle))
            applyToSection(toggles)
        }
    }

    /**
     * What the toggle does now, e.g. "Hiding Shorts"
     */
    fun getState(toggle: Int): String {
        val isHiding = isHiding(toggle)
        val context = requireContext()

        return when (toggle) {
            TOGGLE_OLD_VIDEOS -> {
                val data = OldVideosData.instance(context)

                if (isHiding) {
                    context.getString(R.string.hide_old_videos_on, OldVideoFilter.getPeriodTitle(context, data.getPeriodMonths()))
                } else {
                    context.getString(R.string.hide_old_videos_off)
                }
            }
            TOGGLE_SHORTS -> context.getString(if (isHiding) R.string.hide_shorts_on else R.string.hide_shorts_off)
            TOGGLE_WATCHED -> context.getString(
                if (isHiding) R.string.quick_toggle_watched_on else R.string.quick_toggle_watched_off
            )
            TOGGLE_WATCH_LATER -> context.getString(
                if (isHiding) R.string.quick_toggle_watch_later_on else R.string.quick_toggle_watch_later_off
            )
            TOGGLE_AI -> context.getString(if (isHiding) R.string.quick_toggle_ai_on else R.string.quick_toggle_ai_off)
            TOGGLE_STREAMED -> context.getString(
                if (isHiding) R.string.quick_toggle_streamed_on else R.string.quick_toggle_streamed_off
            )
            else -> context.getString(
                if (isHiding) R.string.quick_toggle_collaborations_on else R.string.quick_toggle_collaborations_off
            )
        }
    }

    private fun getSwitchTitle(toggle: Int): String {
        val context = requireContext()

        return when (toggle) {
            TOGGLE_OLD_VIDEOS -> context.getString(
                R.string.hide_old_videos_period,
                OldVideoFilter.getPeriodTitle(context, OldVideosData.instance(context).getPeriodMonths())
            )
            TOGGLE_SHORTS -> context.getString(R.string.enable_hide_shorts_options)
            TOGGLE_WATCHED -> context.getString(R.string.quick_toggle_watched)
            TOGGLE_WATCH_LATER -> context.getString(R.string.quick_toggle_watch_later)
            TOGGLE_AI -> context.getString(R.string.quick_toggle_ai)
            TOGGLE_STREAMED -> context.getString(R.string.quick_toggle_streamed)
            else -> context.getString(R.string.quick_toggle_collaborations)
        }
    }

    private val enabledToggles: List<Int>
        get() {
            val toggles = ArrayList<Int>()

            for (toggle in TOGGLES) {
                if (isToggleEnabled(toggle)) {
                    toggles.add(toggle)
                }
            }

            return toggles
        }

    /**
     * A switch per filter. The cards follow when the panel closes, if a switch of the section has changed (see applyToSection).
     */
    private fun showToggles(toggles: List<Int>) {
        val presenter = AppDialogPresenter.instance(requireContext())
        val isHidingBefore = BooleanArray(toggles.size)

        for (i in toggles.indices) {
            val toggle = toggles[i]
            isHidingBefore[i] = isHiding(toggle)

            presenter.appendSingleSwitch(
                UiOptionItem.from(
                    getSwitchTitle(toggle),
                    { option -> setHiding(toggle, option.isSelected()) },
                    isHidingBefore[i]
                )
            )
        }

        presenter.showDialog(requireContext().getString(R.string.quick_toggles)) {
            val changed = ArrayList<Int>()

            for (i in toggles.indices) {
                if (isHiding(toggles[i]) != isHidingBefore[i]) {
                    changed.add(toggles[i])
                }
            }

            applyToSection(changed)
        }
    }

    /**
     * Applies the filters again to the cards shown, without a reload, if a filter that has changed applies to the section
     * (see ShownVideoFilter). The other screens follow when they're back. Keeps the focus on the button, so it can be pressed again.
     */
    private fun applyToSection(changed: List<Int>) {
        val presenter = BrowsePresenter.instance(requireContext())
        val section = presenter.getCurrentSection() ?: return

        for (toggle in changed) {
            if (appliesTo(toggle, section)) {
                presenter.onFiltersApplied(ShownVideoFilter.apply(context))
                return
            }
        }
    }

    /**
     * The filter of the toggle changes what the section shows. In Home, also by a row added to it that goes by the section it comes
     * from (see VideoGroup.getFilterSectionId): the Subscriptions row, the rows of the subscription groups.
     */
    @VisibleForTesting
    fun appliesTo(toggle: Int, section: BrowseSection): Boolean {
        val sectionId = section.id
        val aiSListSection = VideoGroup.getAiSListSection(sectionId, section, null)

        if (appliesTo(toggle, sectionId, VideoGroup.getFilterSectionId(section, aiSListSection), aiSListSection)) {
            return true
        }

        if (sectionId != MediaGroup.TYPE_HOME) {
            return false
        }

        for (row in HomeRowsData.instance(context).getRows()) {
            if (row.type == Row.TYPE_SUBSCRIPTIONS && appliesTo(
                    toggle, MediaGroup.TYPE_SUBSCRIPTIONS, MediaGroup.TYPE_SUBSCRIPTIONS,
                    AiSListFilterData.SECTION_SUBSCRIPTIONS
                )
            ) {
                return true
            }

            if (row.type == Row.TYPE_CHANNEL_GROUP && appliesTo(
                    toggle, MediaGroup.TYPE_UNDEFINED, SectionFilterData.SECTION_CHANNEL_GROUPS,
                    AiSListFilterData.SECTION_CHANNEL_GROUPS
                )
            ) {
                return true
            }
        }

        return false
    }

    /**
     * @param groupType the type of the feed (MediaGroup.TYPE_*)
     * @param filterSectionId the section the filters know the feed by (see VideoGroup.getFilterSectionId), the subscription groups as one
     * @param aiSListSection the section AiSList knows the feed by (see VideoGroup.getAiSListSection)
     */
    private fun appliesTo(toggle: Int, groupType: Int, filterSectionId: Int, aiSListSection: Int): Boolean {
        return when (toggle) {
            TOGGLE_OLD_VIDEOS -> OldVideosData.instance(context).isSectionEnabled(filterSectionId)
            TOGGLE_SHORTS -> isShortsSection(groupType)
            TOGGLE_WATCHED -> VideoGroup.isOpenedVideoSection(aiSListSection, groupType)
            TOGGLE_AI -> AiSListManager.instance(context).isSetToHide(aiSListSection)
            else -> getFilterData(toggle).isSetToHide(filterSectionId)
        }
    }

    /**
     * A watched option the quick toggle turns off and on is on: Home, Subscriptions, the subscription groups or the opened videos.
     * Not Notifications: the notifications it removes on YouTube can't be brought back.
     */
    private fun isWatchedHidden(): Boolean {
        val data = MediaServiceData.instance()

        return data.isContentHiddenInSettings(MediaServiceData.CONTENT_WATCHED_HOME) ||
            data.isContentHiddenInSettings(MediaServiceData.CONTENT_WATCHED_SUBSCRIPTIONS) ||
            ChannelGroupFilterData.instance(context).isWatchedHidden() ||
            OpenedVideosData.instance(context).isHidden()
    }

    /**
     * The filter of a toggle of Hide or mark content
     */
    private fun getFilterData(toggle: Int): SectionFilterData {
        return when (toggle) {
            TOGGLE_WATCH_LATER -> WatchLaterData.instance(context)
            TOGGLE_STREAMED -> StreamedData.instance(context)
            else -> CollaborationsData.instance(context)
        }
    }

    private fun requireContext(): Context = checkNotNull(context) { "No context" }

    companion object {
        @JvmField
        val TOGGLE_OLD_VIDEOS = 0

        @JvmField
        val TOGGLE_SHORTS = 1

        @JvmField
        val TOGGLE_WATCH_LATER = 2

        @JvmField
        val TOGGLE_AI = 3

        @JvmField
        val TOGGLE_STREAMED = 4

        @JvmField
        val TOGGLE_COLLABORATIONS = 5

        @JvmField
        val TOGGLE_WATCHED = 6

        // In the order of the panel
        private val TOGGLES = intArrayOf(
            TOGGLE_OLD_VIDEOS, TOGGLE_SHORTS, TOGGLE_WATCHED, TOGGLE_WATCH_LATER, TOGGLE_AI, TOGGLE_STREAMED,
            TOGGLE_COLLABORATIONS
        )

        @JvmStatic
        fun instance(context: Context): QuickTogglePresenter = QuickTogglePresenter(context)

        /**
         * The sections the Shorts are hidden from (see MediaGroupOptions of MediaServiceCore). Not History: they're a row of their own there.
         */
        private fun isShortsSection(sectionId: Int): Boolean =
            sectionId == MediaGroup.TYPE_HOME || sectionId == MediaGroup.TYPE_SUBSCRIPTIONS ||
                sectionId == MediaGroup.TYPE_CHANNEL_UPLOADS || sectionId == MediaGroup.TYPE_NEWS ||
                sectionId == MediaGroup.TYPE_GAMING || sectionId == MediaGroup.TYPE_MUSIC || sectionId == MediaGroup.TYPE_SPORTS ||
                sectionId == MediaGroup.TYPE_LIVE || sectionId == MediaGroup.TYPE_MY_VIDEOS
    }
}
