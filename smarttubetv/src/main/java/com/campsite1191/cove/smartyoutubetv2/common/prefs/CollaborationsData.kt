package com.campsite1191.cove.smartyoutubetv2.common.prefs

import android.content.Context

/**
 * Marks or hides collaborations in the chosen sections (see CollaborationManager)
 */
class CollaborationsData private constructor(context: Context) : SectionFilterData(context) {
    override fun getDefaultMarkColor(): Int = AiSListFilterData.MARK_COLOR_GREEN

    companion object {
        private var instance: CollaborationsData? = null

        @JvmStatic
        fun instance(context: Context?): CollaborationsData =
            instance ?: CollaborationsData(checkNotNull(context)).also { instance = it }

        /**
         * The next instance reads the saved values again
         */
        @JvmStatic
        fun resetInstanceForTesting() {
            instance = null
        }
    }
}
