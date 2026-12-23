package com.campsite1191.cove.media.youtubeapi.next.v2.mock

import co.infinum.retromock.Retromock
import com.campsite1191.cove.media.googlecommon.common.converters.json.JsonConverterFactory
import com.campsite1191.cove.media.googlecommon.common.helpers.RetrofitHelper
import com.campsite1191.cove.util.TestHelpers

object MockUtils {
    fun <T> mockWithJson(clazz: Class<T>): T {
        val builder = Retromock.Builder()
        val retrofit = builder.retrofit(RetrofitHelper.buildRetrofit(JsonConverterFactory.create()))
        val defaultBodyFactory = retrofit.defaultBodyFactory { TestHelpers.openResource(it) }
        val build = defaultBodyFactory.build()

        return build.create(clazz)
    }
}
