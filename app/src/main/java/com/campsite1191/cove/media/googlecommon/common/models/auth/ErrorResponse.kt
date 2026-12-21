package com.campsite1191.cove.media.googlecommon.common.models.auth

import com.campsite1191.cove.media.googlecommon.common.converters.jsonpath.JsonPath

open class ErrorResponse {
    @JsonPath("$.error")
    private var mError: String? = null

    @JsonPath("$.error_description")
    private var mErrorDescription: String? = null

    fun getError(): String? = mError

    fun getErrorDescription(): String? = mErrorDescription
}
