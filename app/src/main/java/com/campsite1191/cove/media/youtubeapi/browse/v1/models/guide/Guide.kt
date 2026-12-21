package com.campsite1191.cove.media.youtubeapi.browse.v1.models.guide

import com.campsite1191.cove.media.googlecommon.common.converters.jsonpath.JsonPath

class Guide {
    @JsonPath("$.items[*].guideSectionRenderer.items[*].guideEntryRenderer")
    private var mItems: List<GuideItem>? = null

    @JsonPath("$.responseContext.serviceTrackingParams[*]")
    private var mTrackingParams: List<TrackingParam>? = null

    private var mSuggestToken: String? = null

    fun getItems(): List<GuideItem>? = mItems

    fun getSuggestToken(): String? {
        val suggestToken = mSuggestToken
        if (suggestToken != null) {
            return suggestToken
        }

        val trackingParams = mTrackingParams
        if (trackingParams != null) {
            for (param in trackingParams) {
                if (TrackingParam.SERVICE_SUGGEST == param.getService()) {
                    val params = param.getParams()
                    if (params != null) {
                        for (innerParam in params) {
                            if (TrackingParam.Param.KEY_SUGGEST_TOKEN == innerParam.getKey()) {
                                mSuggestToken = innerParam.getValue()
                                break
                            }
                        }
                    }
                    break
                }
            }
        }

        return mSuggestToken
    }
}
