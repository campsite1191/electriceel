package com.campsite1191.cove.media.googlecommon.common.converters.regexp.converter

import com.campsite1191.cove.util.helpers.Helpers
import okhttp3.ResponseBody
import retrofit2.Converter

internal class RegExpResponseBodyConverter(
    private val parse: (String) -> Any?
) : Converter<ResponseBody, Any?> {
    override fun convert(value: ResponseBody): Any? {
        return value.use { body ->
            Helpers.toString(body.byteStream())?.let(parse)
        }
    }
}
