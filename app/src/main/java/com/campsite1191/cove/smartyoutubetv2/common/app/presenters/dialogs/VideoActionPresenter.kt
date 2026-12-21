package com.campsite1191.cove.smartyoutubetv2.common.app.presenters.dialogs

import android.content.Context
import com.campsite1191.cove.sharedutils.helpers.MessageHelpers
import com.campsite1191.cove.smartyoutubetv2.common.app.models.data.Video
import com.campsite1191.cove.smartyoutubetv2.common.app.presenters.ChannelUploadsPresenter
import com.campsite1191.cove.smartyoutubetv2.common.app.presenters.PlaybackPresenter
import com.campsite1191.cove.smartyoutubetv2.common.app.presenters.SearchPresenter
import com.campsite1191.cove.smartyoutubetv2.common.app.presenters.base.BasePresenter
import com.campsite1191.cove.smartyoutubetv2.common.misc.MediaServiceManager
import com.campsite1191.cove.smartyoutubetv2.common.utils.LoadingManager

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
