package com.campsite1191.cove.youtubeapi.videoinfo.models

import com.campsite1191.cove.googlecommon.common.converters.jsonpath.JsonPath

class VideoInfoHls {
    @JsonPath("$.streamingData.hlsManifestUrl")
    private var mHlsManifestUrl: String? = null

    @JsonPath("$.storyboards.playerStoryboardSpecRenderer.spec")
    private var mStoryboardSpec: String? = null

    @JsonPath("$.streamingData.dashManifestUrl")
    private var mDashManifestUrl: String? = null

    fun getHlsManifestUrl(): String? {
        return mHlsManifestUrl
    }

    fun getStoryboardSpec(): String? {
        return mStoryboardSpec
    }

    fun getDashManifestUrl(): String? {
        return mDashManifestUrl
    }
}
