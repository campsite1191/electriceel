package com.liskovsoft.youtubeapi.feedback.models

import com.liskovsoft.googlecommon.common.converters.jsonpath.JsonPath
import com.liskovsoft.googlecommon.common.models.V2.TextItem

class FeedbackReason {
    @JsonPath("$.dismissalReasonTextRenderer.text")
    private var mTitle: TextItem? = null

    @JsonPath("$.dismissalReasonTextRenderer.feedback.feedbackEndpoint.feedbackToken")
    private var mToken: String? = null

    fun getTitle(): String? = mTitle?.toString()

    fun getToken(): String? = mToken
}
