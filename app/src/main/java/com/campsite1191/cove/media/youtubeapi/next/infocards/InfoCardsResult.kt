package com.campsite1191.cove.media.youtubeapi.next.infocards

import android.util.Log
import com.campsite1191.cove.media.googlecommon.common.converters.jsonpath.JsonPath

/**
 * The info cards of the web client's watch next response. Their teasers and what they open come apart: the teasers with their times
 * over the player ($.cards), the cards in the description, in the same order.
 */
class InfoCardsResult {
    companion object {
        private val TAG = InfoCardsResult::class.java.simpleName
    }

    @JsonPath("$.cards.cardCollectionRenderer.cards[*].cardRenderer")
    private var mTeasers: List<InfoCardTeaser>? = null

    @JsonPath(
        "$.engagementPanels[*].engagementPanelSectionListRenderer.content.structuredDescriptionContentRenderer.items[*]" +
                ".videoDescriptionInfocardsSectionRenderer.infocards[*].compactInfocardRenderer"
    )
    private var mTargets: List<InfoCardTarget>? = null

    /**
     * Each teaser that opens a card of the description with the card it opens: the first such teaser opens the first card, and so on.
     * None when they don't add up, rather than cards that open the wrong thing.
     */
    fun getCards(): List<InfoCard> {
        val result: MutableList<InfoCard> = ArrayList()
        val teasers: MutableList<InfoCardTeaser> = ArrayList()

        mTeasers?.forEach { teaser ->
            if (teaser.opensInfoCard()) {
                teasers.add(teaser)
            }
        }

        val targets = mTargets ?: emptyList()
        val targetCount = targets.size

        if (teasers.size != targetCount) {
            Log.e(TAG, String.format("%s teasers for %s info cards: they can't be paired", teasers.size, targetCount))
            return result
        }

        for (i in 0 until targetCount) {
            result.add(InfoCard(teasers[i], targets[i]))
        }

        return result
    }
}
