package com.campsite1191.cove.smartyoutubetv2.common.prefs

import android.content.Context

/**
 * Marks or hides the rows of channels in the chosen sections, e.g. Top channels you watch of Home (see MediaGroup.isChannelRow). Shown by default.
 */
class TopChannelsData private constructor(context: Context) : SectionFilterData(context) {
    /**
     * Shown: unlike a collaboration or a video in Watch later, the row is a kind of content someone may want as it is
     */
    override fun getDefaultMode(): Int = SectionFilterData.MODE_SHOW

    companion object {
        private var instance: TopChannelsData? = null

        @JvmStatic
        fun instance(context: Context?): TopChannelsData =
            instance ?: TopChannelsData(checkNotNull(context)).also { instance = it }

        /**
         * The next instance reads the saved values again
         */
        @JvmStatic
        fun resetInstanceForTesting() {
            instance = null
        }
    }
}
