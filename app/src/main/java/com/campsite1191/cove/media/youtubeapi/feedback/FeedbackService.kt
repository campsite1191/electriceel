package com.campsite1191.cove.media.youtubeapi.feedback

import com.campsite1191.cove.media.googlecommon.common.helpers.RetrofitHelper
import com.campsite1191.cove.media.mediaserviceinterfaces.data.FeedbackReasons
import com.campsite1191.cove.media.mediaserviceinterfaces.data.FeedbackReasons.FeedbackItem
import com.campsite1191.cove.media.youtubeapi.feedback.models.FeedbackReason
import com.campsite1191.cove.media.youtubeapi.feedback.models.FeedbackResponse
import com.campsite1191.cove.media.youtubeapi.track.TrackingService
import retrofit2.Call

class FeedbackService private constructor() {
    private val feedbackApi: FeedbackApi = RetrofitHelper.create(FeedbackApi::class.java)

    fun markAsNotInterested(feedbackToken: String?) {
        val wrapper: Call<FeedbackResponse> =
            feedbackApi.setNotInterested(FeedbackApiHelper.getNotInterestedQuery(feedbackToken))
        RetrofitHelper.get(wrapper) // ignore result

        TrackingService.instance.clearCache() // fix when a user removed video from history and then play it immediately
    }

    fun getReasons(feedbackToken: String?): FeedbackReasons {
        val wrapper: Call<FeedbackResponse> =
            feedbackApi.setNotInterested(FeedbackApiHelper.getNotInterestedQuery(feedbackToken))
        val feedbackResponse: FeedbackResponse? = RetrofitHelper.get(wrapper)

        return getFeedbackReasons(feedbackResponse)
    }

    companion object {
        private var singleton: FeedbackService? = null

        val instance: FeedbackService
            get() {

                if (singleton == null) {
                    singleton = FeedbackService()
                }

                return requireNotNull(singleton)
                    }

        private fun getFeedbackReasons(feedbackResponse: FeedbackResponse?): FeedbackReasons {
            val reasons = feedbackResponse?.reasonsProp

            if (feedbackResponse == null || reasons == null || reasons.isEmpty()) {
                return emptyReasons()
            }

            val feedbackItems: List<FeedbackItem> = getFeedbackItems(reasons)

            return object : FeedbackReasons {
                override val title: String? get() = feedbackResponse.titleProp

                override val items: List<FeedbackItem>? get() = feedbackItems
            }
        }

        private fun getFeedbackItems(reasons: List<FeedbackReason>): List<FeedbackItem> {
            val feedbackItems: MutableList<FeedbackItem> = ArrayList()

            for (reason in reasons) {
                feedbackItems.add(object : FeedbackItem {
                    override val title: String? get() = reason.titleProp

                    override val token: String? get() = reason.token
                })
            }

            return feedbackItems
        }

        private fun emptyReasons(): FeedbackReasons = object : FeedbackReasons {
            override val title: String? get() = null

            override val items: List<FeedbackItem>? get() = null
        }
    }
}
