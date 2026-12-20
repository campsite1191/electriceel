package com.liskovsoft.googlecommon.common.converters.querystring.converter

import com.liskovsoft.sharedutils.helpers.Helpers
import com.liskovsoft.sharedutils.querystringparser.UrlQueryStringFactory
import com.liskovsoft.youtubeapi.common.helpers.AppConstants
import com.liskovsoft.googlecommon.common.converters.jsonpath.typeadapter.JsonPathTypeAdapter
import okhttp3.ResponseBody
import retrofit2.Converter

internal class QueryStringResponseBodyConverter<T> internal constructor(private val mAdapter: JsonPathTypeAdapter<T>) : Converter<ResponseBody, T> {
    override fun convert(value: ResponseBody): T {
        try {
            val queryString = UrlQueryStringFactory.parse(value.byteStream())
            return mAdapter.read(Helpers.toStream(queryString.get(AppConstants.VIDEO_INFO_JSON_CONTENT_PARAM))!!)
        } finally {
            value.close()
        }
    }
}
