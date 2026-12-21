package com.campsite1191.cove.smartyoutubetv2.common.prefs

import android.content.Context
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaGroup

/**
 * Marks or hides the live streams that ended in the chosen sections, e.g. "Streamed 5 hours ago" (see CompactInfo.isStreamed),
 * and the ones that are live now. The setting is called Streamed or Live.
 */
class StreamedData private constructor(context: Context) : SectionFilterData(context) {
    override fun getDefaultMarkColor(): Int = AiSListFilterData.MARK_COLOR_PURPLE

    /**
     * Not the Live section, where every video is a stream
     */
    override fun isFilteredSection(sectionId: Int): Boolean =
        sectionId != MediaGroup.TYPE_LIVE && super.isFilteredSection(sectionId)

    companion object {
        private var instance: StreamedData? = null

        @JvmStatic
        fun instance(context: Context?): StreamedData =
            instance ?: StreamedData(checkNotNull(context)).also { instance = it }

        /**
         * Hide streams from Subscriptions of Hide content is part of this filter now: the account that had it checked hides streams
         * in Subscriptions with it, unless its mode was picked already (see AppPrefs.migrateHiddenStreams)
         *
         * @return the new values or null when the mode was picked
         */
        @JvmStatic
        fun hideInSubscriptions(data: String?): String? =
            SectionFilterData.setToHideIn(data, MediaGroup.TYPE_SUBSCRIPTIONS)

        /**
         * The next instance reads the saved values again
         */
        @JvmStatic
        fun resetInstanceForTesting() {
            instance = null
        }
    }
}
