package com.campsite1191.cove.smartyoutubetv2.common.prefs

import android.content.Context
import com.campsite1191.cove.smartyoutubetv2.common.prefs.common.DataSaverBase

/**
 * Where to hide videos from channels listed by AiSList, and how channels are reported to it.<br></br>
 * Each list has its own set of sections. Every section but Search is on and the lists mark in them by default (they don't hide).
 * Search is off because its cards carry no channel handles: each new channel would have to be looked up before it could be
 * marked (see AiSListManager.resolveHandles), which holds the results back. Each account has its own.
 */
class AiSListFilterData private constructor(context: Context) :
    // Saved right away: a save still pending when the account changes is dropped
    DataSaverBase(context, true, true) {
    /**
     * The list applies to the section (its own switch or Everything)
     */
    fun isHideEnabled(list: Int, section: Int): Boolean =
        isEverythingEnabled(list) || isSectionChecked(list, section)

    /**
     * The section's own switch, regardless of Everything. On by default, except in Search (see the class)
     */
    fun isSectionChecked(list: Int, section: Int): Boolean =
        getBoolean(getIndex(list, section), section != SECTION_SEARCH)

    fun setHideEnabled(list: Int, section: Int, enable: Boolean) {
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
     * Where listed videos get a label: [MARK_MODE_OFF], [MARK_MODE_MARK_ONLY_SECTIONS] or [MARK_MODE_ALL]
     */
    fun getMarkMode(list: Int): Int = getInt(MARK_MODE_INDEX + list, MARK_MODE_ALL)

    fun setMarkMode(list: Int, mode: Int) {
        setInt(MARK_MODE_INDEX + list, mode)
    }

    /**
     * Who a reported channel is credited to: [REPORT_AS_ANONYMOUS] or [REPORT_AS_ACCOUNT_NAME]
     */
    fun getReportAs(): Int = getInt(REPORT_AS_INDEX, REPORT_AS_ANONYMOUS)

    fun setReportAs(reportAs: Int) {
        setInt(REPORT_AS_INDEX, reportAs)
    }

    /**
     * A channel AiSList took the report of is blocked too (see BlockedChannelData)
     */
    fun isBlockOnReportEnabled(): Boolean = getBoolean(BLOCK_ON_REPORT_INDEX)

    fun setBlockOnReportEnabled(enable: Boolean) {
        setBoolean(BLOCK_ON_REPORT_INDEX, enable)
    }

    /**
     * The button on the main screen that turns the hiding of both lists off and on (see QuickTogglePresenter)
     */
    fun isQuickToggleEnabled(): Boolean = getBoolean(QUICK_TOGGLE_INDEX)

    fun setQuickToggleEnabled(enable: Boolean) {
        setBoolean(QUICK_TOGGLE_INDEX, enable)
    }

    /**
     * The quick toggle is on: the listed videos are hidden, as the lists are set (while it's enabled).
     * Off, they're marked instead where they'd be hidden (see AiSListManager).
     */
    fun isQuickToggleHiding(): Boolean = !getBoolean(QUICK_TOGGLE_SHOWING_INDEX)

    fun setQuickToggleHiding(hide: Boolean) {
        setBoolean(QUICK_TOGGLE_SHOWING_INDEX, !hide)
    }

    /**
     * The quick toggle is enabled and off: nothing is hidden, the listed videos are marked instead
     */
    fun isHidingPaused(): Boolean = isQuickToggleEnabled() && !isQuickToggleHiding()

    /**
     * A list is set to hide its videos from a section, whether the quick toggle is on or not
     */
    fun isSetToHide(): Boolean = isSetToHide(LIST_BLOCKLIST) || isSetToHide(LIST_WARNLIST)

    private fun isSetToHide(list: Int): Boolean {
        if (getMarkMode(list) == MARK_MODE_ALL) {
            return false
        }

        if (isEverythingEnabled(list)) {
            return true
        }

        for (section in 0 until SECTION_COUNT) {
            if (!isMarkOnly(section) && isSectionChecked(list, section)) {
                return true
            }
        }

        return false
    }

    /**
     * ARGB color of the "AI" marker for the list or [MARK_COLOR_OFF]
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

        // Mark only: a video is never hidden from these (see isMarkOnly)
        const val SECTION_CHANNELS = 4
        const val SECTION_HISTORY = 5
        const val SECTION_PLAYLISTS = 6
        const val SECTION_WATCH_LATER = 7
        const val SECTION_CHANNEL_GROUPS = 8 // the sidebar sections of the subscription groups
        const val SECTION_COUNT = 9

        // Storage layout. Don't change: the values are saved by index.
        private const val FIRST_SECTION_COUNT = 5 // sections 0-4 of both lists
        private const val MORE_SECTION_COUNT = 3 // sections 5-7 of both lists
        private const val MARK_INDEX = 2 * FIRST_SECTION_COUNT // the blocklist (was one switch for both lists)
        private const val MARK_COLOR_INDEX = MARK_INDEX + 1
        private const val MORE_SECTIONS_INDEX = MARK_COLOR_INDEX + 1 // sections 5-7 of both lists
        private const val EVERYTHING_INDEX = MORE_SECTIONS_INDEX + 2 * MORE_SECTION_COUNT // one per list
        private const val WARNLIST_MARK_COLOR_INDEX = EVERYTHING_INDEX + 2 // the blocklist uses MARK_COLOR_INDEX
        private const val WARNLIST_MARK_INDEX = WARNLIST_MARK_COLOR_INDEX + 1 // the blocklist uses MARK_INDEX
        private const val MARK_MODE_INDEX = WARNLIST_MARK_INDEX + 1 // one per list, replaces the mark switches
        private const val REPORT_AS_INDEX = MARK_MODE_INDEX + 2
        private const val BLOCK_ON_REPORT_INDEX = REPORT_AS_INDEX + 1
        private const val QUICK_TOGGLE_INDEX = BLOCK_ON_REPORT_INDEX + 1 // one for both lists
        private const val QUICK_TOGGLE_SHOWING_INDEX = QUICK_TOGGLE_INDEX + 1 // saved the other way round: a value never set comes back as false
        private const val CHANNEL_GROUPS_INDEX = QUICK_TOGGLE_SHOWING_INDEX + 1 // section 8 of both lists
        const val MARK_MODE_OFF = 0 // hide, mark only sections are left alone
        const val MARK_MODE_MARK_ONLY_SECTIONS = 1 // hide, mark in the mark only sections
        const val MARK_MODE_ALL = 2 // mark everywhere, never hide
        const val REPORT_AS_ANONYMOUS = 0
        const val REPORT_AS_ACCOUNT_NAME = 1 // the name of the selected YouTube account
        const val MARK_COLOR_OFF = 0 // the marker uses the card text color
        @JvmField
        val MARK_COLOR_RED = 0xFFFF0000.toInt()
        @JvmField
        val MARK_COLOR_ORANGE = 0xFFFF9800.toInt()
        @JvmField
        val MARK_COLOR_YELLOW = 0xFFFFEB3B.toInt()
        @JvmField
        val MARK_COLOR_GREEN = 0xFF4CAF50.toInt()
        @JvmField
        val MARK_COLOR_BLUE = 0xFF2196F3.toInt()
        @JvmField
        val MARK_COLOR_PURPLE = 0xFF9C27B0.toInt()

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

        private var instance: AiSListFilterData? = null

        @JvmStatic
        fun instance(context: Context?): AiSListFilterData =
            instance ?: AiSListFilterData(checkNotNull(context)).also { instance = it }

        /**
         * The shade of a saved marker color that reads well on the card
         * @param selected the card is selected (light background)
         */
        @JvmStatic
        fun getMarkShade(color: Int, selected: Boolean): Int {
            for (shades in MARK_SHADES) {
                if (shades[0] == color) {
                    return if (selected) shades[2] else shades[1]
                }
            }

            return color
        }

        private fun getMarkColorIndex(list: Int): Int =
            if (list == LIST_WARNLIST) WARNLIST_MARK_COLOR_INDEX else MARK_COLOR_INDEX

        /**
         * Listed videos in these sections are only marked (in the mark mode), never hidden
         */
        @JvmStatic
        fun isMarkOnly(section: Int): Boolean = section == SECTION_CHANNELS || section >= FIRST_SECTION_COUNT

        private fun getIndex(list: Int, section: Int): Int {
            if (section < FIRST_SECTION_COUNT) {
                return list * FIRST_SECTION_COUNT + section
            }

            if (section == SECTION_CHANNEL_GROUPS) {
                return CHANNEL_GROUPS_INDEX + list
            }

            return MORE_SECTIONS_INDEX + list * MORE_SECTION_COUNT + section - FIRST_SECTION_COUNT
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
