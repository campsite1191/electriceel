package com.campsite1191.cove.media.youtubeapi.playlist

import com.campsite1191.cove.media.mediaserviceinterfaces.data.PlaylistInfo
import com.campsite1191.cove.sharedutils.helpers.Helpers
import com.campsite1191.cove.media.youtubeapi.playlist.impl.YouTubePlaylistInfo
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong

/**
 * The videos added to a playlist or removed from it in the app. YouTube tells about an edit only a while after it's saved,
 * so these come before what it tells, until another account is picked.
 */
internal class RecentPlaylistEdits {
    private val mEdits: ConcurrentHashMap<String, Edit> = ConcurrentHashMap()
    private val mLastSequence: AtomicLong = AtomicLong()

    internal class Edit internal constructor(
        internal val playlistId: String?,
        internal val isAdded: Boolean,
        /**
         * A later edit has a greater one (see getLastAdded)
         */
        internal val sequence: Long
    )

    /**
     * @return the edit, to {@link #undo} it with when it can't be saved
     */
    fun put(playlistId: String?, videoId: String?, isAdded: Boolean): Edit {
        val edit = Edit(playlistId, isAdded, mLastSequence.incrementAndGet())
        mEdits[getKey(playlistId, videoId)] = edit
        return edit
    }

    /**
     * Forgets the edit, unless a later one took its place
     */
    fun undo(playlistId: String?, videoId: String?, edit: Edit) {
        mEdits.remove(getKey(playlistId, videoId), edit)
    }

    /**
     * @return added (true), removed (false) or not edited (null)
     */
    fun get(playlistId: String?, videoId: String?): Boolean? {
        val edit = mEdits[getKey(playlistId, videoId)]
        return edit?.isAdded
    }

    /**
     * Marks the playlists the video was added to or removed from
     */
    fun apply(playlistInfos: List<PlaylistInfo>?, videoId: String?) {
        if (playlistInfos == null) {
            return
        }

        for (playlistInfo in playlistInfos) {
            val isAdded = get(playlistInfo.playlistId, videoId)

            if (isAdded != null && playlistInfo is YouTubePlaylistInfo) {
                playlistInfo.setSelected(isAdded)
            }
        }
    }

    /**
     * The playlists a video was added to, each with its latest add, a later one greater. Removals don't count: Add to playlist
     * puts first the ones videos were last added to (see PlaylistOrder.sortByEdit).
     */
    fun getLastAdded(): Map<String, Long> {
        val result: MutableMap<String, Long> = HashMap()

        for (edit in mEdits.values) {
            val playlistId = edit.playlistId ?: continue
            val last = result[playlistId]

            if (edit.isAdded && (last == null || last < edit.sequence)) {
                result[playlistId] = edit.sequence
            }
        }

        return result
    }

    /**
     * Forgets the videos added to the playlist, e.g. once YouTube removed videos of it it picked itself
     */
    fun forgetAdded(playlistId: String?) {
        val prefix = getKey(playlistId, "")
        Helpers.removeIf(mEdits.entries) { entry -> entry.key.startsWith(prefix) && entry.value.isAdded }
    }

    fun clear() {
        mEdits.clear()
    }

    companion object {
        private fun getKey(playlistId: String?, videoId: String?): String {
            return "$playlistId|$videoId"
        }
    }
}
