package com.campsite1191.cove.media.googlecommon.common.converters.jsonpath.converter

import com.jayway.jsonpath.Configuration
import com.jayway.jsonpath.JsonPath
import com.jayway.jsonpath.ParseContext
import com.jayway.jsonpath.spi.json.JsonSmartJsonProvider
import com.jayway.jsonpath.spi.mapper.JsonSmartMappingProvider
import com.campsite1191.cove.media.googlecommon.common.converters.jsonpath.typeadapter.JsonPathSkipTypeAdapter
import com.campsite1191.cove.media.googlecommon.common.converters.jsonpath.typeadapter.JsonPathTypeAdapter
import okhttp3.RequestBody
import okhttp3.ResponseBody
import retrofit2.Converter
import retrofit2.Retrofit
import java.lang.reflect.Type

class JsonPathSkipConverterFactory private constructor(private val mParser: ParseContext) : Converter.Factory() {
    override fun responseBodyConverter(
        type: Type,
        annotations: Array<out Annotation>?,
        retrofit: Retrofit?
    ): Converter<ResponseBody, *> {
        return JsonPathResponseBodyConverter(JsonPathSkipTypeAdapter<Any>(mParser, type))
    }

    override fun requestBodyConverter(
        type: Type,
        parameterAnnotations: Array<out Annotation>?,
        methodAnnotations: Array<out Annotation>?,
        retrofit: Retrofit?
    ): Converter<*, RequestBody> {
        return JsonPathRequestBodyConverter(JsonPathSkipTypeAdapter<Any>(mParser, type))
    }

    companion object {
        @JvmStatic
        fun create(): JsonPathSkipConverterFactory {
            val conf = Configuration
                .builder()
                .mappingProvider(JsonSmartMappingProvider())
                .jsonProvider(JsonSmartJsonProvider())
                .build()

            val parser = JsonPath.using(conf)

            return create(parser)
        }

        private fun create(parser: ParseContext?): JsonPathSkipConverterFactory {
            if (parser == null) {
                throw NullPointerException("Improper initialization of converter factory")
            }

            return JsonPathSkipConverterFactory(parser)
        }
    }
}
