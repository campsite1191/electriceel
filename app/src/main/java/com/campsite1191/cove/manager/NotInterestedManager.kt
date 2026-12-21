package com.campsite1191.cove.manager

import com.campsite1191.cove.di.MediaServiceEntryPoint
import com.campsite1191.cove.util.prefs.GlobalPreferences
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaItem
import com.campsite1191.cove.util.helpers.Helpers
import com.campsite1191.cove.model.Video

import java.util.Collections
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList

/**
 * The videos marked "Not interested" and the channels marked "Don't recommend channel" in the app.<br/>
 * YouTube stops recommending them, but the rows already loaded, and the pages read before it catches up, still have them.
 * They're hidden there too (see VideoGroup#isNotInterested) until the app restarts.<br/>
 * Only for the account they were marked with. Marking with another one forgets them.
 */
class NotInterestedManager private constructor() {
    // Read in the background while the groups are created
    private val mVideoIds: MutableSet<String> = Collections.newSetFromMap(ConcurrentHashMap<String, Boolean>())
    private val mChannels = CopyOnWriteArrayList<Channel>()
    @Volatile
    private var mAccount: String? = null // the one they were marked with
    private var mAccountSource: AccountSource = AccountSource {
        WatchLaterManager.getAccountKey(MediaServiceEntryPoint.from(GlobalPreferences.context()).getSelectedAccount())
    }

    fun interface AccountSource {
        /**
         * @return the signed-in account or null
         */
        fun getAccount(): String?
    }

    private class Channel(val channelId: String?, val channelName: String?) {
        /**
         * By the id when both have one. Most TV cards have only the channel name.
         */
        fun matches(channelId: String?, channelName: String?): Boolean {
            if (this.channelId != null && channelId != null) {
                return this.channelId == channelId
            }

            return this.channelName != null && this.channelName == channelName
        }
    }

    /**
     * The video was marked "Not interested"
     */
    fun addVideo(video: Video?) {
        val videoId = video?.videoId

        if (!isVideoCard(video) || videoId == null) {
            return
        }

        checkAccount()
        mVideoIds.add(videoId)
    }

    /**
     * The channel of the video was marked "Don't recommend channel"
     */
    fun addChannel(video: Video?) {
        if (video == null) {
            return
        }

        val channelName = video.getAuthor()

        if (video.channelId == null && channelName == null) {
            return
        }

        checkAccount()
        mChannels.add(Channel(video.channelId, channelName))
    }

    /**
     * Marked "Not interested", or its channel "Don't recommend channel", with the signed-in account
     */
    fun isHidden(video: Video?): Boolean {
        val videoId = video?.videoId

        // Channel cards and chapters aren't hidden
        if (video == null || video.isChapter || videoId == null || (mVideoIds.isEmpty() && mChannels.isEmpty())) {
            return false
        }

        if (!Helpers.equals(mAccount, mAccountSource.getAccount())) {
            return false
        }

        if (isVideoCard(video) && mVideoIds.contains(videoId)) {
            return true
        }

        val channelName = video.getAuthor()

        for (channel in mChannels) {
            if (channel.matches(video.channelId, channelName)) {
                return true
            }
        }

        return false
    }

    /**
     * Not a playlist: its video id is the first video's
     */
    private fun isVideoCard(video: Video?): Boolean =
        video != null && video.videoId != null && video.itemType != MediaItem.TYPE_PLAYLIST
                && video.itemType != MediaItem.TYPE_CHANNEL

    /**
     * Forgets the ones marked with another account
     */
    private fun checkAccount() {
        val account = mAccountSource.getAccount()

        if (!Helpers.equals(account, mAccount)) {
            mVideoIds.clear()
            mChannels.clear()
            mAccount = account
        }
    }

    /**
     * Reads the account with the given one from now on and forgets them
     */
    fun resetForTesting(accountSource: AccountSource) {
        mAccountSource = accountSource
        mVideoIds.clear()
        mChannels.clear()
        mAccount = null
    }

    companion object {
        // Not lazy: the groups ask for it in the background
        private val sInstance = NotInterestedManager()

        @JvmStatic
        fun instance(): NotInterestedManager = sInstance
    }
}
