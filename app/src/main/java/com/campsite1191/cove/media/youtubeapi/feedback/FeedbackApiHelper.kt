package com.campsite1191.cove.media.youtubeapi.feedback

import com.campsite1191.cove.media.youtubeapi.common.helpers.AppClient
import com.campsite1191.cove.media.youtubeapi.common.helpers.InnertubeRequest
import com.campsite1191.cove.media.youtubeapi.common.helpers.innertubeRequest

class FeedbackApiHelper {
    companion object {
                fun getNotInterestedQuery(feedbackToken: String?): InnertubeRequest = innertubeRequest(AppClient.TV) {
            feedbackTokens = listOfNotNull(feedbackToken)
        }
    }
}
