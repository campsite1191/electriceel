package com.campsite1191.cove.media.youtubeapi.next.infocards

import com.campsite1191.cove.media.googlecommon.common.converters.jsonpath.JsonPath
import com.campsite1191.cove.media.googlecommon.common.models.V2.TextItem
import com.campsite1191.cove.sharedutils.helpers.Helpers

/**
 * The teaser of an info card and when it shows ($.cards.cardCollectionRenderer.cards[*].cardRenderer). What it opens is apart, in the
 * description (see InfoCardTarget).
 */
class InfoCardTeaser {
    companion object {
        /**
         * The section of the description a teaser opens to show its card
         */
        private const val INFOCARDS_SECTION = "infocards-item-section"
    }

    // Every teaser has it: one without anything this reads is still read, so that the teasers pair up with the targets by position
    @JsonPath("$.trackingParams")
    private var mTrackingParams: String? = null

    @JsonPath("$.teaser.simpleCardTeaserRenderer.message")
    private var mMessage: TextItem? = null

    @JsonPath("$.teaser.simpleCardTeaserRenderer.onTapCommand.showEngagementPanelEndpoint.engagementPanelExtras.sectionListEngagementPanelExtras.scrollToItemSectionIdentifier")
    private var mSection: String? = null

    @JsonPath("$.cueRanges[0].startCardActiveMs")
    private var mStartMs: String? = null

    // "0" when the card stays to the end
    @JsonPath("$.cueRanges[0].endCardActiveMs")
    private var mEndMs: String? = null

    @JsonPath("$.cueRanges[0].teaserDurationMs")
    private var mTeaserDurationMs: String? = null

    fun getMessage(): String? = mMessage?.let { Helpers.toString(it.getText()) }

    /**
     * Opens one of the cards in the description: another teaser (e.g. the corrections of the video) has no card there
     */
    fun opensInfoCard(): Boolean = INFOCARDS_SECTION == mSection

    /**
     * -1 when unknown
     */
    fun getStartMs(): Long = parseMs(mStartMs)

    /**
     * -1 when the card stays to the end
     */
    fun getEndMs(): Long {
        val endMs = parseMs(mEndMs)

        return if (endMs > getStartMs()) endMs else -1
    }

    /**
     * 0 for a card without a teaser
     */
    fun getTeaserDurationMs(): Long = Math.max(0, parseMs(mTeaserDurationMs))

    private fun parseMs(ms: String?): Long {
        if (ms == null) {
            return -1
        }

        return try {
            ms.toLong()
        } catch (e: NumberFormatException) {
            -1
        }
    }
}
