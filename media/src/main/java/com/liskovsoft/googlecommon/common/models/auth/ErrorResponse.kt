package com.liskovsoft.googlecommon.common.models.auth

import com.liskovsoft.googlecommon.common.converters.jsonpath.JsonPath

open class ErrorResponse {
    @JsonPath("$.error")
    private var mError: String? = null

    @JsonPath("$.error_description")
    private var mErrorDescription: String? = null

    fun getError(): String? = mError

    fun getErrorDescription(): String? = mErrorDescription
}
