package com.campsite1191.cove.presenter.dialogs

import android.content.Context
import com.campsite1191.cove.di.ChannelUploadsEntryPoint
import com.campsite1191.cove.di.SearchEntryPoint
import com.campsite1191.cove.manager.MediaServiceManager
import com.campsite1191.cove.model.Video
import com.campsite1191.cove.presenter.PlaybackPresenter
import com.campsite1191.cove.presenter.base.BasePresenter
import com.campsite1191.cove.util.LoadingManager
import com.campsite1191.cove.util.helpers.MessageHelpers
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Applies the action of a video item: plays it, or opens what it stands for (a channel, a playlist, a chapter position, a
 * search).
 * The search and channel uploads presenters forward their items here, so they are reached through their entry points: injecting
 * them would be a cycle.
 */
@Singleton
class VideoActionPresenter @Inject constructor(
    @ApplicationContext context: Context,
    override val playbackPresenter: PlaybackPresenter
) : BasePresenter<Void>(context) {
    fun apply(item: Video?) {
        val video = item ?: return

        // Show playlist contents in channel instead of instant playback
        if (video.hasVideo() && !video.isBadgePlaylistInChannel()) {
            playbackPresenter.openVideo(video)
        } else if (video.hasChannel() || (video.belongsToChannelUploads() && video.hasNestedItems())) {
            MediaServiceManager.chooseChannelPresenter(context, video)
        } else if (video.hasPlaylist() || video.hasNestedItems()) {
            if (video.belongsToMusic()) {
                startFistPlaylistItem(video)
            } else {
                ChannelUploadsEntryPoint.from(requireNotNull(context)).openChannel(video)
            }
        } else if (video.isChapter) {
            playbackPresenter.updatePosition(video.startTimeMs)
        } else if (video.searchQuery != null) {
            SearchEntryPoint.from(requireNotNull(context)).onSearch(video.searchQuery)
        } else {
            MessageHelpers.showMessage(context, "Video item doesn't contain needed data!")
        }
    }

    private fun startFistPlaylistItem(item: Video) {
        LoadingManager.showLoading(context, true)
        ChannelUploadsEntryPoint.from(requireNotNull(context)).obtainGroup(
            item,
            { mediaGroup ->
                LoadingManager.showLoading(context, false)
                val group = requireNotNull(mediaGroup)
                if (!group.isEmpty()) {
                    playbackPresenter.openVideo(Video.from(group.mediaItems?.get(0)))
                }
            },
            { LoadingManager.showLoading(context, false) },
            { LoadingManager.showLoading(context, false) }
        )
    }
}
