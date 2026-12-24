package com.campsite1191.cove.config.prefs

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Marks or hides the shows (podcasts) in the chosen sections, e.g. the cards of Recommended shows (see MediaItem.isShow). Shown by default.
 */
@Singleton
class ShowsData @Inject constructor(@ApplicationContext context: Context) : SectionFilterData(context) {
    /**
     * Shown: unlike a collaboration or a video in Watch later, a show is a kind of card someone may want as it is
     */
    override val defaultMode: Int get() = SectionFilterData.MODE_SHOW
}
