package com.campsite1191.cove.media.youtubeapi.actions

import androidx.annotation.VisibleForTesting
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaItemMetadata
import com.campsite1191.cove.media.youtubeapi.channelgroups.ChannelGroupServiceImpl
import com.campsite1191.cove.media.youtubeapi.notifications.NotificationStorage
import com.campsite1191.cove.media.youtubeapi.service.internal.MediaServicePrefs

class ActionsServiceWrapper private constructor() :
    ActionsService(),
    MediaServicePrefs.ProfileChangeListener {
    @VisibleForTesting
    internal val recentRatings: RecentRatings = RecentRatings()

    init {
        MediaServicePrefs.addListener(this)
    }

    /**
     * YouTube tells about a rating only a while after it's saved, so this comes before what it tells
     *
     * @return the like status (see MediaItemMetadata) the video got in the app in the last minutes, null when it got none
     */
    override fun onProfileChanged() {
        // A rating is the account's own
        recentRatings.clear()
    }

    override fun subscribe(channelId: String?, params: String?) {
        super.subscribe(channelId, params)

        ChannelGroupServiceImpl.subscribe(true, requireNotNull(channelId), null, null) // save locally
    }

    override fun unsubscribe(channelId: String?) {
        super.unsubscribe(channelId)

        ChannelGroupServiceImpl.subscribe(false, requireNotNull(channelId), null, null) // save locally
    }

    override fun updateLike(videoId: String?) {
        rate(videoId, MediaItemMetadata.LIKE_STATUS_LIKE) { super.updateLike(videoId) }

        NotificationStorage.updateLike(true)
    }

    override fun removeLike(videoId: String?) {
        rate(videoId, MediaItemMetadata.LIKE_STATUS_INDIFFERENT) { super.removeLike(videoId) }

        NotificationStorage.updateLike(false)
    }

    override fun updateDislike(videoId: String?) {
        // YouTube keeps one rating: a dislike takes the like away
        rate(videoId, MediaItemMetadata.LIKE_STATUS_DISLIKE) { super.updateDislike(videoId) }

        NotificationStorage.updateLike(false)
    }

    override fun removeDislike(videoId: String?) {
        rate(videoId, MediaItemMetadata.LIKE_STATUS_INDIFFERENT) { super.removeDislike(videoId) }

        NotificationStorage.updateLike(true)
    }

    private fun rate(videoId: String?, likeStatus: Int, request: Runnable) {
        if (videoId == null) {
            request.run()
            return
        }

        recentRatings.rate(videoId, likeStatus, request)
    }

    companion object {
        private var singleton: ActionsServiceWrapper? = null

        val instance: ActionsServiceWrapper
            get() {

                if (singleton == null) {
                    singleton = ActionsServiceWrapper()
                }

                return requireNotNull(singleton)
                    }

        /**
         * YouTube tells about a rating only a while after it's saved, so this comes before what it tells
         *
         * @return the like status (see MediaItemMetadata) the video got in the app in the last minutes, null when it got none
         */
        fun getRecentLikeStatus(videoId: String?): Int? {
            val wrapper = singleton

            // Nothing is rated before the first action
            return if (wrapper != null && videoId != null) wrapper.recentRatings.get(videoId) else null
        }
    }
}
