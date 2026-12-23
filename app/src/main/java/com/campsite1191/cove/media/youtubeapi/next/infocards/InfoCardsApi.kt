package com.campsite1191.cove.media.youtubeapi.next.infocards

import com.campsite1191.cove.media.googlecommon.common.converters.json.WithJson
import com.campsite1191.cove.media.youtubeapi.common.helpers.InnertubeRequest
import retrofit2.Call
import retrofit2.http.Body
import retrofit2.http.Header
import retrofit2.http.Headers
import retrofit2.http.POST

/**
 * The info cards of a video, in the web client's watch next response (the TV client's has none)
 */
@WithJson
interface InfoCardsApi {
    @Headers("Content-Type: application/json")
    @POST("https://www.youtube.com/youtubei/v1/next")
    fun getInfoCards(
        @Body query: InnertubeRequest,
        @Header("User-Agent") userAgent: String?,
        @Header("X-Youtube-Client-Name") clientName: String?,
        @Header("X-Youtube-Client-Version") clientVersion: String?
    ): Call<InfoCardsResult>
}
