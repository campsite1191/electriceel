package com.liskovsoft.youtubeapi.videoinfo.models.formats

import com.liskovsoft.googlecommon.common.converters.jsonpath.JsonPath

class RegularVideoFormat : VideoFormat() {
    @JsonPath("$.audioQuality")
    private var mAudioQuality: String? = null

    fun getAudioQuality(): String? {
        return mAudioQuality
    }
}
