package com.campsite1191.cove.media.googlecommon.common.converters.json

import kotlinx.serialization.KSerializer
import kotlinx.serialization.encodeToString
import okhttp3.MediaType
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody
import retrofit2.Converter
import java.io.IOException

internal class JsonRequestBodyConverter<T>(
    private val serializer: KSerializer<T>
) : Converter<T, RequestBody> {
    @Throws(IOException::class)
    override fun convert(value: T): RequestBody {
        // A String body is already JSON, as the Gson converter accepted
        val json = if (value is String) value else APP_JSON.encodeToString(serializer, value)
        return RequestBody.create(MEDIA_TYPE, json)
    }

    companion object {
        private val MEDIA_TYPE: MediaType = "application/json; charset=UTF-8".toMediaType()
    }
}
