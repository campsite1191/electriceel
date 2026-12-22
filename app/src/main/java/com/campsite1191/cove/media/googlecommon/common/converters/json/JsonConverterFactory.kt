package com.campsite1191.cove.media.googlecommon.common.converters.json

import okhttp3.MediaType
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.ResponseBody
import retrofit2.Converter
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import java.lang.reflect.Type

/**
 * Reads and writes JSON with kotlinx.serialization. Request bodies that are still assembled as JSON strings keep being sent
 * verbatim rather than being quoted.
 */
class JsonConverterFactory private constructor() : Converter.Factory() {
    private val json: Converter.Factory = APP_JSON.asConverterFactory(JSON_MEDIA_TYPE)
    private val rawJsonString: Converter<String, RequestBody> =
        Converter { value -> value.toRequestBody(JSON_MEDIA_TYPE) }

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
        if (type == String::class.java) rawJsonString
        else requireNotNull(json.requestBodyConverter(type, parameterAnnotations, methodAnnotations, retrofit))

    companion object {
        private val JSON_MEDIA_TYPE = "application/json; charset=UTF-8".toMediaType()

        /**
         * Create an instance using kotlinx.serialization for conversion.
         */
        @JvmStatic
        fun create(): JsonConverterFactory = JsonConverterFactory()
    }
}
