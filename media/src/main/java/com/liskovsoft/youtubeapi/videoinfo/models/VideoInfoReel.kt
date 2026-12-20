package com.liskovsoft.youtubeapi.videoinfo.models

import com.liskovsoft.googlecommon.common.converters.jsonpath.JsonPath

class VideoInfoReel {
    @JsonPath("$.playerResponse")
    private var mVideoInfo: VideoInfo? = null

    fun getVideoInfo(): VideoInfo? {
        return mVideoInfo
    }
}
