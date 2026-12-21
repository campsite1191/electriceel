package com.campsite1191.cove.smartyoutubetv2.common.prefs

import android.content.Context
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaGroup
import com.campsite1191.cove.smartyoutubetv2.common.prefs.common.DataSaverBase

/**
 * Hides videos older than the chosen period from the chosen sections (see OldVideoFilter).<br></br>
 * The period is kept while the filter is off, so the quick toggle on the main screen turns it back on as it was.<br></br>
 * Each account has its own values.
 */
class OldVideosData private constructor(context: Context) :
    // Saved right away: a save still pending when the account changes is dropped
    DataSaverBase(context, true, true) {
    fun isEnabled(): Boolean = getBoolean(ENABLED_INDEX)

    fun setEnabled(enable: Boolean) {
        setBoolean(ENABLED_INDEX, enable)
    }

    /**
     * One of [PERIODS_MONTHS]
     */
    /**
     * One of [PERIODS_MONTHS]
     */
    fun getPeriodMonths(): Int {
        // A value never set is saved as "null" when a later one is set, and comes back as -1
        val months = getInt(PERIOD_INDEX, DEFAULT_PERIOD_MONTHS)

        for (period in PERIODS_MONTHS) {
            if (period == months) {
                return months
            }
        }

        return DEFAULT_PERIOD_MONTHS
    }

    fun setPeriodMonths(months: Int) {
        setInt(PERIOD_INDEX, months)
    }

    /**
     * The button on the main screen that turns the filter on and off
     */
    fun isQuickToggleEnabled(): Boolean = getBoolean(QUICK_TOGGLE_INDEX)

    fun setQuickToggleEnabled(enable: Boolean) {
        setBoolean(QUICK_TOGGLE_INDEX, enable)
    }

    /**
     * The filter applies to the section, whether it's on or not. Home, Subscriptions and the subscription groups by default.
     */
    fun isSectionEnabled(sectionId: Int): Boolean = isSection(sectionId) && (sections and (1 shl sectionId)) != 0

    fun setSectionEnabled(sectionId: Int, enable: Boolean) {
        if (!isSection(sectionId)) {
            return
        }

        val sections = sections
        setInt(SECTIONS_INDEX, if (enable) sections or (1 shl sectionId) else sections and (1 shl sectionId).inv())
    }

    private val sections: Int
        get() {
            // A value never set is saved as "null" when a later one is set, and comes back as -1 (a real value has no bit 31)
            val sections = getInt(SECTIONS_INDEX, DEFAULT_SECTIONS)

            return if (sections == -1) DEFAULT_SECTIONS else sections
        }

    /**
     * Videos of the section older than the period are hidden now
     */
    fun isHidingEnabled(sectionId: Int): Boolean = isEnabled() && isSectionEnabled(sectionId)

    companion object {
        @JvmField
        val PERIODS_MONTHS = intArrayOf(1, 3, 6, 12, 24)
        private const val DEFAULT_PERIOD_MONTHS = 12

        // Storage layout. Don't change: the values are saved by index.
        private const val ENABLED_INDEX = 0
        private const val PERIOD_INDEX = 1
        private const val QUICK_TOGGLE_INDEX = 2

        // A bit per section, by the section id (MediaGroup.TYPE_*), the subscription groups as one (SectionFilterData.SECTION_CHANNEL_GROUPS)
        private const val SECTIONS_INDEX = 3
        private const val MAX_SECTION_ID = 30 // the bits of an int. Pinned items use hash ids, they're never filtered.

        // The feeds: Home, Subscriptions and the subscription groups, which are subscriptions too
        private val DEFAULT_SECTIONS = (1 shl MediaGroup.TYPE_HOME) or (1 shl MediaGroup.TYPE_SUBSCRIPTIONS) or
            (1 shl SectionFilterData.SECTION_CHANNEL_GROUPS)

        private var instance: OldVideosData? = null

        private fun isSection(sectionId: Int): Boolean = sectionId in 0..MAX_SECTION_ID

        @JvmStatic
        fun instance(context: Context?): OldVideosData =
            instance ?: OldVideosData(checkNotNull(context)).also { instance = it }

        /**
         * The next instance reads the saved values again
         */
        @JvmStatic
        fun resetInstanceForTesting() {
            instance = null
        }
    }
}
