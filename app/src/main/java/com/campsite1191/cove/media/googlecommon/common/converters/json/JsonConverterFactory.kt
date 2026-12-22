package com.campsite1191.cove.media.googlecommon.common.converters.json

import kotlinx.serialization.serializer
import okhttp3.RequestBody
import okhttp3.ResponseBody
import retrofit2.Converter
import retrofit2.Retrofit
import java.lang.reflect.Type

/**
 * A [Converter.Factory] which reads and writes JSON with kotlinx.serialization.
 */
class JsonConverterFactory private constructor() : Converter.Factory() {
    override fun responseBodyConverter(
        type: Type,
        annotations: Array<out Annotation>?,
        retrofit: Retrofit?
    ): Converter<ResponseBody, *> =
        JsonResponseBodyConverter<Any>(APP_JSON.serializersModule.serializer(type))

    override fun requestBodyConverter(
        type: Type,
        parameterAnnotations: Array<out Annotation>?,
        methodAnnotations: Array<out Annotation>?,
        retrofit: Retrofit?
    ): Converter<*, RequestBody> =
        JsonRequestBodyConverter<Any>(APP_JSON.serializersModule.serializer(type))

    companion object {
        /**
         * Create an instance using kotlinx.serialization for conversion.
         */
        @JvmStatic
        fun create(): JsonConverterFactory = JsonConverterFactory()
    }
}
