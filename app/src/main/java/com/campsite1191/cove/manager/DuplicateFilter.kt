package com.campsite1191.cove.manager

import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaItem
import com.campsite1191.cove.model.Video

import java.util.HashSet
import javax.inject.Inject

/**
 * The videos already in the rows of a section, so each is shown once (see DuplicatesData). A load of the section has its own.<br></br>
 * The first card stays: the rows are created top to bottom, and the pages a row gets later come after the rows below it,
 * so they're left out before they're shown, never taken out of a row.
 *
 * Not a singleton: the seen videos belong to one load, and each load gets its own from the graph.
 */
class DuplicateFilter @Inject constructor() {
    private val mKeys: MutableSet<String> = HashSet()

    /**
     * Remembers the card, which is added unless a card of the same video was
     */
    @Synchronized
    fun isDuplicate(video: Video): Boolean {
        val key = getKey(video)

        return key != null && !mKeys.add(key)
    }

    companion object {
        /**
         * A mix or a playlist by its playlist, so it isn't taken for its first video (see Video.equals), a video by its id
         * (also a video of a playlist row). None for the cards without a video (e.g. a channel or "More music") or a chapter.
         */
        @JvmStatic
        fun getKey(video: Video): String? {
            if (video.isChapter || video.videoId == null) {
                return null
            }

            if (video.playlistId != null && (video.itemType == MediaItem.TYPE_PLAYLIST || video.isMix())) {
                return "playlist:" + video.playlistId
            }

            return "video:" + video.videoId
        }
    }
}
