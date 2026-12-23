package com.campsite1191.cove.media.youtubeapi.aislist

import com.campsite1191.cove.media.googlecommon.common.converters.json.WithJson
import okhttp3.ResponseBody
import retrofit2.Call
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST

@WithJson
internal interface AiSListApi {
    @GET(AiSListApiHelper.BLOCKLIST_URL)
    fun getBlocklist(): Call<ResponseBody?>?

    @GET(AiSListApiHelper.WARNLIST_URL)
    fun getWarnlist(): Call<ResponseBody?>?

    /**
     * @param report the channel being reported, see [AiSListService.createReportRequest]
     */
    @POST(AiSListApiHelper.REPORT_URL)
    fun reportChannel(@Body report: AiSListService.ReportRequest): Call<ResponseBody?>?
}
