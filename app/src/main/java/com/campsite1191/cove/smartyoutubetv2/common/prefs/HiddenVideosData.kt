package com.campsite1191.cove.smartyoutubetv2.common.prefs

import android.annotation.SuppressLint
import android.content.Context
import androidx.annotation.Nullable
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaGroup
import com.campsite1191.cove.sharedutils.helpers.Helpers
import com.campsite1191.cove.smartyoutubetv2.common.app.models.data.Video
import com.campsite1191.cove.smartyoutubetv2.common.prefs.AppPrefs.ProfileChangeListener
import java.util.Collections
import java.util.LinkedHashMap

/**
 * The videos hidden with the Hide (local) of the context menu: kept on the device, not on the account of YouTube. Hidden from every
 * section (see isSupportedSection), shown again from the Unhide section. Never from the playlists or the channel pages: the user's
 * own lists keep them, and a channel page shows all of the channel's videos (see VideoGroup.getHiddenVideosSection).<br></br>
 * Each is kept with the section it was hidden in (see VideoGroup.getHiddenVideosSection), its row of the Unhide section: a sidebar
 * section, all the subscription groups as one (SectionFilterData.SECTION_CHANNEL_GROUPS), search or the player's suggestions. The
 * row of the channel pages (MediaGroup.TYPE_CHANNEL) has only the ones hidden from a channel page before it kept them (#178).<br></br>
 * Each account has its own. Not settings: copying the settings of another account leaves them alone (see AppPrefs.copyProfileData).
 */
class HiddenVideosData private constructor(context: Context) : ProfileChangeListener {
    private val prefs: AppPrefs = AppPrefs.instance(context)

    // Read for each video of the rows, off the main thread too. Replaced, never changed.
    @Volatile
    private var snapshot: Snapshot = Snapshot(emptyList())

    /**
     * A section and its hidden videos, the newest hidden first
     */
    class Section(@JvmField val sectionId: Int, @JvmField val title: String?, sectionVideos: List<Video>) {
        @JvmField
        val videos: List<Video> = Collections.unmodifiableList(sectionVideos)
    }

    private class Entry(val sectionId: Int, val title: String?, val video: Video)

    /**
     * The entries, the oldest first, one a video, and the ids of their videos
     */
    private class Snapshot(entries: List<Entry>) {
        val entries: List<Entry> = Collections.unmodifiableList(entries)
        val videoIds: MutableSet<String> = HashSet()

        init {
            for (entry in entries) {
                entry.video.videoId?.let { videoIds.add(it) }
            }
        }
    }

    init {
        prefs.addListener(this)
        restoreState()
    }

    /**
     * A video can be hidden from it, and the hidden ones are left out of it. Not the Unhide section, the local lists (e.g. the
     * playback queue), the playlists (Playlists, Watch later; a pinned one or a playlist page has no section, see
     * VideoGroup.getHiddenVideosSection), a channel page (no section either) or a place that's no section.
     */
    fun isHidden(sectionId: Int, videoId: String?): Boolean =
        videoId != null && isSupportedSection(sectionId) && snapshot.videoIds.contains(videoId)

    /**
     * A card of its own is kept, as the video was shown: the Unhide section shows it as it was, in the row of the section.
     * Hidden again, it's the newest, in the row of the section it's hidden from now. Past [.MAX_VIDEOS], the ones hidden first
     * are shown again.
     * @param title the section's, kept for a section without a title of its own (e.g. a pinned channel), or null
     */
    fun hide(sectionId: Int, @Nullable title: String?, video: Video?) {
        if (video == null) {
            return
        }

        val videoId = video.videoId ?: return

        if (!isSupportedSection(sectionId)) {
            return
        }

        val entries = ArrayList(snapshot.entries)
        removeEntry(entries, videoId)
        entries.add(Entry(sectionId, title, createCard(video)))

        while (entries.size > MAX_VIDEOS) {
            entries.removeAt(0)
        }

        update(entries)
    }

    /**
     * Shown again in every section
     */
    fun unhide(videoId: String?) {
        if (videoId == null || !snapshot.videoIds.contains(videoId)) {
            return
        }

        val entries = ArrayList(snapshot.entries)
        removeEntry(entries, videoId)
        update(entries)
    }

    val isEmpty: Boolean get() = snapshot.entries.isEmpty()

    /**
     * The videos hidden from a pinned section whose id changed go with it (see SidebarService.normalizeGroupIds)
     * @param sectionIds the old id to the new one
     */
    fun moveSections(sectionIds: Map<Int, Int>) {
        if (sectionIds.isEmpty()) {
            return
        }

        var isChanged = false
        val entries = ArrayList<Entry>()

        for (entry in snapshot.entries) {
            val newId = sectionIds[entry.sectionId]

            if (newId != null) {
                entries.add(Entry(newId, entry.title, entry.video))
                isChanged = true
            } else {
                entries.add(entry)
            }
        }

        if (isChanged) {
            update(entries)
        }
    }

    /**
     * Each section with hidden videos, in the order of the oldest one still hidden from each, the newest hidden first.
     * New cards each time: the rows own them.
     */
    fun getSections(): List<Section> {
        val videos = LinkedHashMap<Int, MutableList<Video>>()
        val titles = HashMap<Int, String?>()

        for (entry in snapshot.entries) {
            val sectionVideos = videos.getOrPut(entry.sectionId) { ArrayList() }

            sectionVideos.add(0, createCard(entry.video))
            titles[entry.sectionId] = entry.title // the newest: a pinned section may have been renamed
        }

        val result = ArrayList<Section>()

        for ((sectionId, sectionVideos) in videos) {
            result.add(Section(sectionId, titles[sectionId], sectionVideos))
        }

        return result
    }

