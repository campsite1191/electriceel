package com.campsite1191.cove.media.googlecommon.common.converters.querystring.converter

import com.campsite1191.cove.media.googlecommon.common.converters.jsonpath.typeadapter.JsonPathTypeAdapter
import okhttp3.MediaType
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody
import retrofit2.Converter
import retrofit2.internal.EverythingIsNonNull

class QueryStringRequestBodyConverter<T> constructor(private val mAdapter: JsonPathTypeAdapter<T>) : Converter<T, RequestBody> {
    @EverythingIsNonNull
    override fun convert(value: T): RequestBody {
        return RequestBody.create(MEDIA_TYPE, value!!.toString())
    }

    companion object {
        private val MEDIA_TYPE: MediaType = "application/json; charset=UTF-8".toMediaType()
    }
}
