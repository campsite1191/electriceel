package com.campsite1191.cove.smartyoutubetv2.common.prefs

import android.content.Context
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaGroup
import com.campsite1191.cove.smartyoutubetv2.common.prefs.common.DataSaverBase

/**
 * Shows each video once in the rows of the chosen sections (see DuplicateFilter). None by default.<br></br>
 * Each account has its own values.
 */
class DuplicatesData private constructor(context: Context) :
    // Saved right away: a save still pending when the account changes is dropped
    DataSaverBase(context, true, true) {
    /**
     * The videos of the section are shown once now
     */
    fun isSectionEnabled(sectionId: Int): Boolean =
        isSupportedSection(sectionId) && (getInt(SECTIONS_INDEX, DEFAULT_SECTIONS) and (1 shl sectionId)) != 0

    fun setSectionEnabled(sectionId: Int, enable: Boolean) {
        if (!isSupportedSection(sectionId)) {
            return
        }

        val sections = getInt(SECTIONS_INDEX, DEFAULT_SECTIONS)
        setInt(SECTIONS_INDEX, if (enable) sections or (1 shl sectionId) else sections and (1 shl sectionId).inv())
    }

    companion object {
        // Storage layout. Don't change: the values are saved by index.
        private const val SECTIONS_INDEX = 0 // a bit per section, by the section id (MediaGroup.TYPE_*)
        private const val DEFAULT_SECTIONS = 0

        private var instance: DuplicatesData? = null

        @JvmStatic
        fun instance(context: Context?): DuplicatesData =
            instance ?: DuplicatesData(checkNotNull(context)).also { instance = it }

        /**
         * The sections of rows from the feeds. Not Playlists or My videos: the lists the user made may share their videos.
         * Pinned items use hash ids, they're never filtered.
         */
        @JvmStatic
        fun isSupportedSection(sectionId: Int): Boolean = when (sectionId) {
            MediaGroup.TYPE_HOME,
            MediaGroup.TYPE_KIDS_HOME,
            MediaGroup.TYPE_SPORTS,
            MediaGroup.TYPE_LIVE,
            MediaGroup.TYPE_GAMING,
            MediaGroup.TYPE_NEWS,
            MediaGroup.TYPE_MUSIC -> true
            else -> false
        }

        /**
         * The next instance reads the saved values again
         */
        @JvmStatic
        fun resetInstanceForTesting() {
            instance = null
        }
    }
}
