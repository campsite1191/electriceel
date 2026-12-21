package com.campsite1191.cove.media.youtubeapi.feedback.models

import com.campsite1191.cove.media.googlecommon.common.converters.jsonpath.JsonPath
import com.campsite1191.cove.media.googlecommon.common.models.V2.TextItem

class FeedbackReason {
    @JsonPath("$.dismissalReasonTextRenderer.text")
    private var mTitle: TextItem? = null

    @JsonPath("$.dismissalReasonTextRenderer.feedback.feedbackEndpoint.feedbackToken")
    private var mToken: String? = null

    fun getTitle(): String? = mTitle?.toString()

    fun getToken(): String? = mToken
}
