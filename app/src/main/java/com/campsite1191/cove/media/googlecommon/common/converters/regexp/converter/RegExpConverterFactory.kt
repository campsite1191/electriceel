package com.campsite1191.cove.media.googlecommon.common.converters.regexp.converter

import java.lang.reflect.Type
import okhttp3.RequestBody
import okhttp3.ResponseBody
import retrofit2.Converter
import retrofit2.Retrofit

class RegExpConverterFactory private constructor() : Converter.Factory() {
    override fun responseBodyConverter(
        type: Type,
        annotations: Array<out Annotation>?,
        retrofit: Retrofit?
    ): Converter<ResponseBody, *>? {
        val responseClass = type as? Class<*> ?: return null
        val parser = RegExpResponseParsers.parser(responseClass) ?: return null

        return RegExpResponseBodyConverter(parser)
    }

    override fun requestBodyConverter(
        type: Type,
        parameterAnnotations: Array<out Annotation>?,
        methodAnnotations: Array<out Annotation>?,
        retrofit: Retrofit?
    ): Converter<*, RequestBody>? {
        // Regexp endpoints only fetch text; they never send a request body.
        return null
    }

    companion object {
        @JvmStatic
        fun create(): RegExpConverterFactory = RegExpConverterFactory()
    }
}
