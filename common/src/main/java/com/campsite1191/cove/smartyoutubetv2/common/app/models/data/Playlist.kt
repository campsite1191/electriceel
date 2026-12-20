package com.campsite1191.cove.smartyoutubetv2.common.app.models.data

/**
 * The playback queue: the videos played, the one playing and the ones to play, with the videos a sync
 * changed since the last session.
 *
 * The queue is one player's: its position moves with [setCurrent], [add] and [next], and the lists it
 * hands out are snapshots (a later [add] doesn't change one already taken).
 *
 * [maxSize] is bounded by the heap: low-RAM devices keep [LOW_RAM_PLAYLIST_MAX_SIZE], the rest
 * [HIGH_RAM_PLAYLIST_MAX_SIZE]. The oldest go first.
 */
class Playlist internal constructor(private val maxSize: Int) {
    private val videos = ArrayList<Video>()
    private val changedItems = ArrayList<Video>()
    private var currentIndex = -1

    /**
     * Clears the videos. The changed items stay: they are the ones a sync has still to tell.
     */
    fun clear() {
        videos.clear()
        currentIndex = -1
    }

    /**
     * Forgets the position, keeping the videos (e.g. for a new session's queue).
     */
    fun clearPosition() {
        currentIndex = -1
    }

    /**
     * Replaces the videos a sync added or changed, the rest staying in place.
     */
    fun addAll(items: List<Video>) {
        videos.removeAll(items)
        videos.addAll(items)
    }

    /**
     * Adds a video to the end of the queue. An equal current video is replaced in place (its position
     * is the one playing); a video already queued is moved here, after the current one.
     */
    fun add(video: Video?) {
        if (video == null || Video.isEmpty(video)) {
            return
        }

        val current = getCurrent()

        if (video == current) {
            replace(current, video)
            return
        }

        val isLastElement = videos.isNotEmpty() && video == videos.last()

        remove(video)
        videos.add(video)

        // The last element moved to the end: its position follows it.
        if (isLastElement) {
            currentIndex++
        }

        trim()
        stripPreviousItem()
    }

    /**
     * Puts a video right after the current one (Play next). The current video stays.
     */
    fun next(video: Video?) {
        if (video == null || Video.isEmpty(video)) {
            return
        }

        remove(video)

        val nextIndex = if (videos.size > currentIndex) currentIndex + 1 else videos.size - 1

        if (nextIndex < 0) {
            return
        }

        videos.add(nextIndex, video)

        trim()
        stripPreviousItem()
    }

    /**
     * Removes a video, moving the position if the video was before it. Removing the current video
     * leaves the position on the next one (or on the last one, at the end).
     */
    fun remove(video: Video?) {
        if (video == null || Video.isEmpty(video)) {
            return
        }

        val index = videos.indexOf(video)

        if (index < 0) {
            return
        }

        videos.removeAt(index)

        if (index < currentIndex) {
            currentIndex--
        }

        if (currentIndex >= videos.size) {
            currentIndex = videos.size - 1
        }
    }

    fun contains(video: Video?): Boolean {
        if (video == null || Video.isEmpty(video)) {
            return false
        }

        return videos.contains(video)
    }

    fun containsAfterCurrent(video: Video?): Boolean {
        if (video == null || Video.isEmpty(video)) {
            return false
        }

        return getAllAfterCurrent().contains(video)
    }

    /**
     * The video after the current one, or null at the end of the queue. The position doesn't move.
     */
    fun getNext(): Video? {
        return if (currentIndex >= 0 && currentIndex + 1 < videos.size) videos[currentIndex + 1] else null
    }

    /**
     * The video before the current one, or null at the start of the queue. The position doesn't move.
     */
    fun getPrevious(): Video? {
        return if (currentIndex - 1 >= 0) videos[currentIndex - 1] else null
    }

    /**
     * Moves the position to the video, adding it at the end when it isn't queued yet.
     */
    fun setCurrent(video: Video?) {
        if (video == null || Video.isEmpty(video)) {
            return
        }

        val position = videos.indexOf(video)

        if (position >= 0) {
            currentIndex = position
        } else {
            add(video)
            currentIndex = videos.size - 1
        }
    }

    fun getCurrent(): Video? {
        return if (currentIndex in videos.indices) videos[currentIndex] else null
    }

    /**
     * The queued videos, in order, as a snapshot.
     */
    fun getAll(): List<Video> {
        return videos.toList()
    }

    fun getAllReversed(): List<Video> {
        return videos.asReversed().toList()
    }

    /**
     * The videos a sync changed since the session started (see [sync]), as a snapshot.
     */
    fun getChangedItems(): List<Video> {
        return changedItems.toList()
    }

    fun hasNext(): Boolean {
        return getNext() != null
    }

    /**
     * The videos after the current one, or an empty list when it's the last one or there is no position.
     */
    fun getAllAfterCurrent(): List<Video> {
        if (currentIndex == -1) {
            return videos.toList()
        }

        val fromIndex = currentIndex + 1

        return if (fromIndex in 0 until videos.size) {
            videos.subList(fromIndex, videos.size).toList()
        } else {
            emptyList()
        }
    }

    fun removeAllAfterCurrent() {
        if (currentIndex == -1) {
            return
        }

        val fromIndex = currentIndex + 1

        if (fromIndex in 0 until videos.size) {
            videos.subList(fromIndex, videos.size).clear()
        }
    }

    /**
     * Drops the oldest videos over [maxSize], the position moving with them.
     */
    private fun trim() {
        if (videos.size <= maxSize) {
            return
        }

        val toIndex = videos.size - maxSize
        videos.subList(0, toIndex).clear()
        // Without a position there is none to move (a queue built before its first play trims too)
        currentIndex = if (currentIndex >= 0) maxOf(currentIndex - toIndex, -1) else -1
    }

    /**
     * The video before the current one keeps its MediaItems for feedback tokens, not for playback
     * (see VideoLoaderController): drop them to save the heap.
     */
    private fun stripPreviousItem() {
        if (currentIndex == -1) {
            return
        }

        val previousIndex = currentIndex - 1

        if (previousIndex in videos.indices) {
            val previous = videos[previousIndex]
            previous.nextMediaItem = null
            previous.shuffleMediaItem = null
        }
    }

    private fun replace(origin: Video?, newItem: Video) {
        val index = videos.indexOf(origin)

        if (index != -1) {
            videos[index] = newItem
        }
    }

    fun onNewSession() {
        changedItems.clear()
    }

    /**
     * Takes the sync's copy of the video, which may be a clone (the queue keeps the one it has).
     */
    fun sync(origin: Video?) {
        if (origin == null) {
            return
        }

        for (video in videos) {
            if (video == origin) {
                video.sync(origin)
                break
            }
        }

        changedItems.remove(origin)
        changedItems.add(origin)
    }

    companion object {
        private const val LOW_RAM_PLAYLIST_MAX_SIZE = 50
        private const val HIGH_RAM_PLAYLIST_MAX_SIZE = 300

        /**
         * More than 350MB of heap (see Utils.isEnoughRam): the queue is the player's, not a screen's.
         */
        internal fun maxSizeFor(heapBytes: Long): Int {
            val heapMb = heapBytes / (1024 * 1024)
            return if (heapMb > 350) HIGH_RAM_PLAYLIST_MAX_SIZE else LOW_RAM_PLAYLIST_MAX_SIZE
        }

        private val singleton by lazy { Playlist(maxSizeFor(Runtime.getRuntime().maxMemory())) }

        @JvmStatic
        fun instance(): Playlist {
            return singleton
        }
    }
}
