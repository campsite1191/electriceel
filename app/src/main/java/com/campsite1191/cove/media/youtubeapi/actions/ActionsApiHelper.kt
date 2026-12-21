package com.campsite1191.cove.media.youtubeapi.actions

import com.campsite1191.cove.media.youtubeapi.common.helpers.PostDataHelper

object ActionsApiHelper {
    private const val VIDEO_ID_TEMPLATE = "\"target\":{\"videoId\":\"%s\"}"

    /**
     * params is needed for mobile notifications
     */
    private const val CHANNEL_ID_TEMPLATE = "\"channelIds\":[\"%s\"],\"params\":\"%s\""

    @JvmStatic
    fun getLikeActionQuery(videoId: String?): String {
        val likeTemplate = String.format(VIDEO_ID_TEMPLATE, videoId)
        return PostDataHelper.createQueryTV(likeTemplate)
    }

    @JvmStatic
    fun getSubscribeActionQuery(channelId: String?, params: String?): String {
        val channelTemplate = String.format(CHANNEL_ID_TEMPLATE, channelId, params ?: "")
        return PostDataHelper.createQueryTV(channelTemplate)
    }

    @JvmStatic
    fun getEmptyQuery(): String {
        return PostDataHelper.createQueryTV("\"nop\":\"false\"")
    }
}
