package com.campsite1191.cove.media.googlecommon.common.converters.json

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody
import okhttp3.ResponseBody
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import org.junit.Assert.assertEquals
import org.junit.Test
import retrofit2.Converter
import retrofit2.Retrofit

class JsonConverterFactoryTest {
    private val retrofit = Retrofit.Builder().baseUrl("https://example.com/").build()
    private val factory = JsonConverterFactory.create()

    @Test
    fun aStringBodyIsWrittenAsRawJson() {
        @Suppress("UNCHECKED_CAST")
        val converter = factory.requestBodyConverter(String::class.java, emptyArray(), emptyArray(), retrofit)
            as Converter<String, RequestBody>

        val body = requireNotNull(converter.convert("""{"browseId":"default"}"""))

        assertEquals("application/json; charset=UTF-8", body.contentType().toString())
        assertEquals("""{"browseId":"default"}""", body.text())
    }

    @Test
    fun typedBodiesAndResponsesUseKotlinxSerialization() {
        @Suppress("UNCHECKED_CAST")
        val requestConverter = factory.requestBodyConverter(ConverterPayload::class.java, emptyArray(), emptyArray(), retrofit)
            as Converter<ConverterPayload, RequestBody>

        val body = requireNotNull(requestConverter.convert(ConverterPayload("bad", "denied")))

        assertEquals("""{"error":"bad","error_description":"denied"}""", body.text())

        @Suppress("UNCHECKED_CAST")
        val responseConverter = factory.responseBodyConverter(ConverterPayload::class.java, emptyArray(), retrofit)
            as Converter<ResponseBody, ConverterPayload>

        val response = requireNotNull(responseConverter.convert(
            """{"error":"bad","error_description":"denied"}""".toResponseBody("application/json".toMediaType())
        ))

        assertEquals(ConverterPayload("bad", "denied"), response)
    }

    private fun RequestBody.text(): String {
        val buffer = Buffer()
        writeTo(buffer)
        return buffer.readUtf8()
    }
}

@Serializable
data class ConverterPayload(
    val error: String,
    @SerialName("error_description") val description: String
)
