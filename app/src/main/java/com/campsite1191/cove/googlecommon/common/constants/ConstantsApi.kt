package com.campsite1191.cove.googlecommon.common.constants

import com.campsite1191.cove.googlecommon.common.constants.data.ConstantsResult
import com.campsite1191.cove.googlecommon.common.converters.gson.WithGson
import retrofit2.Call
import retrofit2.http.GET

@WithGson
internal interface ConstantsApi {
    @GET("https://github.com/yuliskov/SmartTube/releases/download/latest/constants.json")
    fun getConstants(): Call<ConstantsResult?>
}