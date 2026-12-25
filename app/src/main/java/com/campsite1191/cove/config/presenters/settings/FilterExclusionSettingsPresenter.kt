package com.campsite1191.cove.config.presenters.settings

import android.content.Context
import com.campsite1191.cove.R
import com.campsite1191.cove.config.prefs.CollaborationsData
import com.campsite1191.cove.config.prefs.FilterExclusionData
import com.campsite1191.cove.config.prefs.SectionFilterData
import com.campsite1191.cove.config.prefs.StreamedData
import com.campsite1191.cove.config.prefs.WatchLaterData
import com.campsite1191.cove.playback.models.ui.OptionItem
import com.campsite1191.cove.playback.models.ui.UiOptionItem
import com.campsite1191.cove.presenter.AppDialogPresenter
import com.campsite1191.cove.presenter.base.BasePresenter
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * The Hide or mark content filters set to hide that a channel is excluded from, picked in the video context menu.
 * The videos of the channel are marked instead (see FilterExclusionData).
 */
@Singleton
class FilterExclusionSettingsPresenter @Inject constructor(
    @ApplicationContext context: Context,
    private val data: FilterExclusionData,
    private val appDialogPresenter: AppDialogPresenter,
    private val collaborationsData: CollaborationsData,
    private val watchLaterData: WatchLaterData,
    private val streamedData: StreamedData
) : BasePresenter<Void>(context) {

    /**
     * A checked filter doesn't hide the videos of the channel. It's checked already when the channel is excluded from it.
     *
     * @param onChanged runs when the whole dialog closes, if the channel was excluded from a filter or included again. Might be null.
     */
    fun show(channelId: String, channelName: String, onChanged: Runnable?) {
        // The caller's context localizes the dialog (see BasePresenter.context)
        appDialogPresenter.context = context
        val excludedBefore = getExcludedFilters(channelId, channelName)

        val options = mutableListOf<OptionItem>()

        for (filter in hidingFilters) {
            options.add(
                UiOptionItem.from(
                    requireNotNull(context).getString(getTitleResId(filter)),
                    { option -> data.setExcluded(filter, channelId, channelName, option.isSelected()) },
                    data.isExcluded(filter, channelId, channelName)
                )
            )
        }

        val title = requireNotNull(context).getString(R.string.exclude_channel_from_hiding_title, channelName)
        appDialogPresenter.appendCheckedCategory(title, options)
        appDialogPresenter.showDialog(
            title,
            {
                if (onChanged != null && getExcludedFilters(channelId, channelName) != excludedBefore) {
                    onChanged.run()
                }
            }
        )
    }

    private fun getExcludedFilters(channelId: String, channelName: String): Int {
        var filters = 0

        for (filter in FilterExclusionData.FILTERS) {
            if (data.isExcluded(filter, channelId, channelName)) {
                filters = filters or filter
            }
        }

        return filters
    }

    /**
     * The filters a channel can be excluded from (FilterExclusionData.FILTER_*) that are set to hide
     */
    val hidingFilters: List<Int>
        get() {
            val filters = mutableListOf<Int>()

            for (filter in FilterExclusionData.FILTERS) {
                if (getFilterData(filter).mode == SectionFilterData.MODE_HIDE) {
                    filters.add(filter)
                }
            }

            return filters
        }

    private fun getFilterData(filter: Int): SectionFilterData = when (filter) {
        FilterExclusionData.FILTER_COLLABORATIONS -> collaborationsData
        FilterExclusionData.FILTER_WATCH_LATER -> watchLaterData
        else -> streamedData
    }

    private fun getTitleResId(filter: Int): Int = when (filter) {
        FilterExclusionData.FILTER_COLLABORATIONS -> R.string.collaborations
        FilterExclusionData.FILTER_WATCH_LATER -> R.string.watch_later
        else -> R.string.streamed
    }
}
