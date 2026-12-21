package com.campsite1191.cove.youtubeapi.videoinfo.models.formats

import com.campsite1191.cove.googlecommon.common.converters.jsonpath.JsonPath

class RegularVideoFormat : VideoFormat() {
    @JsonPath("$.audioQuality")
    private var mAudioQuality: String? = null

    fun getAudioQuality(): String? {
        return mAudioQuality
    }
}
