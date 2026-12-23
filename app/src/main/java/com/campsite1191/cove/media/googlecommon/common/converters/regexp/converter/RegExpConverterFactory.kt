package com.campsite1191.cove.media.googlecommon.common.converters.regexp.converter

import com.campsite1191.cove.media.googlecommon.common.converters.regexp.typeadapter.RegExpTypeAdapter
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
    ): Converter<ResponseBody, *> {
        return RegExpResponseBodyConverter(RegExpTypeAdapter<Any>(type))
    }

    override fun requestBodyConverter(
        type: Type,
        parameterAnnotations: Array<out Annotation>?,
        methodAnnotations: Array<out Annotation>?,
        retrofit: Retrofit?
    ): Converter<*, RequestBody> {
        return RegExpRequestBodyConverter(RegExpTypeAdapter<Any>(type))
    }

    companion object {
        @JvmStatic
        fun create(): RegExpConverterFactory = RegExpConverterFactory()
    }
}
