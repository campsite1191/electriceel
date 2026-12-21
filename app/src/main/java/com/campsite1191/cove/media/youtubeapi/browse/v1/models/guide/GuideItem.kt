package com.campsite1191.cove.media.youtubeapi.browse.v1.models.guide

import com.campsite1191.cove.media.googlecommon.common.converters.jsonpath.JsonPath

class GuideItem {
    @JsonPath("$.title")
    private var mTitle: String? = null

    @JsonPath("$.formattedTitle.simpleText")
    private var mTitleAlt: String? = null

    @JsonPath("$.icon.iconType")
    private var mIconType: String? = null

    @JsonPath("$.navigationEndpoint.browseEndpoint.browseId")
    private var mBrowseId: String? = null

    @JsonPath("$.navigationEndpoint.browseEndpoint.params")
    private var mParams: String? = null

    fun getTitle(): String? = mTitle

    fun getTitleAlt(): String? = mTitleAlt

    fun getIconType(): String? = mIconType

    fun getBrowseId(): String? = mBrowseId

    fun getParams(): String? = mParams
}
