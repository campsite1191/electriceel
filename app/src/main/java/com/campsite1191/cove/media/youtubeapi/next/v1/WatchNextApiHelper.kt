package com.campsite1191.cove.media.youtubeapi.next.v1

import com.campsite1191.cove.media.youtubeapi.common.helpers.PostDataHelper
import okhttp3.RequestBody

class WatchNextApiHelper {
    companion object {
        @JvmStatic
        fun getWatchNextQuery(videoId: String): RequestBody {
            return getWatchNextQuery(videoId, null, 0)
        }

        @JvmStatic
        fun getWatchNextQuery(videoId: String?, playlistId: String?, playlistIndex: Int): RequestBody {
            return getWatchNextQuery(videoId, playlistId, playlistIndex, null)
        }

        /**
         * Video query from playlist example: "params":"OAI%3D","playlistId":"RDx7g_SWE90O8","playlistIndex": 2,"videoId":"x7g_SWE90O8"<br/>
         * Video query example: "videoId":"x7g_SWE90O8"<br/>
         * PlaylistParams is used inside browse channel queries
         */
        @JvmStatic
        fun getWatchNextQuery(videoId: String?, playlistId: String?, playlistIndex: Int, playlistParams: String?): RequestBody {
            // always presents
            var videoData = String.format("\"videoId\":\"%s\"", videoId)

            // present only on play lists
            // sometimes "params" present too: "params":"OAI%3D"
            if (playlistId != null) {
                videoData += String.format(",\"playlistId\":\"%s\",\"playlistIndex\":%s", playlistId, Math.max(playlistIndex, 0))
            }

            if (playlistParams != null) {
                videoData += String.format(",\"params\":\"%s\"", playlistParams)
            }

            return PostDataHelper.createQueryTV(videoData)
        }
    }
}
