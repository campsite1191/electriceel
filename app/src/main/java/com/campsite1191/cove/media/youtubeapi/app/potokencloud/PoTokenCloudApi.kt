package com.campsite1191.cove.media.youtubeapi.app.potokencloud

import com.campsite1191.cove.media.googlecommon.common.converters.json.WithJson
import com.campsite1191.cove.media.youtubeapi.app.potoken.PoTokenService
import retrofit2.Call
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Headers
import retrofit2.http.POST
import retrofit2.http.Query
import retrofit2.http.Url

@WithJson
internal interface PoTokenCloudApi {
    @GET
    fun getPoToken(@Url url: String, @Query("visitorData") visitorData: String? = null): Call<PoTokenResponse?>?

    // /health-check
    @GET
    fun healthCheck(@Url url: String): Call<Void>

    // /part1
    @GET
    fun getPoTokenPart1(@Url url: String): Call<PoTokenPart1Response?>?

    // /part2
    @Headers("Content-Type: application/json")
    @POST
    fun getPoTokenPart2(@Url url: String, @Body poTokenPart2Query: PoTokenService.BotGuardResult): Call<PoTokenResponse?>?
}
