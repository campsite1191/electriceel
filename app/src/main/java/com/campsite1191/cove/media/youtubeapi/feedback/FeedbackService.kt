package com.campsite1191.cove.media.youtubeapi.feedback

import com.campsite1191.cove.media.googlecommon.common.helpers.RetrofitHelper
import com.campsite1191.cove.media.mediaserviceinterfaces.data.FeedbackReasons
import com.campsite1191.cove.media.mediaserviceinterfaces.data.FeedbackReasons.FeedbackItem
import com.campsite1191.cove.media.youtubeapi.feedback.models.FeedbackReason
import com.campsite1191.cove.media.youtubeapi.feedback.models.FeedbackResponse
import com.campsite1191.cove.media.youtubeapi.track.TrackingService
import retrofit2.Call

class FeedbackService private constructor() {
    private val mFeedbackApi: FeedbackApi = RetrofitHelper.create(FeedbackApi::class.java)

    fun markAsNotInterested(feedbackToken: String?) {
        val wrapper: Call<FeedbackResponse> =
            mFeedbackApi.setNotInterested(FeedbackApiHelper.getNotInterestedQuery(feedbackToken))
        RetrofitHelper.get(wrapper) // ignore result

        TrackingService.instance().clearCache() // fix when a user removed video from history and then play it immediately
    }

    fun getReasons(feedbackToken: String?): FeedbackReasons {
        val wrapper: Call<FeedbackResponse> =
            mFeedbackApi.setNotInterested(FeedbackApiHelper.getNotInterestedQuery(feedbackToken))
        val feedbackResponse: FeedbackResponse? = RetrofitHelper.get(wrapper)

        return getFeedbackReasons(feedbackResponse)
    }

    companion object {
        private var sInstance: FeedbackService? = null

        @JvmStatic
        fun instance(): FeedbackService {
            if (sInstance == null) {
                sInstance = FeedbackService()
            }

            return sInstance!!
        }

        private fun getFeedbackReasons(feedbackResponse: FeedbackResponse?): FeedbackReasons {
            val reasons = feedbackResponse?.getReasons()

            if (feedbackResponse == null || reasons == null || reasons.isEmpty()) {
                return emptyReasons()
            }

            val feedbackItems: List<FeedbackItem> = getFeedbackItems(reasons)

            return object : FeedbackReasons {
                override val title: String? get() = feedbackResponse.getTitle()

                override val items: List<FeedbackItem>? get() = feedbackItems
            }
        }

        private fun getFeedbackItems(reasons: List<FeedbackReason>): List<FeedbackItem> {
            val feedbackItems: MutableList<FeedbackItem> = ArrayList()

            for (reason in reasons) {
                feedbackItems.add(object : FeedbackItem {
                    override val title: String? get() = reason.getTitle()

                    override val token: String? get() = reason.getToken()
                })
            }

            return feedbackItems
        }

        private fun emptyReasons(): FeedbackReasons {
            return object : FeedbackReasons {
                override val title: String? get() = null

                override val items: List<FeedbackItem>? get() = null
            }
        }
    }
}
