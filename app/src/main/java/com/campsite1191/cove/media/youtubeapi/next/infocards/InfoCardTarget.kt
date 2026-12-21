package com.campsite1191.cove.media.youtubeapi.next.infocards

import com.campsite1191.cove.media.googlecommon.common.converters.jsonpath.JsonPath

/**
 * What an info card opens, in the description ($.engagementPanels[*]...videoDescriptionInfocardsSectionRenderer.infocards[*]
 * .compactInfocardRenderer): a video, a channel or a link, in the order of their teasers (see InfoCardTeaser).
 */
class InfoCardTarget {
    // Every target has it: one of a kind this doesn't read is still read, so that the teasers pair up with the targets by position
    @JsonPath("$.trackingParams")
    private var mTrackingParams: String? = null

    @JsonPath(
        "$.content.structuredDescriptionVideoLockupRenderer", "$.content.structuredDescriptionChannelLockupRenderer",
        "$.content.mediaLockupRenderer"
    )
    private var mLockup: InfoCardLockup? = null

    /**
     * Null for a kind of card this doesn't read
     */
    fun getLockup(): InfoCardLockup? = mLockup
}
