package com.campsite1191.cove.media.youtubeapi.common.models.V2

import com.campsite1191.cove.media.googlecommon.common.converters.jsonpath.JsonPath
import com.campsite1191.cove.media.googlecommon.common.helpers.ServiceHelper
import com.campsite1191.cove.media.googlecommon.common.helpers.YouTubeHelper
import com.campsite1191.cove.media.googlecommon.common.models.V2.TextItem
import com.campsite1191.cove.sharedutils.helpers.Helpers

class Metadata {
    @JsonPath("$.title")
    private var mTitle: TextItem? = null

    @JsonPath("$.lines[0].lineRenderer.items[*].lineItemRenderer.text")
    private var mViewsAndDateText1: List<TextItem>? = null

    @JsonPath("$.lines[1].lineRenderer.items[*].lineItemRenderer.text")
    private var mViewsAndDateText2: List<TextItem>? = null

    @JsonPath("$.lines[*].lineRenderer.items[0].lineItemRenderer.badge.metadataBadgeRenderer.style")
    private var mBadgeStyles: List<String>? = null

    @JsonPath("$.lines[*].lineRenderer.items[0].lineItemRenderer.badge.metadataBadgeRenderer.label")
    private var mBadgeLabels: List<String>? = null

    /**
     * Of every item, not only the first: the members' badge may follow another (e.g. "New")
     */
    @JsonPath("$.lines[*].lineRenderer.items[*].lineItemRenderer.badge.metadataBadgeRenderer")
    private var mBadges: List<MetadataBadge>? = null

    fun getTitle(): String? = mTitle?.let { Helpers.toString(it.getText()) }

    fun getUserName(): String? = null // no user name, just generic lines

    fun getViewCountText(): CharSequence? = YouTubeHelper.createInfo(getViewCountText1(), getViewCountText2())

    fun getPublishedTime(): String? = null // should be null (views and dates is combined)

    fun getBadgeStyles(): List<String>? = mBadgeStyles

    fun getBadgeLabels(): List<String>? = mBadgeLabels

    /**
     * See MediaItem#getMembersLabel
     */
    fun getMembersLabel(): String? = MetadataBadge.findMembersLabel(mBadges)

    private fun getViewCountText1(): CharSequence? = mViewsAndDateText1?.let { ServiceHelper.combineItems(" ", *it.toTypedArray()) }

    private fun getViewCountText2(): CharSequence? = mViewsAndDateText2?.let { ServiceHelper.combineItems(" ", *it.toTypedArray()) }
}
