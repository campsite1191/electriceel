package com.campsite1191.cove.config.prefs

import android.content.Context
import com.campsite1191.cove.config.prefs.common.DataSaverBase
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Where videos from channels listed by AiSList are marked, and how channels are reported to it.<br></br>
 * Each list has its own set of sections. Every section but Search is on by default. Search is off by default because its cards carry no
 * channel handles: each new channel needs a handle lookup before it can be marked, so the marker may appear after the result card
 * (see AiSListManager.resolveHandles). Each account has its own.<br></br>
 * Saved right away: a save still pending when the account changes is dropped.
 */
@Singleton
class AiSListFilterData @Inject constructor(@ApplicationContext context: Context) : DataSaverBase(context, true, true) {

    /**
     * The list applies to the section (its own switch or Everything)
     */
    fun isSectionEnabled(list: Int, section: Int): Boolean = isEverythingEnabled(list) || isSectionChecked(list, section)

    /**
     * The section's own switch, regardless of Everything. On by default, except in Search (see the class)
     */
    fun isSectionChecked(list: Int, section: Int): Boolean = getBoolean(getIndex(list, section), section != SECTION_SEARCH)

    fun setSectionEnabled(list: Int, section: Int, enable: Boolean) {
        setBoolean(getIndex(list, section), enable)
    }

    /**
     * The list applies to every section
     */
    fun isEverythingEnabled(list: Int): Boolean = getBoolean(EVERYTHING_INDEX + list)

    fun setEverythingEnabled(list: Int, enable: Boolean) {
        setBoolean(EVERYTHING_INDEX + list, enable)
    }

    /**
     * Who a reported channel is credited to: [.REPORT_AS_ANONYMOUS] or [.REPORT_AS_ACCOUNT_NAME]
     */
    val reportAs: Int get() = getInt(REPORT_AS_INDEX, REPORT_AS_ANONYMOUS)

    fun applyReportAs(reportAs: Int) {
        setInt(REPORT_AS_INDEX, reportAs)
    }

    /**
     * A channel AiSList took the report of is blocked too (see BlockedChannelData)
     */
    fun isBlockOnReportEnabled(): Boolean = getBoolean(BLOCK_ON_REPORT_INDEX)

    fun applyBlockOnReportEnabled(enable: Boolean) {
        setBoolean(BLOCK_ON_REPORT_INDEX, enable)
    }

    /**
     * ARGB color of the "AI" marker for the list or [.MARK_COLOR_OFF]
     */
    fun getMarkColor(list: Int): Int = getInt(getMarkColorIndex(list), MARK_COLOR_OFF)

    fun setMarkColor(list: Int, color: Int) {
        setInt(getMarkColorIndex(list), color)
    }

