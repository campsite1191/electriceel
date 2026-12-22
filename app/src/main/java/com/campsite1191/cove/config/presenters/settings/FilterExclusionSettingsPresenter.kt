package com.campsite1191.cove.config.presenters.settings

import android.content.Context
import com.campsite1191.cove.R
import com.campsite1191.cove.playback.models.ui.OptionItem
import com.campsite1191.cove.playback.models.ui.UiOptionItem
import com.campsite1191.cove.di.AppDialogEntryPoint
import com.campsite1191.cove.presenter.AppDialogPresenter
import com.campsite1191.cove.presenter.base.BasePresenter
import com.campsite1191.cove.di.CollaborationsDataEntryPoint
import com.campsite1191.cove.config.prefs.FilterExclusionData
import com.campsite1191.cove.config.prefs.SectionFilterData
import com.campsite1191.cove.di.FilterExclusionDataEntryPoint
import com.campsite1191.cove.di.StreamedDataEntryPoint
import com.campsite1191.cove.di.WatchLaterDataEntryPoint

/**
 * The Hide or mark content filters set to hide that a channel is excluded from, picked in the video context menu.
 * The videos of the channel are marked instead (see FilterExclusionData).
 */
class FilterExclusionSettingsPresenter private constructor(context: Context) : BasePresenter<Void>(context) {
    private val mData: FilterExclusionData = FilterExclusionDataEntryPoint.from(context)

    /**
     * A checked filter doesn't hide the videos of the channel. It's checked already when the channel is excluded from it.
     *
     * @param onChanged runs when the whole dialog closes, if the channel was excluded from a filter or included again. Might be null.
     */
    fun show(channelId: String, channelName: String, onChanged: Runnable?) {
        val presenter: AppDialogPresenter = AppDialogEntryPoint.from(context)
        val excludedBefore = getExcludedFilters(channelId, channelName)

        val options = mutableListOf<OptionItem>()

        for (filter in getHidingFilters(context!!)) {
            options.add(
                UiOptionItem.from(
                    context!!.getString(getTitleResId(filter)),
                    { option -> mData.setExcluded(filter, channelId, channelName, option.isSelected()) },
                    mData.isExcluded(filter, channelId, channelName)
                )
            )
        }

        val title = context!!.getString(R.string.exclude_channel_from_hiding_title, channelName)
        presenter.appendCheckedCategory(title, options)
        presenter.showDialog(title, Runnable {
            if (onChanged != null && getExcludedFilters(channelId, channelName) != excludedBefore) {
                onChanged.run()
            }
        })
    }

    private fun getExcludedFilters(channelId: String, channelName: String): Int {
        var filters = 0

        for (filter in FilterExclusionData.FILTERS) {
            if (mData.isExcluded(filter, channelId, channelName)) {
                filters = filters or filter
            }
        }

        return filters
    }

    companion object {
        @JvmStatic
        fun instance(context: Context): FilterExclusionSettingsPresenter = FilterExclusionSettingsPresenter(context)

        /**
         * The filters a channel can be excluded from (FilterExclusionData.FILTER_*) that are set to hide
         */
        @JvmStatic
        fun getHidingFilters(context: Context): List<Int> {
            val filters = mutableListOf<Int>()

            for (filter in FilterExclusionData.FILTERS) {
                if (getFilterData(context, filter).getMode() == SectionFilterData.MODE_HIDE) {
                    filters.add(filter)
                }
            }

            return filters
        }

        private fun getFilterData(context: Context, filter: Int): SectionFilterData = when (filter) {
            FilterExclusionData.FILTER_COLLABORATIONS -> CollaborationsDataEntryPoint.from(context)
            FilterExclusionData.FILTER_WATCH_LATER -> WatchLaterDataEntryPoint.from(context)
            else -> StreamedDataEntryPoint.from(context)
        }

        private fun getTitleResId(filter: Int): Int = when (filter) {
            FilterExclusionData.FILTER_COLLABORATIONS -> R.string.collaborations
            FilterExclusionData.FILTER_WATCH_LATER -> R.string.watch_later
            else -> R.string.streamed
        }
    }
}
