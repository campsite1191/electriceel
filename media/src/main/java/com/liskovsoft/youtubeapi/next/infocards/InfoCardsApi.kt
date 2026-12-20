package com.liskovsoft.youtubeapi.next.infocards

import com.liskovsoft.googlecommon.common.converters.jsonpath.WithJsonPath
import retrofit2.Call
import retrofit2.http.Body
import retrofit2.http.Header
import retrofit2.http.Headers
import retrofit2.http.POST

/**
 * The info cards of a video, in the web client's watch next response (the TV client's has none)
 */
@WithJsonPath
interface InfoCardsApi {
    @Headers("Content-Type: application/json")
    @POST("https://www.youtube.com/youtubei/v1/next")
    fun getInfoCards(
        @Body query: String?, @Header("User-Agent") userAgent: String?,
        @Header("X-Youtube-Client-Name") clientName: String?, @Header("X-Youtube-Client-Version") clientVersion: String?
    ): Call<InfoCardsResult>
}