    companion object {
        const val LIST_BLOCKLIST = 0
        const val LIST_WARNLIST = 1
        const val SECTION_HOME = 0
        const val SECTION_SEARCH = 1
        const val SECTION_SUBSCRIPTIONS = 2
        const val SECTION_SUGGESTIONS = 3
        const val SECTION_CHANNELS = 4
        const val SECTION_HISTORY = 5
        const val SECTION_PLAYLISTS = 6
        const val SECTION_WATCH_LATER = 7
        const val SECTION_CHANNEL_GROUPS = 8
        const val SECTION_COUNT = 9

        // Storage layout. Don't change: the values are saved by index.
        private const val FIRST_SECTION_COUNT = 5
        private const val MORE_SECTION_COUNT = 3
        private const val MARK_INDEX = 2 * FIRST_SECTION_COUNT // legacy mark switches
        private const val MARK_COLOR_INDEX = MARK_INDEX + 1
        private const val MORE_SECTIONS_INDEX = MARK_COLOR_INDEX + 1
        private const val EVERYTHING_INDEX = MORE_SECTIONS_INDEX + 2 * MORE_SECTION_COUNT
        private const val WARNLIST_MARK_COLOR_INDEX = EVERYTHING_INDEX + 2
        private const val WARNLIST_MARK_INDEX = WARNLIST_MARK_COLOR_INDEX + 1 // legacy mark switch
        private const val LEGACY_MARK_MODE_INDEX = WARNLIST_MARK_INDEX + 1 // reserved; old modes must not affect marking
        private const val REPORT_AS_INDEX = LEGACY_MARK_MODE_INDEX + 2
        private const val BLOCK_ON_REPORT_INDEX = REPORT_AS_INDEX + 1
        private const val LEGACY_QUICK_TOGGLE_INDEX = BLOCK_ON_REPORT_INDEX + 1 // reserved
        private const val LEGACY_QUICK_TOGGLE_SHOWING_INDEX = LEGACY_QUICK_TOGGLE_INDEX + 1 // reserved
        private const val CHANNEL_GROUPS_INDEX = LEGACY_QUICK_TOGGLE_SHOWING_INDEX + 1
        const val REPORT_AS_ANONYMOUS = 0
        const val REPORT_AS_ACCOUNT_NAME = 1
        const val MARK_COLOR_OFF = 0
        const val MARK_COLOR_RED = 0xFFFF0000.toInt()
        const val MARK_COLOR_ORANGE = 0xFFFF9800.toInt()
        const val MARK_COLOR_YELLOW = 0xFFFFEB3B.toInt()
        const val MARK_COLOR_GREEN = 0xFF4CAF50.toInt()
        const val MARK_COLOR_BLUE = 0xFF2196F3.toInt()
        const val MARK_COLOR_PURPLE = 0xFF9C27B0.toInt()

        /**
         * Saved color (the key, don't change) -> shade on an unselected (dark) card, shade on the selected (light) card.<br></br>
         * Each shade has at least 4.5:1 contrast on its card in the default theme (teal #004B53 / white #FFFFFF),
         * except the red: it's fire engine red #CE2029 on both cards (1.8:1 on teal, 5.4:1 on white).
         */
        private val MARK_SHADES = arrayOf(
            intArrayOf(MARK_COLOR_RED, 0xFFCE2029.toInt(), 0xFFCE2029.toInt()), // fire engine red
            intArrayOf(MARK_COLOR_ORANGE, 0xFFFFA000.toInt(), 0xFFB85C00.toInt()),
            intArrayOf(MARK_COLOR_YELLOW, 0xFFD1AE00.toInt(), 0xFF8A7300.toInt()),
            intArrayOf(MARK_COLOR_GREEN, 0xFF2BCA30.toInt(), 0xFF1D8720.toInt()),
            intArrayOf(MARK_COLOR_BLUE, 0xFF69B7F7.toInt(), 0xFF0B78D0.toInt()),
            intArrayOf(MARK_COLOR_PURPLE, 0xFFD69CF6.toInt(), 0xFFA742D6.toInt())
        )

        /**
         * The shade of a saved marker color that reads well on the card
         * @param selected the card is selected (light background)
         */
        fun getMarkShade(color: Int, selected: Boolean): Int {
            for (shades in MARK_SHADES) {
                if (shades[0] == color) {
                    return if (selected) shades[2] else shades[1]
                }
            }

            return color
        }

        private fun getMarkColorIndex(list: Int): Int = if (list == LIST_WARNLIST) WARNLIST_MARK_COLOR_INDEX else MARK_COLOR_INDEX

        private fun getIndex(list: Int, section: Int): Int {
            if (section < FIRST_SECTION_COUNT) {
                return list * FIRST_SECTION_COUNT + section
            }

            if (section == SECTION_CHANNEL_GROUPS) {
                return CHANNEL_GROUPS_INDEX + list
            }

            return MORE_SECTIONS_INDEX + list * MORE_SECTION_COUNT + section - FIRST_SECTION_COUNT
        }
    }
}
