package com.campsite1191.cove.media.youtubeapi.next.infocards

import com.campsite1191.cove.media.googlecommon.common.helpers.NextExchanges
import com.campsite1191.cove.media.googlecommon.common.helpers.RetrofitHelper
import com.campsite1191.cove.media.youtubeapi.common.helpers.AppClient
import com.campsite1191.cove.media.youtubeapi.common.helpers.PostDataType
import com.campsite1191.cove.media.youtubeapi.common.helpers.QueryBuilder
import retrofit2.Call

/**
 * The info cards of a video, asked of the web client: the TV client's watch next response and its player response have none, and the
 * web client's player response has only a teaser for the corrections (seen 2026-11-16).
 */
class InfoCardsService private constructor() {
    private val mInfoCardsApi: InfoCardsApi = RetrofitHelper.create(InfoCardsApi::class.java)

    /**
     * Asked without the account: the cards are the same for everyone. Empty when the video has none or the request fails.
     */
    fun getInfoCards(videoId: String?): List<InfoCard> {
        val query = QueryBuilder(CLIENT)
            .setType(PostDataType.Browse)
            .setVideoId(videoId)
            .build()
        val wrapper: Call<InfoCardsResult> = mInfoCardsApi.getInfoCards(
            query,
            CLIENT.userAgent,
            CLIENT.innerTubeName,
            CLIENT.clientVersion
        )
        val result: InfoCardsResult?

        try {
            result = NextExchanges.purpose(NextExchanges.PURPOSE_INFO_CARDS, videoId) { RetrofitHelper.get(wrapper, false) }
        } catch (e: RuntimeException) {
            throw e
        } catch (e: Exception) {
            throw IllegalStateException(e)
        }

        return result?.getCards() ?: ArrayList()
    }

    companion object {
        private val CLIENT: AppClient = AppClient.WEB_DUMMY
        private var sInstance: InfoCardsService? = null

        fun instance(): InfoCardsService {
            if (sInstance == null) {
                sInstance = InfoCardsService()
            }

            return sInstance!!
        }
    }
}
