package com.campsite1191.cove.smartyoutubetv2.common.prefs

import android.content.Context
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaGroup

/**
 * Marks or hides the videos of the account's Watch later in the chosen sections (see WatchLaterManager)
 */
class WatchLaterData private constructor(context: Context) : SectionFilterData(context) {
    override fun getDefaultMarkColor(): Int = AiSListFilterData.MARK_COLOR_BLUE

    /**
     * Not its own section, where every video is in Watch later
     */
    override fun isFilteredSection(sectionId: Int): Boolean =
        sectionId != MediaGroup.TYPE_WATCH_LATER && super.isFilteredSection(sectionId)

    companion object {
        private var instance: WatchLaterData? = null

        @JvmStatic
        fun instance(context: Context?): WatchLaterData =
            instance ?: WatchLaterData(checkNotNull(context)).also { instance = it }

        /**
         * The next instance reads the saved values again
         */
        @JvmStatic
        fun resetInstanceForTesting() {
            instance = null
        }
    }
}
