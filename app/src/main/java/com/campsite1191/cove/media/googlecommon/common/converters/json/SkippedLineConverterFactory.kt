package com.campsite1191.cove.media.googlecommon.common.converters.json

import okhttp3.ResponseBody
import okhttp3.ResponseBody.Companion.toResponseBody
import retrofit2.Converter
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import java.lang.reflect.Type

/** Reads the JSON on the lines after a non-JSON first line. */
class SkippedLineConverterFactory private constructor(private val delegateFactory: Converter.Factory) : Converter.Factory() {
    override fun responseBodyConverter(
        type: Type,
        annotations: Array<out Annotation>,
        retrofit: Retrofit
    ): Converter<ResponseBody, *> {
        val delegate = requireNotNull(delegateFactory.responseBodyConverter(type, annotations, retrofit))
        @Suppress("UNCHECKED_CAST")
        return SkippedLineResponseBodyConverter(delegate as Converter<ResponseBody, Any?>)
    }

    companion object {
        fun create(): SkippedLineConverterFactory =
            SkippedLineConverterFactory(APP_JSON.asConverterFactory(JSON_MEDIA_TYPE))
    }
}

internal class SkippedLineResponseBodyConverter<T>(
    private val delegate: Converter<ResponseBody, T>
) : Converter<ResponseBody, T> {
    override fun convert(value: ResponseBody): T {
        try {
            val json = value.string().substringAfter('\n', "")
            return requireNotNull(delegate.convert(json.toResponseBody(JSON_MEDIA_TYPE)))
        } finally {
            value.close()
        }
    }
}
