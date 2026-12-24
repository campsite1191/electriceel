package com.campsite1191.cove.media.youtubeapi.actions

import android.util.Log
import com.campsite1191.cove.media.googlecommon.common.helpers.RetrofitHelper
import com.campsite1191.cove.media.youtubeapi.actions.models.ActionResult
import retrofit2.Call

open class ActionsService {
    private val actionsApi: ActionsApi = RetrofitHelper.create(ActionsApi::class.java)

    open fun setLike(videoId: String?) {
        rate(actionsApi.setLike(ActionsApiHelper.getLikeActionQuery(videoId)))
    }

    open fun removeLike(videoId: String?) {
        rate(actionsApi.removeLike(ActionsApiHelper.getLikeActionQuery(videoId)))
    }

    open fun setDislike(videoId: String?) {
        rate(actionsApi.setDislike(ActionsApiHelper.getLikeActionQuery(videoId)))
    }

    /**
     * With like/removelike, which clears either rating: YouTube has no like/removedislike (HTTP 404), and the dislike stayed
     */
    open fun removeDislike(videoId: String?) {
        rate(actionsApi.removeLike(ActionsApiHelper.getLikeActionQuery(videoId)))
    }

    /**
     * params needed for mobile notifications
     */
    open fun subscribe(channelId: String?, params: String?) {
        if (channelId == null) {
            Log.e(TAG, "Can't subscribe: ChannelId is null")
            return
        }

        val wrapper: Call<ActionResult> =
            actionsApi.subscribe(ActionsApiHelper.getSubscribeActionQuery(channelId, params))

        RetrofitHelper.get(wrapper) // ignore result
    }

    open fun unsubscribe(channelId: String?) {
        if (channelId == null) {
            Log.e(TAG, "Can't unsubscribe: ChannelId is null")
            return
        }

        val wrapper: Call<ActionResult> =
            actionsApi.unsubscribe(ActionsApiHelper.getSubscribeActionQuery(channelId, null))

        RetrofitHelper.get(wrapper) // ignore result
    }

    fun pauseWatchHistory() {
        val wrapper: Call<Void> = actionsApi.pauseWatchHistory(ActionsApiHelper.getEmptyQuery())
        RetrofitHelper.get(wrapper)
    }

    fun resumeWatchHistory() {
        val wrapper: Call<Void> = actionsApi.resumeWatchHistory(ActionsApiHelper.getEmptyQuery())
        RetrofitHelper.get(wrapper)
    }

    fun clearWatchHistory() {
        val wrapper: Call<Void> = actionsApi.clearWatchHistory(ActionsApiHelper.getEmptyQuery())
        RetrofitHelper.get(wrapper)
    }

    fun clearSearchHistory() {
        val wrapper: Call<Void> = actionsApi.clearSearchHistory(ActionsApiHelper.getEmptyQuery())
        RetrofitHelper.get(wrapper)
    }

    companion object {
        private val TAG = ActionsService::class.java.simpleName

        /**
         * Throws when YouTube refused the rating or never got it, so that a lost rating isn't taken for a saved one
         */
        private fun rate(wrapper: Call<ActionResult>) {
            RetrofitHelper.getWithErrorsStrict(wrapper)
        }
    }
}
