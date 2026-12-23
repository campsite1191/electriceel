package com.campsite1191.cove.media.googlecommon.common.converters.json

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okhttp3.ResponseBody
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.Call
import retrofit2.Converter
import retrofit2.Retrofit
import retrofit2.http.Body
import retrofit2.http.POST

class JsonConverterFactoryTest {
    private val retrofit = Retrofit.Builder().baseUrl("https://example.com/").build()
    private val factory = JsonConverterFactory.create()

    @Test
    fun stringsAreEncodedAsJsonValuesWithoutARawJsonSpecialCase() {
        @Suppress("UNCHECKED_CAST")
        val converter = factory.requestBodyConverter(String::class.java, emptyArray(), emptyArray(), retrofit)
            as Converter<String, RequestBody>

        val body = requireNotNull(converter.convert("""{"browseId":"default"}"""))

        assertEquals("application/json; charset=UTF-8", body.contentType().toString())
        assertEquals("\"{\\\"browseId\\\":\\\"default\\\"}\"", body.text())
    }

    @Test
    fun requestBodiesAreSentVerbatimByRetrofit() {
        val rawJson = """{"browseId":"default"}"""
        var captured: String? = null
        val client = OkHttpClient.Builder()
            .addInterceptor { chain ->
                val request = chain.request()
                captured = request.body?.let { body ->
                    Buffer().also { body.writeTo(it) }.readUtf8()
                }
                Response.Builder()
                    .request(request)
                    .protocol(Protocol.HTTP_1_1)
                    .code(200)
                    .message("OK")
                    .body("{}".toResponseBody("application/json".toMediaType()))
                    .build()
            }
            .build()
        val service = Retrofit.Builder()
            .baseUrl("https://example.com/")
            .client(client)
            .addConverterFactory(factory)
            .build()
            .create(RawJsonService::class.java)

        val response = service.post(rawJson.toRequestBody("application/json; charset=UTF-8".toMediaType())).execute()

        assertTrue(response.isSuccessful)
        assertEquals(rawJson, captured)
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

        val response = requireNotNull(
            responseConverter.convert(
                """{"error":"bad","error_description":"denied"}""".toResponseBody("application/json".toMediaType())
            )
        )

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

private interface RawJsonService {
    @POST("payload")
    fun post(@Body body: RequestBody): Call<ResponseBody>
}
