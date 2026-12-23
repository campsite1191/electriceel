package com.campsite1191.cove.media.googlecommon.common.converters.querystring.converter

import com.campsite1191.cove.media.googlecommon.common.converters.json.APP_JSON
import com.campsite1191.cove.media.googlecommon.common.converters.json.JSON_MEDIA_TYPE
import okhttp3.ResponseBody
import retrofit2.Converter
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import java.lang.reflect.Type

class QueryStringConverterFactory private constructor(private val delegateFactory: Converter.Factory) : Converter.Factory() {
    override fun responseBodyConverter(
        type: Type,
        annotations: Array<out Annotation>,
        retrofit: Retrofit
    ): Converter<ResponseBody, *> {
        val delegate = requireNotNull(delegateFactory.responseBodyConverter(type, annotations, retrofit))
        @Suppress("UNCHECKED_CAST")
        return QueryStringResponseBodyConverter(delegate as Converter<ResponseBody, Any?>)
    }

    companion object {
        fun create(): QueryStringConverterFactory =
            QueryStringConverterFactory(APP_JSON.asConverterFactory(JSON_MEDIA_TYPE))
    }
}
