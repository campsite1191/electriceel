package com.campsite1191.cove.smartyoutubetv2.common.misc

import android.content.Context
import androidx.annotation.VisibleForTesting
import com.campsite1191.cove.smartyoutubetv2.common.app.models.data.Video
import com.campsite1191.cove.smartyoutubetv2.common.prefs.MembersData
import java.util.Collections

/**
 * The videos of this run known to be ones only the channel's members watch: by their cards' badge (see VideoGroup.isHiddenMembers), the
 * video's own metadata, or its formats, which no client gave (see ErrorFixerController). The next video of autoplay is only an id and a
 * title (see MediaItemMetadata.getNextVideo): it's known to be one when a card of it was seen, or once it's been tried.
 */
class MembersVideos private constructor() {
    companion object {
        private const val MAX_VIDEOS = 500

        private val sVideoIds: MutableSet<String> = Collections.newSetFromMap(object : LinkedHashMap<String, Boolean>() {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Boolean>?): Boolean {
                return size > MAX_VIDEOS
            }
        })

        @JvmStatic
        @Synchronized
        fun add(videoId: String?) {
            if (videoId != null) {
                sVideoIds.add(videoId)
            }
        }

        @JvmStatic
        @Synchronized
        fun contains(videoId: String?): Boolean {
            return videoId != null && sVideoIds.contains(videoId)
        }

        /**
         * Only the channel's members watch it: its card or its metadata said so, or it's been found out
         */
        @JvmStatic
        fun isMembers(video: Video?): Boolean {
            return video != null && (video.membersLabel != null || contains(video.videoId))
        }

        /**
         * Not to be played: the Members setting hides them (see MembersData.isHidingEverywhere)
         */
        @JvmStatic
        fun isHidden(context: Context?, video: Video?): Boolean {
            return context != null && isMembers(video) && MembersData.instance(context).isHidingEverywhere()
        }

        @VisibleForTesting
        @JvmStatic
        @Synchronized
        fun resetForTesting() {
            sVideoIds.clear()
        }
    }
}
