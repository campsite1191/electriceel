package com.campsite1191.cove.smartyoutubetv2.common.prefs

import android.content.Context
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaGroup
import com.campsite1191.cove.sharedutils.helpers.Helpers
import com.campsite1191.cove.smartyoutubetv2.common.misc.OldVideoFilter
import com.campsite1191.cove.smartyoutubetv2.common.prefs.common.DataSaverBase

/**
 * A filter that shows, marks or hides its videos, each section as picked for it (e.g. CollaborationsData, WatchLaterData).<br></br>
 * The label of a marked video has the colors of the AiSList marker (see AiSListFilterData.getMarkShade).<br></br>
 * Each subclass is saved apart, under its own name (the class name, unless it gives one). Each account has its own values.
 */
abstract class SectionFilterData protected constructor(context: Context, dataKey: String?) :
    // Saved right away: a save still pending when the account changes is dropped
    DataSaverBase(context, true, true, dataKey) {
    protected constructor(context: Context) : this(context, null)

    /**
     * One of MODE_*, as picked for the section: Show where the filter never applies (see isFilteredSection).
     * Until one is picked, the default of every section (see getDefaultMode). Nothing is hidden from History: Hide marks there.
     */
    fun getMode(sectionId: Int): Int {
        if (!isSection(sectionId) || (markedOrHiddenBits and (1 shl sectionId)) == 0) {
            return MODE_SHOW
        }

        return if ((hideBits and (1 shl sectionId)) != 0 && sectionId != MediaGroup.TYPE_HISTORY) MODE_HIDE else MODE_MARK
    }

    /**
     * Picked for the section, the others keep theirs. Ignored for a section the filter never applies to (see isFilteredSection).
     */
    fun setMode(sectionId: Int, mode: Int) {
        if (!isSection(sectionId) || !isMode(mode)) {
            return
        }

        val bit = 1 shl sectionId
        val markedOrHidden = markedOrHiddenBits
        val hide = hideBits

        saveModes(
            if (mode == MODE_SHOW) markedOrHidden and bit.inv() else markedOrHidden or bit,
            if (mode == MODE_HIDE) hide or bit else hide and bit.inv()
        )
    }

    /**
     * The strongest mode of the sections (MODE_* are in that order): Hide when the filter hides in one of them, else Mark when it
     * marks in one, else Show
     */
    fun getMode(): Int {
        val markedOrHidden = markedOrHiddenBits and sectionBits

        if (markedOrHidden == 0) {
            return MODE_SHOW
        }

        return if ((markedOrHidden and hideBits and (1 shl MediaGroup.TYPE_HISTORY).inv()) != 0) MODE_HIDE else MODE_MARK
    }

    /**
     * Every section has the mode now, the ones added later too (e.g. Show: the filter is off)
     */
    fun setMode(mode: Int) {
        if (!isMode(mode)) {
            return
        }

        saveModes(if (mode == MODE_SHOW) 0 else ALL_SECTIONS, if (mode == MODE_HIDE) ALL_SECTIONS else 0)
    }

    /**
     * A mode was saved: picked in the settings, or set by the app (e.g. MembersData.onMembershipsRead). Not before: it's the default.
     */
    protected fun isModePicked(): Boolean = isMode(getInt(MODE_INDEX, -1)) || isEachSectionSaved

    /**
     * The mode of every section until one is picked
     */
    protected open fun getDefaultMode(): Int = DEFAULT_MODE

    /**
     * A mode was picked, for a section or for all of them, and saved
     */
    protected open fun onModePicked() {
    }

    /**
     * Each section has its mode saved (see HIDE_SECTIONS_INDEX)
     */
    private val isEachSectionSaved: Boolean
        // A value never set is saved as "null" when a later one is set, and comes back as -1 (a real value has no bit 31)
        get() = getInt(HIDE_SECTIONS_INDEX, -1) != -1

    /**
     * The mode of every section, saved before each one had its own (see HIDE_SECTIONS_INDEX)
     */
    private val modeOfAll: Int
        get() {
            // A value never set is saved as "null" when a later one is set, and comes back as -1
            val mode = getInt(MODE_INDEX, getDefaultMode())

            return if (isMode(mode)) mode else getDefaultMode()
        }

    /**
     * A bit per section that isn't shown: marked or hidden
     */
    private val markedOrHiddenBits: Int
        get() {
            // A value never set is saved as "null" when a later one is set, and comes back as -1 (a real value has no bit 31)
            var sections = getInt(SECTIONS_INDEX, ALL_SECTIONS)
            sections = if (sections == -1) ALL_SECTIONS else sections

            return if (isEachSectionSaved || modeOfAll != MODE_SHOW) sections else 0
        }

    /**
     * A bit per hidden section, of the ones that aren't shown (see markedOrHiddenBits)
     */
    private val hideBits: Int
        get() {
            val hide = getInt(HIDE_SECTIONS_INDEX, -1)

            if (hide != -1) {
                return hide
            }

            return if (modeOfAll == MODE_HIDE) ALL_SECTIONS else 0
        }

    /**
     * Saved together: from now on, each section has its own mode
     */
    private fun saveModes(markedOrHidden: Int, hide: Int) {
        setInt(HIDE_SECTIONS_INDEX, hide)
        setInt(SECTIONS_INDEX, markedOrHidden)
        onModePicked()
    }

    /**
     * A bit per section the filter applies to
     */
    private val sectionBits: Int
        get() {
            var bits = 0

            for (sectionId in 0..MAX_SECTION_ID) {
                if (isFilteredSection(sectionId)) {
                    bits = bits or (1 shl sectionId)
                }
            }

            return bits
        }

    /**
     * The sections this filter can apply to, the ones its settings list: the supported ones, unless it never applies there
     */
    open fun isFilteredSection(sectionId: Int): Boolean = isSupportedSection(sectionId)

    private fun isSection(sectionId: Int): Boolean =
        sectionId >= 0 && sectionId <= MAX_SECTION_ID && isFilteredSection(sectionId)

    /**
     * ARGB color of the label or [AiSListFilterData.MARK_COLOR_OFF] (the card text color).
     * The card text color by default, unless the filter has another default (see getDefaultMarkColor).
     */
    fun getMarkColor(): Int {
        // A value never set is saved as "null" when a later one is set, and comes back as -1 (not a color of the menu)
        val color = getInt(MARK_COLOR_INDEX, getDefaultMarkColor())

        return if (color == -1) getDefaultMarkColor() else color
    }

    /**
     * The label color until one is picked
     */
    protected open fun getDefaultMarkColor(): Int = AiSListFilterData.MARK_COLOR_OFF

    fun setMarkColor(color: Int) {
        setInt(MARK_COLOR_INDEX, color)
    }

    /**
     * The button on the main screen that turns the hiding off and on (see QuickTogglePresenter)
     */
    fun isQuickToggleEnabled(): Boolean = getBoolean(QUICK_TOGGLE_INDEX)

    fun setQuickToggleEnabled(enable: Boolean) {
        setBoolean(QUICK_TOGGLE_INDEX, enable)
    }

    /**
     * The quick toggle is on: the videos are hidden, as the filter is set (while it's enabled). Off, they're marked instead.
     */
    fun isQuickToggleHiding(): Boolean = !getBoolean(QUICK_TOGGLE_SHOWING_INDEX)

    fun setQuickToggleHiding(hide: Boolean) {
        setBoolean(QUICK_TOGGLE_SHOWING_INDEX, !hide)
    }

    /**
     * The quick toggle is enabled and off: nothing is hidden, the videos are marked instead
     */
    fun isHidingPaused(): Boolean = isQuickToggleEnabled() && !isQuickToggleHiding()

    /**
     * The filter's videos in the section are found now, to be marked or hidden
     */
    fun isEnabled(sectionId: Int): Boolean = getMode(sectionId) != MODE_SHOW

    /**
     * The filter is set to hide its videos in the section, whether its quick toggle is on or not.
     * Nothing is hidden from History: the videos are marked there instead.
     */
    fun isSetToHide(sectionId: Int): Boolean = getMode(sectionId) == MODE_HIDE

    /**
     * The videos are hidden from the section. They're marked instead while the quick toggle is off.
     */
    fun isHidingEnabled(sectionId: Int): Boolean = isSetToHide(sectionId) && !isHidingPaused()

    fun isMarkingEnabled(sectionId: Int): Boolean = isEnabled(sectionId) && !isHidingEnabled(sectionId)

    companion object {
        // In the order of strength (see getMode())
        const val MODE_SHOW = 0
        const val MODE_MARK = 1
        const val MODE_HIDE = 2

        /**
         * The sections of the subscription groups, all of them: their ids are hashes (see BrowseSection.isChannelGroup).
         * Not a section id (MediaGroup.TYPE_*), they're below it. Saved as a bit, as they are: don't change it.
         */
        const val SECTION_CHANNEL_GROUPS = 29
        private const val DEFAULT_MODE = MODE_MARK

        // Storage layout. Don't change: the values are saved by index.
        private const val MODE_INDEX = 0 // the mode of every section, saved before each one had its own (see HIDE_SECTIONS_INDEX)
        private const val SECTIONS_INDEX = 1 // a bit per section, by the section id (MediaGroup.TYPE_*): marked or hidden, not shown
        private const val MARK_COLOR_INDEX = 2
        private const val QUICK_TOGGLE_INDEX = 3
        private const val QUICK_TOGGLE_SHOWING_INDEX = 4 // saved the other way round: a value never set comes back as false

        /**
         * The first index a subclass saves values of its own at, up to OWN_VALUES_COUNT of them (e.g. MembersData)
         */
        const val OWN_VALUES_INDEX = 5
        private const val OWN_VALUES_COUNT = 5

        /**
         * A bit per section of SECTIONS_INDEX, the hidden ones: each section has its own mode. Until it's saved, the sections of
         * SECTIONS_INDEX have the mode of MODE_INDEX (none of them for Show).
         */
        private const val HIDE_SECTIONS_INDEX = OWN_VALUES_INDEX + OWN_VALUES_COUNT
        private const val MAX_SECTION_ID = 30 // the bits of an int. Pinned items use hash ids: only the groups are filtered (SECTION_CHANNEL_GROUPS).
        private const val ALL_SECTIONS = Int.MAX_VALUE // every section (bits 0-30), the ones added later too

        private fun isMode(mode: Int): Boolean = mode == MODE_SHOW || mode == MODE_MARK || mode == MODE_HIDE

        /**
         * The sections a filter can apply to: the ones old videos are hidden from, and History, where its videos are only marked
         * (see isHidingEnabled)
         */
        @JvmStatic
        fun isSupportedSection(sectionId: Int): Boolean =
            sectionId == MediaGroup.TYPE_HISTORY || OldVideoFilter.isSupportedSection(sectionId)

        /**
         * The saved values of a filter set to hide its videos in the one section, unless its mode was picked already
         *
         * @return the new values or null when the mode was picked
         */
        @JvmStatic
        fun setToHideIn(data: String?, sectionId: Int): String? {
            val split = Helpers.splitData(data)

            if (isMode(Helpers.parseInt(split, MODE_INDEX, -1)) || Helpers.parseInt(split, HIDE_SECTIONS_INDEX, -1) != -1) {
                return null
            }

            val values: ArrayList<String?> = if (split != null) ArrayList(split.toList()) else ArrayList()

            while (values.size <= SECTIONS_INDEX) {
                values.add(null)
            }

            values[MODE_INDEX] = MODE_HIDE.toString()
            values[SECTIONS_INDEX] = (1 shl sectionId).toString()

            return Helpers.mergeData(*values.toTypedArray())
        }
    }
}
