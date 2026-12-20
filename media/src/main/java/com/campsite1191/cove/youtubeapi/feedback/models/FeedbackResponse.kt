package com.campsite1191.cove.youtubeapi.feedback.models

import com.campsite1191.cove.googlecommon.common.converters.jsonpath.JsonPath
import com.campsite1191.cove.googlecommon.common.models.V2.TextItem

class FeedbackResponse {
    @JsonPath("$.feedbackResponses[0].isProcessed")
    private var mIsProcessed: Boolean = false

    @JsonPath("$.feedbackResponses[0].followUpDialog.dismissalFollowUpRenderer.reasons")
    private var mReasons: List<FeedbackReason>? = null

    @JsonPath("$.feedbackResponses[0].followUpDialog.dismissalFollowUpRenderer.dismissalReasonsPrompt")
    private var mTitle: TextItem? = null

    fun isProcessed(): Boolean = mIsProcessed

    fun getReasons(): List<FeedbackReason>? = mReasons

    fun getTitle(): String? = mTitle?.toString()
}
