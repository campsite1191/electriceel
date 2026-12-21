package com.campsite1191.cove.media.youtubeapi.browse.v1.models.guide

import com.campsite1191.cove.media.googlecommon.common.converters.jsonpath.JsonPath

class TrackingParam {
    @JsonPath("$.service")
    private var mService: String? = null

    @JsonPath("$.params")
    private var mParams: List<Param>? = null

    fun getService(): String? = mService

    fun getParams(): List<Param>? = mParams

    class Param {
        @JsonPath("$.key")
        private var mKey: String? = null

        @JsonPath("$.value")
        private var mValue: String? = null

        fun getKey(): String? = mKey

        fun getValue(): String? = mValue

        companion object {
            const val KEY_E = "e"
            const val KEY_LOGGED_IN = "logged_in"
            const val KEY_SUGGESTXP = "sugexp"
            const val KEY_SUGGEST_TOKEN = "suggest_token"
        }
    }

    companion object {
        const val SERVICE_GFEEDBACK = "GFEEDBACK"
        const val SERVICE_SUGGEST = "SUGGEST"
    }
}
