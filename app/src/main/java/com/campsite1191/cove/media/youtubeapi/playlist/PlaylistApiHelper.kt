package com.campsite1191.cove.media.youtubeapi.playlist

import com.campsite1191.cove.media.youtubeapi.common.helpers.AppClient
import com.campsite1191.cove.media.youtubeapi.common.helpers.PostDataHelper
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.RequestBody

class PlaylistApiHelper {
    companion object {
        private const val PLAYLISTS_INFO_QUERY = "\"videoIds\":[\"%s\"]"
        private const val ADD_TO_PLAYLISTS_QUERY = "\"playlistId\":\"%s\"," +
                "\"actions\":[{\"addedVideoId\":\"%s\",\"action\":\"ACTION_ADD_VIDEO\"}]"
        private const val PLAYLIST_ORDER_QUERY = "\"playlistId\":\"%s\"," +
                "\"actions\":[{\"playlistVideoOrder\":\"%s\",\"action\":\"ACTION_SET_PLAYLIST_VIDEO_ORDER\"}]"
        private const val REMOVE_FROM_PLAYLISTS_QUERY = "\"playlistId\":\"%s\"," +
                "\"actions\":[{\"removedVideoId\":\"%s\",\"action\":\"ACTION_REMOVE_VIDEO_BY_VIDEO_ID\"}]"
        private const val REMOVE_WATCHED_QUERY = "\"playlistId\":\"%s\"," +
                "\"actions\":[{\"action\":\"ACTION_REMOVE_WATCHED_VIDEOS\"}]"
        private const val RENAME_PLAYLISTS_QUERY = "\"playlistId\":\"%s\"," +
                "\"actions\":[{\"playlistName\":%s,\"action\":\"ACTION_SET_PLAYLIST_NAME\"}]"
        private const val SAVE_REMOVE_PLAYLIST_QUERY = "\"target\":{\"playlistId\":\"%s\"}"
        private const val CREATE_PLAYLIST_QUERY = "\"title\":%s,\"privacyStatus\":\"PRIVATE\""
        private const val CREATE_PLAYLIST_AND_ADD_QUERY = "\"title\":%s,\"privacyStatus\":\"PRIVATE\",\"videoIds\":[\"%s\"]"
        private const val CREATE_PLAYLIST_WITH_VIDEOS_QUERY = "\"title\":%s,\"privacyStatus\":\"PRIVATE\",\"videoIds\":%s"
        private const val DELETE_PLAYLIST_QUERY = "\"playlistId\":\"%s\""

        @JvmStatic
        fun getPlaylistsInfoQuery(videoId: String?): RequestBody {
            val queryTemplate = String.format(PLAYLISTS_INFO_QUERY, videoId)
            return PostDataHelper.createQueryTV(queryTemplate)
        }

        @JvmStatic
        fun getAddToPlaylistQuery(playlistId: String?, videoId: String?): RequestBody {
            val queryTemplate = String.format(ADD_TO_PLAYLISTS_QUERY, playlistId, videoId)
            return PostDataHelper.createQueryTV(queryTemplate)
        }

        @JvmStatic
        fun getRemoveFromPlaylistsQuery(playlistId: String?, videoId: String?): RequestBody {
            val queryTemplate = String.format(REMOVE_FROM_PLAYLISTS_QUERY, playlistId, videoId)
            return PostDataHelper.createQueryTV(queryTemplate)
        }

        /**
         * What the YouTube app sends for Remove watched videos of Watch later. YouTube picks the videos: every one with any of it watched.
         */
        @JvmStatic
        fun getRemoveWatchedQuery(playlistId: String?): RequestBody {
            val queryTemplate = String.format(REMOVE_WATCHED_QUERY, playlistId)
            return PostDataHelper.createQueryTV(queryTemplate)
        }

        @JvmStatic
        fun getRenamePlaylistsQuery(playlistId: String?, newName: String?): RequestBody {
            val queryTemplate = String.format(RENAME_PLAYLISTS_QUERY, playlistId, toJsonString(newName))
            return PostDataHelper.createQueryTV(queryTemplate)
        }

        @JvmStatic
        fun getPlaylistOrderQuery(playlistId: String?, playlistOrder: Int): RequestBody {
            val queryTemplate = String.format(PLAYLIST_ORDER_QUERY, playlistId, playlistOrder)
            return PostDataHelper.createQueryTV(queryTemplate)
        }

        @JvmStatic
        fun getSaveRemoveForeignPlaylistQuery(playlistId: String?): RequestBody {
            val queryTemplate = String.format(SAVE_REMOVE_PLAYLIST_QUERY, playlistId)
            return PostDataHelper.createQueryTV(queryTemplate)
        }

        /**
         * Only the TV embedded client may create or delete a playlist with the TV sign-in:
         * WEB answers 400 INVALID_ARGUMENT and TV answers 400 FAILED_PRECONDITION
         */
        @JvmStatic
        fun getCreatePlaylistQuery(playlistName: String?, videoId: String?): RequestBody {
            val title = toJsonString(playlistName)
            val queryTemplate = if (videoId == null) {
                String.format(CREATE_PLAYLIST_QUERY, title)
            } else {
                String.format(CREATE_PLAYLIST_AND_ADD_QUERY, title, videoId)
            }
            return PostDataHelper.createQuery(AppClient.TV_EMBED, queryTemplate)
        }

        /**
         * One request takes all the videos (tried with 104)
         */
        @JvmStatic
        fun getCreatePlaylistQuery(playlistName: String?, videoIds: List<String>): RequestBody {
            if (videoIds.isEmpty()) {
                return getCreatePlaylistQuery(playlistName, null as String?)
            }

            val queryTemplate =
                String.format(CREATE_PLAYLIST_WITH_VIDEOS_QUERY, toJsonString(playlistName), Json.encodeToString(videoIds))
            return PostDataHelper.createQuery(AppClient.TV_EMBED, queryTemplate)
        }

        @JvmStatic
        fun getRemovePlaylistQuery(playlistName: String?): RequestBody {
            val queryTemplate = String.format(DELETE_PLAYLIST_QUERY, playlistName)
            return PostDataHelper.createQuery(AppClient.TV_EMBED, queryTemplate)
        }

        /**
         * A quoted JSON string, so quotes or backslashes in a playlist name can't break the request
         */
        private fun toJsonString(text: String?): String {
            // Gson's toJson(null) yields the literal "null"; kotlinx does the same for a nullable serializer
            return Json.encodeToString(text)
        }
    }
}
