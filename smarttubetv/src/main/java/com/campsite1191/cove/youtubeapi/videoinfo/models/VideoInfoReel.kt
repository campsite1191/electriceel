package com.campsite1191.cove.youtubeapi.videoinfo.models

import com.campsite1191.cove.googlecommon.common.converters.jsonpath.JsonPath

class VideoInfoReel {
    @JsonPath("$.playerResponse")
    private var mVideoInfo: VideoInfo? = null

    fun getVideoInfo(): VideoInfo? {
        return mVideoInfo
    }
}
