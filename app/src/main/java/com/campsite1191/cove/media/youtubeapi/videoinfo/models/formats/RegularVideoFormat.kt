package com.campsite1191.cove.media.youtubeapi.videoinfo.models.formats

import com.campsite1191.cove.media.googlecommon.common.converters.jsonpath.JsonPath

class RegularVideoFormat : VideoFormat() {
    @JsonPath("$.audioQuality")
    private var mAudioQuality: String? = null

    fun getAudioQuality(): String? {
        return mAudioQuality
    }
}
