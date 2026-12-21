package com.campsite1191.cove.media.youtubeapi.common.models.V2

import com.campsite1191.cove.media.googlecommon.common.converters.jsonpath.JsonPath

/**
 * A badge of a card's line (metadataBadgeRenderer), e.g. "4K", "New" or "Members only"
 */
class MetadataBadge {
    @JsonPath("$.style")
    private var mStyle: String? = null

    @JsonPath("$.label")
    private var mLabel: String? = null

    fun getStyle(): String? = mStyle

    fun getLabel(): String? = mLabel

    companion object {
        /**
         * Of a video only the channel's members watch, now or before everyone else: the label tells them apart ("Members only", "Members
         * first", translated), the style is the same and isn't translated
         */
        const val STYLE_MEMBERS = "BADGE_STYLE_TYPE_MEMBERS_ONLY"

        /**
         * The label of the members' badge among them (see MediaItem#getMembersLabel): empty when it has none, null without the badge
         */
        @JvmStatic
        fun findMembersLabel(badges: List<MetadataBadge?>?): String? {
            if (badges == null) {
                return null
            }

            for (badge in badges) {
                if (badge != null && STYLE_MEMBERS == badge.mStyle) {
                    return badge.mLabel ?: ""
                }
            }

            return null
        }
    }
}
