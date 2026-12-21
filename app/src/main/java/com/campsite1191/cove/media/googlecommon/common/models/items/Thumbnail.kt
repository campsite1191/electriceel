package com.campsite1191.cove.media.googlecommon.common.models.items

import com.campsite1191.cove.media.googlecommon.common.converters.jsonpath.JsonPath
import com.campsite1191.cove.media.googlecommon.common.helpers.YouTubeHelper

class Thumbnail {
    @JsonPath("$.url")
    private var url: String? = null

    @JsonPath("$.width")
    private var mWidth: Int = 0

    @JsonPath("$.height")
    private var mHeight: Int = 0

    fun getUrl(): String? {
        // Glide: fix urls without prefix
        val url = this.url

        if (url != null && url.startsWith("//")) {
            this.url = "https:$url"
        }

        this.url = YouTubeHelper.avatarBlockFix(this.url)

        return this.url
    }

    fun getWidth(): Int = mWidth

    fun getHeight(): Int = mHeight
}
