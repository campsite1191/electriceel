package com.campsite1191.cove.smartyoutubetv2.common.prefs

import android.content.Context
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaGroup
import com.campsite1191.cove.smartyoutubetv2.common.prefs.common.DataSaverBase

/**
 * The areas the channels of the subscription groups are hidden from, a channel of any group (see ChannelGroupFilter):
 * YouTube's rows of Home, the Subscriptions row added to Home (see HomeRowsData) and the sections of the feeds. None by default.<br></br>
 * The areas every subscribed channel is hidden from, apart (see isSupportedSubscribedArea). None by default.<br></br>
 * And whether the watched videos are hidden from the groups (see VideoGroup). Each account has its own values.
 */
class ChannelGroupFilterData private constructor(context: Context) :
    // Saved right away: a save still pending when the account changes is dropped
    DataSaverBase(context, true, true) {
    /**
     * The videos of the channels of the groups are left out of the area (see isSupportedArea)
     */
    fun isHidden(area: Int): Boolean = isSupportedArea(area) && (areas and (1 shl area)) != 0

    fun setHidden(area: Int, hide: Boolean) {
        if (!isSupportedArea(area)) {
            return
        }

        val areas = areas
        setInt(AREAS_INDEX, if (hide) areas or (1 shl area) else areas and (1 shl area).inv())
    }

    private val areas: Int get() = getAreas(AREAS_INDEX)

    private fun getAreas(index: Int): Int {
        // A value never set is saved as "null" when a later one is set, and comes back as -1 (a real value has no bit 31)
        val areas = getInt(index, DEFAULT_AREAS)

        return if (areas == -1) DEFAULT_AREAS else areas
    }

    /**
     * The videos of every subscribed channel are left out of the area (see isSupportedSubscribedArea)
     */
    fun isSubscribedHidden(area: Int): Boolean =
        isSupportedSubscribedArea(area) && (getAreas(SUBSCRIBED_AREAS_INDEX) and (1 shl area)) != 0

    fun setSubscribedHidden(area: Int, hide: Boolean) {
        if (!isSupportedSubscribedArea(area)) {
            return
        }

        val areas = getAreas(SUBSCRIBED_AREAS_INDEX)
        setInt(SUBSCRIBED_AREAS_INDEX, if (hide) areas or (1 shl area) else areas and (1 shl area).inv())
    }

    /**
     * The watched videos are left out of the subscription groups: their sections and their rows of Home. Off by default.
     */
    fun isWatchedHidden(): Boolean = getBoolean(HIDE_WATCHED_INDEX)

    fun setWatchedHidden(hide: Boolean) {
        setBoolean(HIDE_WATCHED_INDEX, hide)
    }

    companion object {
        /**
         * The Subscriptions row added to Home (see HomeRowsData.Row.TYPE_SUBSCRIPTIONS). Not a section: the section ids
         * (MediaGroup.TYPE_*) are below it. Saved as a bit, as they are: don't change it.
         */
        const val AREA_HOME_SUBSCRIPTIONS_ROW = 30

        // Storage layout. Don't change: the values are saved by index.
        private const val AREAS_INDEX = 0 // a bit per area, by the section id or AREA_HOME_SUBSCRIPTIONS_ROW
        private const val HIDE_WATCHED_INDEX = 1
        private const val SUBSCRIBED_AREAS_INDEX = 2 // a bit per area of the subscribed channels, by the section id
        private const val DEFAULT_AREAS = 0

        private var instance: ChannelGroupFilterData? = null

        @JvmStatic
        fun instance(context: Context?): ChannelGroupFilterData =
            instance ?: ChannelGroupFilterData(checkNotNull(context)).also { instance = it }

        /**
         * Home is YouTube's rows: the rows added to it are left alone, but for the Subscriptions row (see AREA_HOME_SUBSCRIPTIONS_ROW).
         * Then the sections of the feeds. Not History, Watch later, Playlists or My videos: the lists the user keeps.
         * Not Channels: its cards are channels. Pinned items use hash ids, they're never filtered.
         */
        @JvmStatic
        fun isSupportedArea(area: Int): Boolean = when (area) {
            MediaGroup.TYPE_HOME,
            AREA_HOME_SUBSCRIPTIONS_ROW,
            MediaGroup.TYPE_SHORTS,
            MediaGroup.TYPE_KIDS_HOME,
            MediaGroup.TYPE_SPORTS,
            MediaGroup.TYPE_LIVE,
            MediaGroup.TYPE_GAMING,
            MediaGroup.TYPE_NEWS,
            MediaGroup.TYPE_MUSIC,
            MediaGroup.TYPE_SUBSCRIPTIONS -> true
            else -> false
        }

        /**
         * The areas of the channels in the subscription groups (see isSupportedArea) but Subscriptions and the Subscriptions row added
         * to Home: they'd be left with nothing. In Home, the rows YouTube recommends alone (see VideoGroup).
         */
        @JvmStatic
        fun isSupportedSubscribedArea(area: Int): Boolean =
            isSupportedArea(area) && area != MediaGroup.TYPE_SUBSCRIPTIONS && area != AREA_HOME_SUBSCRIPTIONS_ROW

        /**
         * The next instance reads the saved values again
         */
        @JvmStatic
        fun resetInstanceForTesting() {
            instance = null
        }
    }
}
