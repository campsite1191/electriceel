package com.campsite1191.cove.smartyoutubetv2.common.prefs

import android.content.Context

/**
 * Marks or hides the rows of topics that open a search in the chosen sections, e.g. Explore more topics of Home
 * (see MediaGroup.isSearchTopicRow). Shown by default.
 */
class ExploreTopicsData private constructor(context: Context) : SectionFilterData(context) {
    /**
     * Shown: unlike a collaboration or a video in Watch later, the row is a kind of content someone may want as it is
     */
    override fun getDefaultMode(): Int = SectionFilterData.MODE_SHOW

    companion object {
        private var instance: ExploreTopicsData? = null

        @JvmStatic
        fun instance(context: Context?): ExploreTopicsData =
            instance ?: ExploreTopicsData(checkNotNull(context)).also { instance = it }

        /**
         * The next instance reads the saved values again
         */
        @JvmStatic
        fun resetInstanceForTesting() {
            instance = null
        }
    }
}
