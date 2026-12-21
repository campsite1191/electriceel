package com.campsite1191.cove.smartyoutubetv2.common.prefs

import android.content.Context
import androidx.annotation.VisibleForTesting
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaGroup
import com.campsite1191.cove.sharedutils.helpers.Helpers
import java.util.LinkedHashSet

/**
 * Hides or marks the videos only the channel's members watch, now ("Members only") or before everyone else ("Members first"), found by
 * the style of their badge, which isn't translated (see MediaItem.getMembersLabel). Hidden by default: a video the account can't watch
 * shows the reason on a black screen.<br></br>
 * Shown once the account is found to be a member of a channel, any channel (see onMembershipsRead).<br></br>
 * Unlike the other filters, it also applies where no section is (a playlist page) and in all of the player's suggestions: a hidden
 * one is never played, not even next (see isHidingEverywhere).
 */
class MembersData private constructor(context: Context) : SectionFilterData(context) {
    // The channels the account was found to be a member of, ever (see onMembershipsRead)
    private val membershipsIndex = SectionFilterData.OWN_VALUES_INDEX

    // They were read once at least: none known is then none, not unknown
    private val membershipsReadIndex = SectionFilterData.OWN_VALUES_INDEX + 1

    override fun getDefaultMode(): Int = SectionFilterData.MODE_HIDE

    /**
     * Green, as YouTube's members' badge
     */
    override fun getDefaultMarkColor(): Int = AiSListFilterData.MARK_COLOR_GREEN

    /**
     * Not the player's suggestions, which go with autoplay rather than with a section picked (see isHidingEnabledIn)
     */
    override fun isFilteredSection(sectionId: Int): Boolean =
        sectionId != MediaGroup.TYPE_SUGGESTIONS && super.isFilteredSection(sectionId)

    /**
     * Hidden from the group: in a section, as its setting says; where no section is (-1, e.g. a playlist page) and in the player's
     * suggestions, whenever a section is set to hide them and the quick toggle isn't off
     *
     * @param sectionId the section of the group (see VideoGroup.getFilterSectionId), -1 for none
     */
    fun isHidingEnabledIn(sectionId: Int): Boolean =
        if (isEverywhereSection(sectionId)) isHidingEverywhere() else isHidingEnabled(sectionId)

    /**
     * Marked in the group, when it's not hidden (see isHidingEnabledIn)
     */
    fun isMarkingEnabledIn(sectionId: Int): Boolean =
        if (isEverywhereSection(sectionId)) {
            getMode() != SectionFilterData.MODE_SHOW && !isHidingEverywhere()
        } else {
            isMarkingEnabled(sectionId)
        }

    /**
     * Hidden in a section: one isn't played next, by autoplay (see SuggestionsController.getNext), or after it's found out to be one
     * (its formats, its metadata)
     */
    fun isHidingEverywhere(): Boolean = getMode() == SectionFilterData.MODE_HIDE && !isHidingPaused()

    /**
     * The channels the account is a member of were read (see MembershipManager), while a section hides them: any membership shows them
     * all, and sets every section to Show. Unless a mode was picked: then only a membership not known before does (e.g. a channel joined
     * since), so Hide picked again stays. Hide picked before they were ever read stays too: the ones it's a member of then are known from
     * now on.
     *
     * @return every section is Show now
     */
    fun onMembershipsRead(channelIds: Collection<String>): Boolean {
        val known = getMemberships()
        val isRead = getBoolean(membershipsReadIndex)
        val all = LinkedHashSet(known)
        all.addAll(channelIds)
        val isNew = all.size > known.size
        val isShown = isNew && getMode() == SectionFilterData.MODE_HIDE && (!isModePicked() || isRead)

        if (isNew) {
            setString(membershipsIndex, Helpers.mergeList(all))
        }

        if (!isRead) {
            setBoolean(membershipsReadIndex, true)
        }

        if (isShown) {
            setMode(SectionFilterData.MODE_SHOW)
        }

        return isShown
    }

    /**
     * The channels the account was found to be a member of, ever (see onMembershipsRead)
     */
    fun getMemberships(): Set<String> {
        val memberships = getString(membershipsIndex, null)

        if (memberships.isNullOrEmpty()) {
            return emptySet()
        }

        val split = Helpers.splitArray(memberships) ?: return emptySet()

        return LinkedHashSet(split.asList())
    }

    companion object {
        private var instance: MembersData? = null

        private fun isEverywhereSection(sectionId: Int): Boolean =
            sectionId == -1 || sectionId == MediaGroup.TYPE_SUGGESTIONS

        @JvmStatic
        fun instance(context: Context?): MembersData =
            instance ?: MembersData(checkNotNull(context)).also { instance = it }

        /**
         * The next instance reads the saved values again
         */
        @JvmStatic
        fun resetInstanceForTesting() {
            instance = null
        }

        /**
         * Forgets the saved values: the next instance has the defaults, no mode picked
         */
        @JvmStatic
        @VisibleForTesting
        fun clearForTesting(context: Context) {
            AppPrefs.instance(context).setProfileData(MembersData::class.java.simpleName, "")
            instance = null
        }
    }
}
