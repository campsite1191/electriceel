package com.campsite1191.cove.media.googlecommon.common.converters.regexp.converter

import com.campsite1191.cove.media.googlecommon.common.converters.regexp.typeadapter.RegExpTypeAdapter
import okhttp3.MediaType
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody
import retrofit2.Converter
import retrofit2.internal.EverythingIsNonNull

class RegExpRequestBodyConverter<T> constructor(private val adapter: RegExpTypeAdapter<T>) : Converter<T, RequestBody> {
    @EverythingIsNonNull
    override fun convert(value: T): RequestBody = RequestBody.create(MEDIA_TYPE, requireNotNull(value).toString())

    companion object {
        private val MEDIA_TYPE: MediaType = "text/plain; charset=UTF-8".toMediaType()
    }
}
