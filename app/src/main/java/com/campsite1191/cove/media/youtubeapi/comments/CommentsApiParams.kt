package com.campsite1191.cove.media.youtubeapi.comments

import com.campsite1191.cove.media.youtubeapi.common.helpers.AppClient
import com.campsite1191.cove.media.youtubeapi.common.helpers.InnertubeAction
import com.campsite1191.cove.media.youtubeapi.common.helpers.InnertubeRequest
import com.campsite1191.cove.media.youtubeapi.common.helpers.innertubeRequest

internal object CommentsApiParams {
    fun getCommentsQuery(commentsKey: String): InnertubeRequest = innertubeRequest(AppClient.TV) {
        continuation = commentsKey
    }

    fun getActionQuery(actionKey: String): InnertubeRequest = innertubeRequest(AppClient.TV) {
        actions = listOf(InnertubeAction(action = actionKey))
    }
}
