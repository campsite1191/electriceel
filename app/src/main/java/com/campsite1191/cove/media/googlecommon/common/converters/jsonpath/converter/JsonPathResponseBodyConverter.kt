package com.campsite1191.cove.media.googlecommon.common.converters.jsonpath.converter

import com.campsite1191.cove.media.googlecommon.common.converters.jsonpath.typeadapter.JsonPathTypeAdapter
import okhttp3.ResponseBody
import retrofit2.Converter
import java.io.InputStream

class JsonPathResponseBodyConverter<T> internal constructor(private val mAdapter: JsonPathTypeAdapter<T>) : Converter<ResponseBody, T> {
    override fun convert(value: ResponseBody): T {
        try {
            return mAdapter.read(value.byteStream())
        } finally {
            value.close()
        }
    }

    fun convert(stream: InputStream): T {
        return mAdapter.read(stream)
    }
}
