package com.campsite1191.cove.smartyoutubetv2.common.prefs

import android.content.Context

/**
 * Marks or hides the shows (podcasts) in the chosen sections, e.g. the cards of Recommended shows (see MediaItem.isShow). Shown by default.
 */
class ShowsData private constructor(context: Context) : SectionFilterData(context) {
    /**
     * Shown: unlike a collaboration or a video in Watch later, a show is a kind of card someone may want as it is
     */
    override fun getDefaultMode(): Int = SectionFilterData.MODE_SHOW

    companion object {
        private var instance: ShowsData? = null

        @JvmStatic
        fun instance(context: Context?): ShowsData = instance ?: ShowsData(checkNotNull(context)).also { instance = it }

        /**
         * The next instance reads the saved values again
         */
        @JvmStatic
        fun resetInstanceForTesting() {
            instance = null
        }
    }
}
