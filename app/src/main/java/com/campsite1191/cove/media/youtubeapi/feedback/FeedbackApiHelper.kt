package com.campsite1191.cove.media.youtubeapi.feedback

import com.campsite1191.cove.media.youtubeapi.common.helpers.PostDataHelper
import okhttp3.RequestBody

class FeedbackApiHelper {
    companion object {
        private const val NOT_INTERESTED_QUERY = "\"feedbackTokens\":[\"%s\"]"

        @JvmStatic
        fun getNotInterestedQuery(feedbackToken: String?): RequestBody {
            val channelTemplate = String.format(NOT_INTERESTED_QUERY, feedbackToken)
            return PostDataHelper.createQueryTV(channelTemplate)
        }
    }
}
