package com.campsite1191.cove.media.googlecommon.common.converters.querystring.converter

import com.campsite1191.cove.media.googlecommon.common.converters.json.JSON_MEDIA_TYPE
import com.campsite1191.cove.media.youtubeapi.common.helpers.AppConstants
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.ResponseBody
import okhttp3.ResponseBody.Companion.toResponseBody
import retrofit2.Converter

internal class QueryStringResponseBodyConverter<T>(
    private val delegate: Converter<ResponseBody, T>
) : Converter<ResponseBody, T> {
    override fun convert(value: ResponseBody): T {
        try {
            val body = value.string().trimStart('?')
            val queryString = "https://www.youtube.com/?$body".toHttpUrlOrNull()
            val content = requireNotNull(queryString?.queryParameter(AppConstants.VIDEO_INFO_JSON_CONTENT_PARAM))
            return requireNotNull(delegate.convert(content.toResponseBody(JSON_MEDIA_TYPE)))
        } finally {
            value.close()
        }
    }
}
