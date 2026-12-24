package com.campsite1191.cove.config.prefs

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Marks or hides the rows of channels in the chosen sections, e.g. Top channels you watch of Home (see MediaGroup.isChannelRow). Shown by default.
 */
@Singleton
class TopChannelsData @Inject constructor(@ApplicationContext context: Context) : SectionFilterData(context) {
    /**
     * Shown: unlike a collaboration or a video in Watch later, the row is a kind of content someone may want as it is
     */
    override val defaultMode: Int get() = SectionFilterData.MODE_SHOW
}
