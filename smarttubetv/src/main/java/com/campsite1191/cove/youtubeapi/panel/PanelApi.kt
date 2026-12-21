package com.campsite1191.cove.youtubeapi.panel

import com.campsite1191.cove.googlecommon.common.converters.gson.WithGson
import com.campsite1191.cove.googlecommon.common.helpers.DefaultHeaders
import com.campsite1191.cove.youtubeapi.panel.gen.PanelResult
import retrofit2.Call
import retrofit2.http.Body
import retrofit2.http.Headers
import retrofit2.http.POST

@WithGson
internal interface PanelApi {
    @Headers(
        "Content-Type: application/json",
        "User-Agent: " + DefaultHeaders.USER_AGENT_TV,
        "Referer: https://www.youtube.com/tv"
    )
    @POST("https://www.youtube.com/youtubei/v1/get_panel")
    fun getPanel(@Body panelQuery: String): Call<PanelResult?>
}