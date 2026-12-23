package com.campsite1191.cove.media.googlecommon.common.converters.querystring.converter

import com.campsite1191.cove.media.googlecommon.common.converters.json.JSON_MEDIA_TYPE
import com.campsite1191.cove.media.youtubeapi.common.helpers.AppConstants
import com.campsite1191.cove.util.querystringparser.UrlQueryStringFactory
import okhttp3.ResponseBody
import okhttp3.ResponseBody.Companion.toResponseBody
import retrofit2.Converter

internal class QueryStringResponseBodyConverter<T>(
    private val delegate: Converter<ResponseBody, T>
) : Converter<ResponseBody, T> {
    override fun convert(value: ResponseBody): T {
        try {
            val queryString = UrlQueryStringFactory.parse(value.byteStream())
            val content = requireNotNull(queryString.get(AppConstants.VIDEO_INFO_JSON_CONTENT_PARAM))
            return requireNotNull(delegate.convert(content.toResponseBody(JSON_MEDIA_TYPE)))
        } finally {
            value.close()
        }
    }
}
