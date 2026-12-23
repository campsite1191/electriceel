package com.campsite1191.cove.browse.adapter

import androidx.annotation.Nullable
import com.campsite1191.cove.model.Video
import com.campsite1191.cove.model.VideoGroup
import com.campsite1191.cove.util.helpers.Helpers
import java.util.Collections
import java.util.IdentityHashMap
import java.util.WeakHashMap
import java.util.concurrent.CopyOnWriteArrayList

/**
 * The cards of one or more video groups: an app-owned observable list, no Leanback adapter in between.
 * The Compose browse views read it as a data model and listen to its changes (see [Observer]). The
 * classic Leanback path wraps it in a [LeanbackVideoGroupAdapter].
 */
open class VideoGroupObjectAdapter(videoGroup: VideoGroup? = null) {
    /**
     * The changes of the list, as Leanback's ObjectAdapter.DataObserver reports them: in the order they happen.
     */
    interface Observer {
        fun onChanged() {}
        fun onItemRangeChanged(positionStart: Int, itemCount: Int) {}
        fun onItemRangeInserted(positionStart: Int, itemCount: Int) {}
        fun onItemRangeRemoved(positionStart: Int, itemCount: Int) {}
    }

    private val observers = CopyOnWriteArrayList<Observer>()
    private val videoItems = ArrayList<Video>()

    // CopyOnWriteArrayList to fix Fatal Exception: java.lang.ArrayIndexOutOfBoundsException: length=10; index=-1
    private val videoGroups = CopyOnWriteArrayList<VideoGroup>() // keep groups from being garbage collected

    /**
     * The cards taken out here for good (e.g. removed from a playlist): the next page of their group doesn't bring them back, whether
     * the group still has them or YouTube gives them again (see getNotShown, isRemoved). A few, as many as the user removed.
     * Not the ones a filter hides (e.g. Not interested): they show again when the filters change (see refilterAll).
     */
    private val removedItems = ArrayList<Video>()
    private var onFiltered: Runnable? = null

    init {
        synchronized(adapterRegistry) { adapterRegistry.add(this) }

        if (videoGroup != null) {
            add(videoGroup)
        }
    }

    open fun size(): Int {
        return videoItems.size
    }

    open operator fun get(index: Int): Any? {
        if (index < 0 || index >= videoItems.size) {
            return null
        }

        return videoItems[index]
    }

    fun registerObserver(observer: Observer) {
        observers.addIfAbsent(observer)
    }

    fun unregisterObserver(observer: Observer) {
        observers.remove(observer)
    }

    protected fun notifyChanged() {
        for (observer in observers) {
            observer.onChanged()
        }
    }

    protected fun notifyItemRangeChanged(positionStart: Int, itemCount: Int) {
        for (observer in observers) {
            observer.onItemRangeChanged(positionStart, itemCount)
        }
    }

    protected fun notifyItemRangeInserted(positionStart: Int, itemCount: Int) {
        for (observer in observers) {
            observer.onItemRangeInserted(positionStart, itemCount)
        }
    }

    protected fun notifyItemRangeRemoved(positionStart: Int, itemCount: Int) {
        for (observer in observers) {
            observer.onItemRangeRemoved(positionStart, itemCount)
        }
    }

    val all: List<Video>
        get() = videoItems

    val allGroups: List<VideoGroup>
        get() = videoGroups

    fun add(group: VideoGroup?) {
        if (group == null || group.videos == null) {
            return
        }

        if (group.action == VideoGroup.ACTION_PREPEND) {
            prepend(group) // add at the begin of the existing group
        } else {
            append(group) // add at the end of the the existing group
        }

        notifyOtherAdapters(group, TYPE_ADD)
    }

    fun add(videos: List<Video>?) {
        if (videos == null || videos.isEmpty()) {
            return
        }

        add(VideoGroup.from(videos))
    }

    private fun prepend(group: VideoGroup) {
        val begin = videoItems.size

        if (videoGroups.contains(group)) {
            videoItems.addAll(0, getNotShown(group))
        } else {
            videoItems.addAll(0, group.videos)
            videoGroups.add(0, group)
        }

        // Fix double item blinking by specifying exact range
        notifyItemRangeInserted(0, videoItems.size - begin)
    }

    private fun append(group: VideoGroup) {
        val begin = videoItems.size

        if (videoGroups.contains(group)) {
            videoItems.addAll(getNotShown(group))
        } else {
            videoItems.addAll(group.videos)
            videoGroups.add(group)
        }

        // Fix double item blinking by specifying exact range
        notifyItemRangeInserted(begin, videoItems.size - begin)
    }

    /**
     * The videos of a group shown here that aren't shown yet: the ones its next page added. Not by position (the group's videos from
     * the number of cards on): a card taken out here but not from its group (e.g. by a copy of its video, whose group is another, see
     * Video#copy) moved the position back, and the group's last videos were added again, the removed one too.
     */
    private fun getNotShown(group: VideoGroup): List<Video> {
        // By reference, as the cards are (see indexOf): two cards may be of the same video
        val shown: MutableSet<Video> = Collections.newSetFromMap(IdentityHashMap<Video, Boolean>())
        shown.addAll(videoItems)

        val result = ArrayList<Video>()

        for (video in group.videos) {
            if (!shown.contains(video) && !isRemoved(video)) {
                result.add(video)
            }
        }

        return result
    }

