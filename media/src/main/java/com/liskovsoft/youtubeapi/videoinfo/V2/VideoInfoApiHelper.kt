package com.liskovsoft.youtubeapi.videoinfo.V2

import com.liskovsoft.youtubeapi.app.PoTokenGate
import com.liskovsoft.youtubeapi.app.ReloadPlaybackGate
import com.liskovsoft.youtubeapi.common.helpers.AppClient
import com.liskovsoft.youtubeapi.common.helpers.QueryBuilder

class VideoInfoApiHelper {
    companion object {
        @JvmStatic
        fun getVideoInfoQuery(client: AppClient, videoId: String?, clickTrackingParams: String?): String {
            return createCheckedQuery(client, videoId, clickTrackingParams, client == AppClient.GEO)
        }

        /**
         * NOTE: enableGeoFix - Should use protobuf to bypass geo blocking.
         */
        private fun createCheckedQuery(client: AppClient, videoId: String?, clickTrackingParams: String?, enableGeoFix: Boolean): String {
            // Important: use only for the clients that don't support auth.
            // Otherwise, google suggestions and history won't work (visitor data bug)
            return QueryBuilder(client)
                .setVideoId(videoId)
                .setClickTrackingParams(clickTrackingParams)
                .setPoToken(PoTokenGate.getPoToken(client, videoId))
                .setVisitorData(PoTokenGate.getVisitorData(client))
                .setReloadPlaybackToken(ReloadPlaybackGate.getToken(videoId))
                .setLivingRoomPoTokenId(PoTokenGate.getLivingRoomPoTokenId(client))
                .enableGeoFix(enableGeoFix) // may break other functionality
                .build()
        }
    }
}
