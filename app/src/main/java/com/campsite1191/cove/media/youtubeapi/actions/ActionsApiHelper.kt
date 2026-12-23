package com.campsite1191.cove.media.youtubeapi.actions

import com.campsite1191.cove.media.youtubeapi.common.helpers.AppClient
import com.campsite1191.cove.media.youtubeapi.common.helpers.InnertubeActionTarget
import com.campsite1191.cove.media.youtubeapi.common.helpers.InnertubeRequest
import com.campsite1191.cove.media.youtubeapi.common.helpers.innertubeRequest

object ActionsApiHelper {
    @JvmStatic
    fun getLikeActionQuery(videoId: String?): InnertubeRequest = innertubeRequest(AppClient.TV) {
        target = InnertubeActionTarget(videoId = videoId)
    }

    /**
     * params is needed for mobile notifications
     */
    @JvmStatic
    fun getSubscribeActionQuery(channelId: String?, params: String?): InnertubeRequest = innertubeRequest(AppClient.TV) {
        channelIds = listOfNotNull(channelId)
        this.params = params ?: ""
    }

    @JvmStatic
    fun getEmptyQuery(): InnertubeRequest = innertubeRequest(AppClient.TV) {
        nop = "false"
    }
}
