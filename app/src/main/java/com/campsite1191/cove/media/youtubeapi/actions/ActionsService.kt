package com.campsite1191.cove.media.youtubeapi.actions

import android.util.Log
import com.campsite1191.cove.media.googlecommon.common.helpers.RetrofitHelper
import com.campsite1191.cove.media.youtubeapi.actions.models.ActionResult
import com.campsite1191.cove.media.youtubeapi.browse.v1.BrowseService
import retrofit2.Call

open class ActionsService {
    private val mActionsApi: ActionsApi = RetrofitHelper.create(ActionsApi::class.java)

    open fun setLike(videoId: String?) {
        rate(mActionsApi.setLike(ActionsApiHelper.getLikeActionQuery(videoId)))
    }

    open fun removeLike(videoId: String?) {
        rate(mActionsApi.removeLike(ActionsApiHelper.getLikeActionQuery(videoId)))
    }

    open fun setDislike(videoId: String?) {
        rate(mActionsApi.setDislike(ActionsApiHelper.getLikeActionQuery(videoId)))
    }

    /**
     * With like/removelike, which clears either rating: YouTube has no like/removedislike (HTTP 404), and the dislike stayed
     */
    open fun removeDislike(videoId: String?) {
        rate(mActionsApi.removeLike(ActionsApiHelper.getLikeActionQuery(videoId)))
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
            mActionsApi.subscribe(ActionsApiHelper.getSubscribeActionQuery(channelId, params))

        RetrofitHelper.get(wrapper) // ignore result
    }

    open fun unsubscribe(channelId: String?) {
        if (channelId == null) {
            Log.e(TAG, "Can't unsubscribe: ChannelId is null")
            return
        }

        val wrapper: Call<ActionResult> =
            mActionsApi.unsubscribe(ActionsApiHelper.getSubscribeActionQuery(channelId, null))

        RetrofitHelper.get(wrapper) // ignore result
    }

    fun pauseWatchHistory() {
        val wrapper: Call<Void> = mActionsApi.pauseWatchHistory(ActionsApiHelper.getEmptyQuery())
        RetrofitHelper.get(wrapper)
    }

    fun resumeWatchHistory() {
        val wrapper: Call<Void> = mActionsApi.resumeWatchHistory(ActionsApiHelper.getEmptyQuery())
        RetrofitHelper.get(wrapper)
    }

    fun clearWatchHistory() {
        val wrapper: Call<Void> = mActionsApi.clearWatchHistory(ActionsApiHelper.getEmptyQuery())
        RetrofitHelper.get(wrapper)
    }

    fun clearSearchHistory() {
        // Empty start suggestions fix: use anonymous search
        // boolean skipAuth = getBrowseService().getSuggestToken() == null;

        val wrapper: Call<Void> = mActionsApi.clearSearchHistory(ActionsApiHelper.getEmptyQuery())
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

        private fun getBrowseService(): BrowseService {
            return BrowseService.instance()
        }
    }
}
