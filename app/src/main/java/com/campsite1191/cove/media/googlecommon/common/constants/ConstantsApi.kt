package com.campsite1191.cove.media.googlecommon.common.constants

import com.campsite1191.cove.media.googlecommon.common.constants.data.ConstantsResult
import com.campsite1191.cove.media.googlecommon.common.converters.json.WithJson
import retrofit2.Call
import retrofit2.http.GET

@WithJson
internal interface ConstantsApi {
    @GET("https://github.com/yuliskov/SmartTube/releases/download/latest/constants.json")
    fun getConstants(): Call<ConstantsResult?>
}
