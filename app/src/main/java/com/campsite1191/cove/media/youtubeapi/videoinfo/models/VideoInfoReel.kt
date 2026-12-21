package com.campsite1191.cove.media.youtubeapi.videoinfo.models

import com.campsite1191.cove.media.googlecommon.common.converters.jsonpath.JsonPath

class VideoInfoReel {
    @JsonPath("$.playerResponse")
    private var mVideoInfo: VideoInfo? = null

    fun getVideoInfo(): VideoInfo? {
        return mVideoInfo
    }
}
