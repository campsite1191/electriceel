package com.campsite1191.cove.presenter.dialogs

import android.content.Context
import com.campsite1191.cove.util.helpers.MessageHelpers
import com.campsite1191.cove.model.Video
import com.campsite1191.cove.presenter.ChannelUploadsPresenter
import com.campsite1191.cove.presenter.PlaybackPresenter
import com.campsite1191.cove.presenter.SearchPresenter
import com.campsite1191.cove.presenter.base.BasePresenter
import com.campsite1191.cove.manager.MediaServiceManager
import com.campsite1191.cove.util.LoadingManager

class VideoActionPresenter private constructor(context: Context?) : BasePresenter<Void>(context) {
    fun apply(item: Video?) {
        val video = item ?: return

        // Show playlist contents in channel instead of instant playback
        if (video.hasVideo() && !video.isBadgePlaylistInChannel()) {
            PlaybackPresenter.instance(context).openVideo(video)
        } else if (video.hasChannel() || (video.belongsToChannelUploads() && video.hasNestedItems())) {
            MediaServiceManager.chooseChannelPresenter(context, video)
        } else if (video.hasPlaylist() || video.hasNestedItems()) {
            if (video.belongsToMusic()) {
                startFistPlaylistItem(video)
            } else {
                ChannelUploadsPresenter.instance(context).openChannel(video)
            }
        } else if (video.isChapter) {
            PlaybackPresenter.instance(context).setPosition(video.startTimeMs)
        } else if (video.searchQuery != null) {
            SearchPresenter.instance(context).onSearch(video.searchQuery)
        } else {
            MessageHelpers.showMessage(context, "Video item doesn't contain needed data!")
        }
    }

    private fun startFistPlaylistItem(item: Video) {
        LoadingManager.showLoading(context, true)
        ChannelUploadsPresenter.instance(context).obtainGroup(
            item,
            { mediaGroup ->
                LoadingManager.showLoading(context, false)
                val group = mediaGroup!!
                if (!group.isEmpty()) {
                    PlaybackPresenter.instance(context).openVideo(Video.from(group.mediaItems?.get(0)))
                }
            },
            { LoadingManager.showLoading(context, false) },
            { LoadingManager.showLoading(context, false) }
        )
    }

    companion object {
        @JvmStatic
        fun instance(context: Context?): VideoActionPresenter = VideoActionPresenter(context)
    }
}
