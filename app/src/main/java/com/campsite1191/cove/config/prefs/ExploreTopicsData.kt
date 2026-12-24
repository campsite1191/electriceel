package com.campsite1191.cove.config.prefs

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Marks or hides the rows of topics that open a search in the chosen sections, e.g. Explore more topics of Home
 * (see MediaGroup.isSearchTopicRow). Shown by default.
 */
@Singleton
class ExploreTopicsData @Inject constructor(@ApplicationContext context: Context) : SectionFilterData(context) {
    /**
     * Shown: unlike a collaboration or a video in Watch later, the row is a kind of content someone may want as it is
     */
    override val defaultMode: Int get() = SectionFilterData.MODE_SHOW
}