    /**
     * By Video#equals (the video given again is another object), and by the playlist too: a playlist card equals its first video
     */
    private fun isRemoved(video: Video): Boolean {
        for (removed in removedItems) {
            if (removed == video && Helpers.equals(removed.playlistId, video.playlistId)) {
                return true
            }
        }

        return false
    }

    /**
     * Compare by reference. Because there may be multiple same videos.
     */
    open fun indexOf(item: Video?): Int {
        // Compare by reference. Because there may be multiple same videos.
        var index = -1

        for (video in videoItems) {
            index++
            if (video === item) {
                return index
            }
        }

        return -1
    }

    /**
     * Regular compare. Use with caution!<br></br>
     * UI may consists of multiple rows with same video or even multiple videos in the same row.
     */
    open fun indexOfAlt(item: Video?): Int {
        var index = -1

        for (video in videoItems) {
            index++
            if (video == item) {
                return index
            }
        }

        return -1
    }

    /**
     * Clear takes some time. Do not call it immediately before the add or you'll get an exception!
     * IndexOutOfBoundsException: Invalid item position... GridLayoutManager.getViewForPosition
     */
    open fun clear() {
        val itemCount = videoItems.size
        videoItems.clear()
        videoGroups.clear()
        removedItems.clear()
        if (itemCount != 0) {
            // NOTE: Crashes RecycleView IndexOutOfBoundsException when doing add immediately after clear
            notifyItemRangeRemoved(0, itemCount)
        }
    }

    /**
     * Takes the cards out for good (e.g. removed from a playlist), every one of the video. Not one a filter hides now (e.g. Not
     * interested, a blocked channel): it goes with the filters, and shows again when they change (see refilterAll).
     * By position, not by indexOf: the first card of the video may be one a filter hides.
     */
    fun remove(group: VideoGroup) {
        for (video in group.videos) {
            var isRemoved = false

            for (i in videoItems.size - 1 downTo 0) {
                val origin = videoItems[i]
                val originGroup = origin.getGroup()

                if (origin != video || (originGroup != null && originGroup.isHiddenNow(origin))) {
                    continue
                }

                videoItems.removeAt(i)
                notifyItemRangeRemoved(i, 1)
                isRemoved = true
            }

            if (isRemoved) {
                removedItems.add(video)
                removeFromGroup(video)
            }
        }

        notifyOtherAdapters(group, TYPE_REMOVE)
    }

    /**
     * Takes out the cards their groups hide now, adds the ones they show again in their place, and redraws the ones whose marks changed
     * @param shown the cards each group shows now, of the groups a filter looks at
     * @param marksChanged the cards of each group whose marks changed
     */
    private fun applyFilters(shown: Map<VideoGroup, Set<Video>>, marksChanged: Map<VideoGroup, Set<Video>>) {
        var isChanged = false

        for (i in videoItems.size - 1 downTo 0) {
            val video = videoItems[i]
            val group = video.getGroup()
            // Only where its group is shown: not a card lent to another list (e.g. the first cards of a short row moved to the row
            // before, see GridFragmentHelper.findRelatedAdapter), which its group no longer has
            val groupShown = if (group != null && videoGroups.contains(group)) shown[group] else null

            if (groupShown != null && !groupShown.contains(video)) {
                videoItems.removeAt(i)
                notifyItemRangeRemoved(i, 1)
                isChanged = true
            }
        }

        for (group in videoGroups) {
            if (shown.containsKey(group)) {
                isChanged = addShownAgain(group) or isChanged
            }
        }

        for (i in videoItems.indices) {
            val video = videoItems[i]
            val changed = video.getGroup()?.let { marksChanged[it] }

            if (changed != null && changed.contains(video)) {
                notifyItemRangeChanged(i, 1)
                isChanged = true
            }
        }

        if (isChanged) {
            onFiltered?.run()
        }
    }

    /**
     * The cards of the group shown again: each after the card of the group before it, or before the one after it, or where the group
     * starts
     * @return true when a card was added
     */
    private fun addShownAgain(group: VideoGroup): Boolean {
        val videos = group.videos
        var isAdded = false
        // The index of the card of the group before (by reference: two cards may be of the same video, see indexOf)
        var previous = -1

        for (i in videos.indices) {
            val video = videos[i]
            val index = indexOf(video)

            if (index != -1) {
                previous = index
                continue
            }

            if (isRemoved(video)) {
                continue
            }

            var position = if (previous != -1) previous + 1 else findNextShown(videos, i + 1)

            if (position == -1) {
                position = if (videoGroups.indexOf(group) == 0) 0 else videoItems.size
            }

            videoItems.add(position, video)
            notifyItemRangeInserted(position, 1)
            previous = position
            isAdded = true
        }

        return isAdded
    }

