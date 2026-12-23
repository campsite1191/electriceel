package com.campsite1191.cove.media.youtubeapi.next.infocards

import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder

import android.util.Log

/**
 * The info cards of the web client's watch next response. Their teasers and what they open come apart: the teasers with their times
 * over the player ($.cards), the cards in the description, in the same order.
 */
@Serializable(with = InfoCardsResult.JsonSerializer2::class)
class InfoCardsResult {
    companion object {
        private val TAG = InfoCardsResult::class.java.simpleName
    }

    private var mTeasers: List<InfoCardTeaser>? = null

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

    @Serializable
    internal data class JsonWire(
            val cards: JsonWireCards? = null,
            val engagementPanels: List<JsonWireEngagementPanelsItem?>? = null
    ) {

        @Serializable
        internal data class JsonWireCardsItem(
                val cardRenderer: InfoCardTeaser? = null
        )

        @Serializable
        internal data class JsonWireCardCollectionRenderer(
                val cards: List<JsonWireCardsItem?>? = null
        )

        @Serializable
        internal data class JsonWireCards(
                val cardCollectionRenderer: JsonWireCardCollectionRenderer? = null
        )

        @Serializable
        internal data class JsonWireInfocardsItem(
                val compactInfocardRenderer: InfoCardTarget? = null
        )

        @Serializable
        internal data class JsonWireVideoDescriptionInfocardsSectionRenderer(
                val infocards: List<JsonWireInfocardsItem?>? = null
        )

        @Serializable
        internal data class JsonWireItemsItem(
                val videoDescriptionInfocardsSectionRenderer: JsonWireVideoDescriptionInfocardsSectionRenderer? = null
        )

        @Serializable
        internal data class JsonWireStructuredDescriptionContentRenderer(
                val items: List<JsonWireItemsItem?>? = null
        )

        @Serializable
        internal data class JsonWireContent(
                val structuredDescriptionContentRenderer: JsonWireStructuredDescriptionContentRenderer? = null
        )

        @Serializable
        internal data class JsonWireEngagementPanelSectionListRenderer(
                val content: JsonWireContent? = null
        )

        @Serializable
        internal data class JsonWireEngagementPanelsItem(
                val engagementPanelSectionListRenderer: JsonWireEngagementPanelSectionListRenderer? = null
        )
    }

    internal object JsonSerializer2 : KSerializer<InfoCardsResult> {
        override val descriptor: SerialDescriptor = JsonWire.serializer().descriptor
        override fun deserialize(decoder: Decoder): InfoCardsResult =
            InfoCardsResult().also { it.applyWire(JsonWire.serializer().deserialize(decoder)) }
        override fun serialize(encoder: Encoder, value: InfoCardsResult) {
            error("InfoCardsResult is decode-only")
        }
    }

    private fun applyWire(wire: JsonWire) {
        val value0 = listOf(wire).mapNotNull { it?.cards }.mapNotNull { it?.cardCollectionRenderer }.mapNotNull { it?.cards }.flatMap { it ?: emptyList() }.mapNotNull { it?.cardRenderer }.takeIf { it.isNotEmpty() }
        val value1 = value0?.filterNotNull()?.takeIf { it.isNotEmpty() }
        value1?.let { mTeasers = it }
        val value2 = listOf(wire).mapNotNull { it?.engagementPanels }.flatMap { it ?: emptyList() }.mapNotNull { it?.engagementPanelSectionListRenderer }.mapNotNull { it?.content }.mapNotNull { it?.structuredDescriptionContentRenderer }.mapNotNull { it?.items }.flatMap { it ?: emptyList() }.mapNotNull { it?.videoDescriptionInfocardsSectionRenderer }.mapNotNull { it?.infocards }.flatMap { it ?: emptyList() }.mapNotNull { it?.compactInfocardRenderer }.takeIf { it.isNotEmpty() }
        val value3 = value2?.filterNotNull()?.takeIf { it.isNotEmpty() }
        value3?.let { mTargets = it }
    }
}
