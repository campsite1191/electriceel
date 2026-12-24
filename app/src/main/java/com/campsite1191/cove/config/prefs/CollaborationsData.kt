package com.campsite1191.cove.config.prefs

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Marks or hides collaborations in the chosen sections (see CollaborationManager)
 */
@Singleton
class CollaborationsData @Inject constructor(@ApplicationContext context: Context) : SectionFilterData(context) {
    override val defaultMarkColor: Int get() = AiSListFilterData.MARK_COLOR_GREEN
}
