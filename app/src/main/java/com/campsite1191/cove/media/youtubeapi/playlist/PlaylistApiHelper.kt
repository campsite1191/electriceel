package com.campsite1191.cove.media.youtubeapi.playlist

import com.campsite1191.cove.media.youtubeapi.common.helpers.AppClient
import com.campsite1191.cove.media.youtubeapi.common.helpers.InnertubeAction
import com.campsite1191.cove.media.youtubeapi.common.helpers.InnertubeActionTarget
import com.campsite1191.cove.media.youtubeapi.common.helpers.InnertubeRequest
import com.campsite1191.cove.media.youtubeapi.common.helpers.innertubeRequest

class PlaylistApiHelper {
    companion object {
        @JvmStatic
        fun getPlaylistsInfoQuery(videoId: String?): InnertubeRequest = innertubeRequest(AppClient.TV) {
            videoIds = listOfNotNull(videoId)
        }

        @JvmStatic
        fun getAddToPlaylistQuery(playlistId: String?, videoId: String?): InnertubeRequest = innertubeRequest(AppClient.TV) {
            this.playlistId = playlistId
            actions = listOf(InnertubeAction(addedVideoId = videoId, action = "ACTION_ADD_VIDEO"))
        }

        @JvmStatic
        fun getRemoveFromPlaylistsQuery(playlistId: String?, videoId: String?): InnertubeRequest = innertubeRequest(AppClient.TV) {
            this.playlistId = playlistId
            actions = listOf(InnertubeAction(removedVideoId = videoId, action = "ACTION_REMOVE_VIDEO_BY_VIDEO_ID"))
        }

        /**
         * What the YouTube app sends for Remove watched videos of Watch later. YouTube picks the videos: every one with any of it watched.
         */
        @JvmStatic
        fun getRemoveWatchedQuery(playlistId: String?): InnertubeRequest = innertubeRequest(AppClient.TV) {
            this.playlistId = playlistId
            actions = listOf(InnertubeAction(action = "ACTION_REMOVE_WATCHED_VIDEOS"))
        }

        @JvmStatic
        fun getRenamePlaylistsQuery(playlistId: String?, newName: String?): InnertubeRequest = innertubeRequest(AppClient.TV) {
            this.playlistId = playlistId
            actions = listOf(InnertubeAction(playlistName = newName, action = "ACTION_SET_PLAYLIST_NAME"))
        }

        @JvmStatic
        fun getPlaylistOrderQuery(playlistId: String?, playlistOrder: Int): InnertubeRequest = innertubeRequest(AppClient.TV) {
            this.playlistId = playlistId
            actions = listOf(InnertubeAction(playlistVideoOrder = playlistOrder.toString(), action = "ACTION_SET_PLAYLIST_VIDEO_ORDER"))
        }

        @JvmStatic
        fun getSaveRemoveForeignPlaylistQuery(playlistId: String?): InnertubeRequest = innertubeRequest(AppClient.TV) {
            target = InnertubeActionTarget(playlistId = playlistId)
        }

        /**
         * Only the TV embedded client may create or delete a playlist with the TV sign-in:
         * WEB answers 400 INVALID_ARGUMENT and TV answers 400 FAILED_PRECONDITION
         */
        @JvmStatic
        fun getCreatePlaylistQuery(playlistName: String?, videoId: String?): InnertubeRequest = innertubeRequest(AppClient.TV_EMBED) {
            title = playlistName
            privacyStatus = "PRIVATE"
            videoIds = videoId?.let { listOf(it) }
        }

        /**
         * One request takes all the videos (tried with 104)
         */
        @JvmStatic
        fun getCreatePlaylistQuery(playlistName: String?, videoIds: List<String>): InnertubeRequest {
            if (videoIds.isEmpty()) {
                return getCreatePlaylistQuery(playlistName, null as String?)
            }

            return innertubeRequest(AppClient.TV_EMBED) {
                title = playlistName
                privacyStatus = "PRIVATE"
                this.videoIds = videoIds
            }
        }

        @JvmStatic
        fun getRemovePlaylistQuery(playlistName: String?): InnertubeRequest = innertubeRequest(AppClient.TV_EMBED) {
            playlistId = playlistName
        }
    }
}
