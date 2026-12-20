package com.liskovsoft.youtubeapi.feedback

import com.liskovsoft.youtubeapi.common.helpers.PostDataHelper

class FeedbackApiHelper {
    companion object {
        private const val NOT_INTERESTED_QUERY = "\"feedbackTokens\":[\"%s\"]"

        @JvmStatic
        fun getNotInterestedQuery(feedbackToken: String?): String {
            val channelTemplate = String.format(NOT_INTERESTED_QUERY, feedbackToken)
            return PostDataHelper.createQueryTV(channelTemplate)
        }
    }
}
