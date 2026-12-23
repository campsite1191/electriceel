package com.campsite1191.cove.media.youtubeapi.next.v1

import com.campsite1191.cove.media.youtubeapi.common.helpers.AppClient
import com.campsite1191.cove.media.youtubeapi.common.helpers.InnertubeRequest
import com.campsite1191.cove.media.youtubeapi.common.helpers.innertubeRequest

class WatchNextApiHelper {
    companion object {
        @JvmStatic
        fun getWatchNextQuery(videoId: String): InnertubeRequest = getWatchNextQuery(videoId, null, 0)

        @JvmStatic
        fun getWatchNextQuery(videoId: String?, playlistId: String?, playlistIndex: Int): InnertubeRequest =
            getWatchNextQuery(videoId, playlistId, playlistIndex, null)

        /**
         * Video query from playlist example: "params":"OAI%3D","playlistId":"RDx7g_SWE90O8","playlistIndex": 2,"videoId":"x7g_SWE90O8"<br/>
         * Video query example: "videoId":"x7g_SWE90O8"<br/>
         * PlaylistParams is used inside browse channel queries
         */
        @JvmStatic
        fun getWatchNextQuery(videoId: String?, playlistId: String?, playlistIndex: Int, playlistParams: String?): InnertubeRequest =
            innertubeRequest(AppClient.TV) {
                // always presents
                this.videoId = videoId

                // present only on play lists
                // sometimes "params" present too: "params":"OAI%3D"
                if (playlistId != null) {
                    this.playlistId = playlistId
                    this.playlistIndex = Math.max(playlistIndex, 0)
                }

                params = playlistParams
            }
    }
}
