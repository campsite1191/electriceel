package com.campsite1191.cove.config.prefs

import android.content.Context
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaGroup
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Marks or hides the videos of the account's Watch later in the chosen sections (see WatchLaterManager)
 */
@Singleton
class WatchLaterData @Inject constructor(@ApplicationContext context: Context) : SectionFilterData(context) {
    override fun getDefaultMarkColor(): Int = AiSListFilterData.MARK_COLOR_BLUE

    /**
     * Not its own section, where every video is in Watch later
     */
    override fun isFilteredSection(sectionId: Int): Boolean =
        sectionId != MediaGroup.TYPE_WATCH_LATER && super.isFilteredSection(sectionId)
}
