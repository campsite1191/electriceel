package com.campsite1191.cove.media.youtubeapi.actions

import androidx.annotation.VisibleForTesting
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaItemMetadata
import com.campsite1191.cove.media.youtubeapi.channelgroups.ChannelGroupServiceImpl
import com.campsite1191.cove.media.youtubeapi.notifications.NotificationStorage
import com.campsite1191.cove.media.youtubeapi.service.internal.MediaServicePrefs

class ActionsServiceWrapper private constructor() : ActionsService(), MediaServicePrefs.ProfileChangeListener {
    @VisibleForTesting
    @JvmField
    internal val mRecentRatings: RecentRatings = RecentRatings()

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
        mRecentRatings.clear()
    }

    override fun subscribe(channelId: String?, params: String?) {
        super.subscribe(channelId, params)

        ChannelGroupServiceImpl.subscribe(true, channelId!!, null, null) // save locally
    }

    override fun unsubscribe(channelId: String?) {
        super.unsubscribe(channelId)

        ChannelGroupServiceImpl.subscribe(false, channelId!!, null, null) // save locally
    }

    override fun setLike(videoId: String?) {
        rate(videoId, MediaItemMetadata.LIKE_STATUS_LIKE) { super.setLike(videoId) }

        NotificationStorage.setLike(true)
    }

    override fun removeLike(videoId: String?) {
        rate(videoId, MediaItemMetadata.LIKE_STATUS_INDIFFERENT) { super.removeLike(videoId) }

        NotificationStorage.setLike(false)
    }

    override fun setDislike(videoId: String?) {
        // YouTube keeps one rating: a dislike takes the like away
        rate(videoId, MediaItemMetadata.LIKE_STATUS_DISLIKE) { super.setDislike(videoId) }

        NotificationStorage.setLike(false)
    }

    override fun removeDislike(videoId: String?) {
        rate(videoId, MediaItemMetadata.LIKE_STATUS_INDIFFERENT) { super.removeDislike(videoId) }

        NotificationStorage.setLike(true)
    }

    private fun rate(videoId: String?, likeStatus: Int, request: Runnable) {
        if (videoId == null) {
            request.run()
            return
        }

        mRecentRatings.rate(videoId, likeStatus, request)
    }

    companion object {
        private var sInstance: ActionsServiceWrapper? = null

        @JvmStatic
        fun instance(): ActionsServiceWrapper {
            if (sInstance == null) {
                sInstance = ActionsServiceWrapper()
            }

            return sInstance!!
        }

        /**
         * YouTube tells about a rating only a while after it's saved, so this comes before what it tells
         *
         * @return the like status (see MediaItemMetadata) the video got in the app in the last minutes, null when it got none
         */
        @JvmStatic
        fun getRecentLikeStatus(videoId: String?): Int? {
            val wrapper = sInstance

            // Nothing is rated before the first action
            return if (wrapper != null && videoId != null) wrapper.mRecentRatings.get(videoId) else null
        }
    }
}