    override fun onProfileChanged() {
        restoreState()
    }

    override fun onProfileDataSynced(keys: Set<String>) {
        if (keys.contains(HIDDEN_VIDEOS_DATA)) {
            restoreState()
        }
    }

    /**
     * Written right away: a write still pending when the account changes would go to the other account
     */
    private fun update(entries: List<Entry>) {
        snapshot = Snapshot(entries)

        val sectionIds = ArrayList<Int>()
        val titles = ArrayList<String?>()
        val cards = ArrayList<String>()

        for (entry in entries) {
            sectionIds.add(entry.sectionId)
            titles.add(entry.title)
            cards.add(entry.video.toString())
        }

        prefs.setProfileData(
            HIDDEN_VIDEOS_DATA,
            Helpers.mergeData(Helpers.mergeList(sectionIds), Helpers.mergeList(titles), Helpers.mergeList(cards))
        )
    }

    private fun restoreState() {
        val split = Helpers.splitData(prefs.getProfileData(HIDDEN_VIDEOS_DATA))
        val sectionIds = Helpers.parseStrList(split, 0)
        val titles = Helpers.parseArray(split, 1)
        val cards = Helpers.parseArray(split, 2)

        // By the video: saved before a video was hidden from every section, it may be there for more than one. The newest is kept.
        val entries = LinkedHashMap<String, Entry>()

        for (i in sectionIds.indices) {
            val video = if (cards != null && i < cards.size) Video.fromString(cards[i]) else null
            val videoId = video?.videoId

            if (video == null || videoId == null) {
                continue
            }

            val title = if (titles != null && i < titles.size) Helpers.parseStr(titles[i]) else null
            entries.remove(videoId) // the newest goes last
            entries[videoId] = Entry(Helpers.parseInt(sectionIds[i]), title, video)
        }

        snapshot = Snapshot(ArrayList(entries.values))
    }

    /**
     * What the card shows, nothing of the row it was in (e.g. its continuation key) or of the marks of Hide or mark content
     */
    private fun createCard(video: Video): Video {
        val card = Video()
        card.videoId = video.videoId
        card.title = video.getTitle()
        card.secondTitle = video.getSecondTitle()?.toString()
        card.channelId = video.channelId
        card.cardImageUrl = video.cardImageUrl
        card.badge = video.badge
        card.isLive = video.isLive
        card.itemType = video.itemType
        return card
    }

    companion object {
        const val HIDDEN_VIDEOS_DATA = "hidden_videos_data"

        // Past it, the ones hidden first are shown again: the feeds have long moved on from them
        const val MAX_VIDEOS = 500

        @SuppressLint("StaticFieldLeak")
        private var instance: HiddenVideosData? = null

        /**
         * Synchronized: first asked for by the rows being built in the background as well as by the menu
         */
        @JvmStatic
        @Synchronized
        fun instance(context: Context?): HiddenVideosData =
            instance ?: HiddenVideosData(checkNotNull(context).applicationContext).also { instance = it }

        @JvmStatic
        fun isSupportedSection(sectionId: Int): Boolean = when (sectionId) {
            MediaGroup.TYPE_UNDEFINED,
            MediaGroup.TYPE_USER_PLAYLISTS,
            MediaGroup.TYPE_WATCH_LATER,
            MediaGroup.TYPE_HIDDEN_VIDEOS,
            MediaGroup.TYPE_SETTINGS,
            MediaGroup.TYPE_PLAYBACK_QUEUE,
            MediaGroup.TYPE_BLOCKED_CHANNELS,
            MediaGroup.TYPE_BLOCKED_AI_CHANNELS -> false

            else -> true
        }

        /**
         * In the order of the rows of the Unhide section: the sidebar's sections in their default order, then the subscription groups,
         * the pinned sections (e.g. a channel), search, the channel pages (hidden there before #178) and the player's suggestions
         * @param sidebarOrder the ids of the sidebar's sections in their default order (see SidebarService.getDefaultSections)
         */
        @JvmStatic
        fun sortForRows(sections: List<Section>, sidebarOrder: Collection<Int>): List<Section> {
            val order = ArrayList(sidebarOrder)
            val result = ArrayList(sections)

            // Stable: the pinned ones stay in their order (see getSections)
            result.sortWith(Comparator { section1, section2 ->
                getRowRank(section1.sectionId, order).compareTo(getRowRank(section2.sectionId, order))
            })

            return result
        }

        private fun getRowRank(sectionId: Int, sidebarOrder: List<Int>): Int {
            val index = sidebarOrder.indexOf(sectionId)

            if (index != -1) {
                return index
            }

            val size = sidebarOrder.size

            return when (sectionId) {
                SectionFilterData.SECTION_CHANNEL_GROUPS -> size
                MediaGroup.TYPE_SEARCH -> size + 2
                MediaGroup.TYPE_CHANNEL -> size + 3
                MediaGroup.TYPE_SUGGESTIONS -> size + 4
                else -> size + 1 // pinned
            }
        }

        private fun removeEntry(entries: MutableList<Entry>, videoId: String) {
            for (i in entries.indices.reversed()) {
                if (videoId == entries[i].video.videoId) {
                    entries.removeAt(i)
                }
            }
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
