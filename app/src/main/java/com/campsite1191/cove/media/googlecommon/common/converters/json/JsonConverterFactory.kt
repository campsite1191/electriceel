package com.campsite1191.cove.media.googlecommon.common.converters.json

import okhttp3.RequestBody
import okhttp3.ResponseBody
import retrofit2.Converter
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import java.lang.reflect.Type

/**
 * Reads and writes JSON with kotlinx.serialization. Raw JSON payloads use [RequestBody], which Retrofit sends through its
 * built-in converter unchanged; typed request and response bodies use kotlinx.serialization.
 */
class JsonConverterFactory private constructor() : Converter.Factory() {
    private val json: Converter.Factory = APP_JSON.asConverterFactory(JSON_MEDIA_TYPE)

    override fun responseBodyConverter(
        type: Type,
        annotations: Array<out Annotation>,
        retrofit: Retrofit
    ): Converter<ResponseBody, *> =
        requireNotNull(json.responseBodyConverter(type, annotations, retrofit))

    override fun requestBodyConverter(
        type: Type,
        parameterAnnotations: Array<out Annotation>,
        methodAnnotations: Array<out Annotation>,
        retrofit: Retrofit
    ): Converter<*, RequestBody> =
        requireNotNull(json.requestBodyConverter(type, parameterAnnotations, methodAnnotations, retrofit))

    companion object {
        /**
         * Create an instance using kotlinx.serialization for conversion.
         */
        @JvmStatic
        fun create(): JsonConverterFactory = JsonConverterFactory()
    }
}
