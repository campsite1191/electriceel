package com.campsite1191.cove.media.googlecommon.common.converters.regexp.converter

import com.campsite1191.cove.media.googlecommon.common.converters.regexp.typeadapter.RegExpTypeAdapter
import okhttp3.ResponseBody
import retrofit2.Converter

internal class RegExpResponseBodyConverter<T> internal constructor(private val mAdapter: RegExpTypeAdapter<T>) : Converter<ResponseBody, T> {
    override fun convert(value: ResponseBody): T {
        try {
            return mAdapter.read(value.byteStream())
        } finally {
            value.close()
        }
    }
}
