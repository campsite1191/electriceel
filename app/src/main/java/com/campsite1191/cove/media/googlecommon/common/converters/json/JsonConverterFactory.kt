package com.campsite1191.cove.media.googlecommon.common.converters.json

import com.campsite1191.cove.media.youtubeapi.videoinfo.V2.FetchStages
import java.lang.reflect.Type
import kotlin.math.roundToLong
import okhttp3.RequestBody
import okhttp3.ResponseBody
import okhttp3.ResponseBody.Companion.toResponseBody
import retrofit2.Converter
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory

/** Reads and writes JSON with kotlinx.serialization. */
class JsonConverterFactory private constructor() : Converter.Factory() {
    private val json: Converter.Factory = APP_JSON.asConverterFactory(JSON_MEDIA_TYPE)

    override fun responseBodyConverter(
        type: Type,
        annotations: Array<out Annotation>,
        retrofit: Retrofit
    ): Converter<ResponseBody, *> {
        val delegate = requireNotNull(json.responseBodyConverter(type, annotations, retrofit))
        @Suppress("UNCHECKED_CAST")
        return StagedJsonResponseBodyConverter(delegate as Converter<ResponseBody, Any?>)
    }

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

/** Reads the JSON response in a body stage and decodes it in a parse stage of its own. */
internal class StagedJsonResponseBodyConverter<T>(
    private val delegate: Converter<ResponseBody, T>
) : Converter<ResponseBody, T> {
    override fun convert(value: ResponseBody): T {
        val bodySpan = FetchStages.begin(STAGE_BODY)
        var read: String? = null
        try {
            read = value.string()
        } finally {
            // Read into a string first so the body stage ends before decoding starts.
            bodySpan.end(if (read != null) FetchStages.formatBytes(read.length.toLong()) else null)
        }
        val json = requireNotNull(read)

        val parseSpan = FetchStages.begin(STAGE_PARSE)
        val started = System.nanoTime()
        try {
            return requireNotNull(delegate.convert(json.toResponseBody(JSON_MEDIA_TYPE)))
        } finally {
            parseSpan.end("document ${((System.nanoTime() - started) / 1_000_000.0).roundToLong()} ms")
        }
    }

    companion object {
        private const val STAGE_BODY = "body"
        private const val STAGE_PARSE = "parse"
    }
}