    /**
     * The index of the first of the cards from the index on that's shown here, or -1
     */
    private fun findNextShown(videos: List<Video>, from: Int): Int {
        for (i in from until videos.size) {
            val index = indexOf(videos[i])

            if (index != -1) {
                return index
            }
        }

        return -1
    }

    /**
     * No card of a video: its cards are hidden, or only cards without a video are left (see VideoGroup.showsNoVideo)
     */
    fun showsNoVideo(): Boolean {
        if (isEmpty()) {
            return true
        }

        for (group in videoGroups) {
            if (!group.showsNoVideo()) {
                return false
            }
        }

        return videoGroups.isNotEmpty()
    }

    /**
     * Its cards changed other than through an update of its screen (see refilterAll): the screen hides the row when it shows no video
     * (see showsNoVideo), or shows it again
     */
    fun setOnFiltered(onFiltered: Runnable?) {
        this.onFiltered = onFiltered
    }

    fun removeAuthor(group: VideoGroup) {
        val author = group.videos[0].displayAuthor() // assume same author
        val result = videoItems.filter { video -> Helpers.equals(author, video.author) }
        if (result.isNotEmpty()) {
            remove(VideoGroup.from(result))
        }
    }

    fun sync(group: VideoGroup) {
        for (video in group.videos) {
            // Search for multiple occurrences (e.g. History section)
            for (i in videoItems.indices) {
                val origin = videoItems[i]
                if (origin == video) {
                    origin.sync(video)
                    notifyItemRangeChanged(i, 1)
                }
            }
        }

        notifyOtherAdapters(group, TYPE_SYNC)
    }

    fun isEmpty(): Boolean {
        return size() == 0
    }

    private fun removeFromGroup(video: Video?) {
        video?.getGroup()?.remove(video)
    }

    private fun notifyOtherAdapters(group: VideoGroup, type: Int) {
        if (isNotifyingOtherAdapters) {
            return
        }

        isNotifyingOtherAdapters = true
        try {
            val adapters = synchronized(adapterRegistry) { adapterRegistry.toList() }

            for (adapter in adapters) {
                if (adapter === this || adapter.isEmpty()) {
                    continue
                }

                val groups = adapter.allGroups

                if (groups.isEmpty()) {
                    continue
                }

                val lastGroup = groups[groups.size - 1]

                if (lastGroup.id == group.id) {
                    when (type) {
                        TYPE_ADD -> adapter.add(group)
                        TYPE_REMOVE -> adapter.remove(group)
                        TYPE_SYNC -> adapter.sync(group)
                    }
                    break
                }
            }
        } finally {
            isNotifyingOtherAdapters = false
        }
    }

    companion object {
        private val adapterRegistry: MutableSet<VideoGroupObjectAdapter> = Collections.newSetFromMap(WeakHashMap())
        private var isNotifyingOtherAdapters = false
        private const val TYPE_ADD = 0
        private const val TYPE_REMOVE = 1
        private const val TYPE_SYNC = 2

        /**
         * Applies the filters of now again to the cards of every row and every screen, the hidden ones too (see VideoGroup.refilter): a
         * card a filter hides now goes, one it no longer hides shows again in its place, and the marks follow. A row that shows no video
         * after is the screen's to hide, or to show again (see setOnFiltered). Set as the one of ShownVideoFilter when the app starts.
         * @param kept a video left as it is (see VideoGroup.refilter)
         * @return the groups of the cards
         */
                fun refilterAll(@Nullable kept: Video?): List<VideoGroup> {
            val adapters = synchronized(adapterRegistry) { adapterRegistry.toList() }
            // A group may be in two adapters at once (see notifyOtherAdapters): applied once, for both. Null: no filter looks at it.
            val marksChanged: MutableMap<VideoGroup, Set<Video>?> = IdentityHashMap()

            for (adapter in adapters) {
                for (group in adapter.allGroups) {
                    if (!marksChanged.containsKey(group)) {
                        marksChanged[group] = group.refilter(kept)
                    }
                }

                // A card of another group (e.g. a list of cards of rows, see add(List))
                for (video in adapter.videoItems) {
                    val group = video.getGroup()

                    if (group != null && !marksChanged.containsKey(group)) {
                        marksChanged[group] = group.refilter(kept)
                    }
                }
            }

            // The cards each group shows now
            val shown: MutableMap<VideoGroup, Set<Video>> = IdentityHashMap()

            for ((group, changed) in marksChanged) {
                if (changed != null) {
                    val videos: MutableSet<Video> = Collections.newSetFromMap(IdentityHashMap<Video, Boolean>())
                    videos.addAll(group.videos)
                    shown[group] = videos
                }
            }

            for (adapter in adapters) {
                @Suppress("UNCHECKED_CAST")
                adapter.applyFilters(shown, marksChanged as Map<VideoGroup, Set<Video>>)
            }

            return ArrayList(marksChanged.keys)
        }
    }
}
