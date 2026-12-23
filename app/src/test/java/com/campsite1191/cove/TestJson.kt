package com.campsite1191.cove

import com.campsite1191.cove.media.googlecommon.common.converters.json.JsonConverterFactory
import okhttp3.ResponseBody.Companion.toResponseBody
import retrofit2.Retrofit
import java.io.ByteArrayInputStream
import java.io.InputStream

/** Decodes the JSON test fixtures through the production JSON converter. */
object TestJson {
    private val converterFactory = JsonConverterFactory.create()
    private val retrofit = Retrofit.Builder().baseUrl("https://www.youtube.com").build()

    @JvmStatic
    fun <T> read(type: Class<T>, stream: InputStream): T = convert(type, stream)

    @JvmStatic
    fun <T> readJson(type: Class<T>, json: String): T = convert(type, ByteArrayInputStream(json.toByteArray(Charsets.UTF_8)))

    @Suppress("UNCHECKED_CAST")
    private fun <T> convert(type: Class<T>, stream: InputStream): T {
        val converter = converterFactory.responseBodyConverter(type, emptyArray(), retrofit)
        return converter.convert(stream.readBytes().toResponseBody()) as T
    }
}
