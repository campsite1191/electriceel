package com.campsite1191.cove.media.googlecommon.common.converters.json

import kotlinx.serialization.KSerializer
import kotlinx.serialization.decodeFromString
import okhttp3.ResponseBody
import retrofit2.Converter
import java.io.IOException

internal class JsonResponseBodyConverter<T>(
    private val serializer: KSerializer<T>
) : Converter<ResponseBody, T> {
    @Throws(IOException::class)
    override fun convert(value: ResponseBody): T {
        value.use {
            return APP_JSON.decodeFromString(serializer, it.string())
        }
    }
}
