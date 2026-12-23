package com.campsite1191.cove.media.youtubeapi.next.infocards

import com.campsite1191.cove.media.googlecommon.common.models.items.TextItem
import com.campsite1191.cove.util.helpers.Helpers
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder

/**
 * The teaser of an info card and when it shows ($.cards.cardCollectionRenderer.cards[*].cardRenderer). What it opens is apart, in the
 * description (see InfoCardTarget).
 */
@Serializable(with = InfoCardTeaser.JsonSerializer2::class)
class InfoCardTeaser {
    companion object {
        /**
         * The section of the description a teaser opens to show its card
         */
        private const val INFOCARDS_SECTION = "infocards-item-section"
    }

    // Every teaser has it: one without anything this reads is still read, so that the teasers pair up with the targets by position
    private var mTrackingParams: String? = null

    private var mMessage: TextItem? = null

    private var mSection: String? = null

    private var mStartMs: String? = null

    // "0" when the card stays to the end
    private var mEndMs: String? = null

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

    @Serializable
    internal data class JsonWire(
            val trackingParams: String? = null,
            val teaser: JsonWireTeaser? = null,
            val cueRanges: List<JsonWireCueRangesItem?>? = null
    ) {

        @Serializable
        internal data class JsonWireSectionListEngagementPanelExtras(
                val scrollToItemSectionIdentifier: String? = null
        )

        @Serializable
        internal data class JsonWireEngagementPanelExtras(
                val sectionListEngagementPanelExtras: JsonWireSectionListEngagementPanelExtras? = null
        )

        @Serializable
        internal data class JsonWireShowEngagementPanelEndpoint(
                val engagementPanelExtras: JsonWireEngagementPanelExtras? = null
        )

        @Serializable
        internal data class JsonWireOnTapCommand(
                val showEngagementPanelEndpoint: JsonWireShowEngagementPanelEndpoint? = null
        )

        @Serializable
        internal data class JsonWireSimpleCardTeaserRenderer(
                val message: TextItem? = null,
                val onTapCommand: JsonWireOnTapCommand? = null
        )

        @Serializable
        internal data class JsonWireTeaser(
                val simpleCardTeaserRenderer: JsonWireSimpleCardTeaserRenderer? = null
        )

        @Serializable
        internal data class JsonWireCueRangesItem(
                val startCardActiveMs: String? = null,
                val endCardActiveMs: String? = null,
                val teaserDurationMs: String? = null
        )
    }

    internal object JsonSerializer2 : KSerializer<InfoCardTeaser> {
        override val descriptor: SerialDescriptor = JsonWire.serializer().descriptor
        override fun deserialize(decoder: Decoder): InfoCardTeaser =
            InfoCardTeaser().also { it.applyWire(JsonWire.serializer().deserialize(decoder)) }
        override fun serialize(encoder: Encoder, value: InfoCardTeaser) {
            error("InfoCardTeaser is decode-only")
        }
    }

    private fun applyWire(wire: JsonWire) {
        val value0 = listOf(wire).mapNotNull { it?.trackingParams }.firstOrNull()
        value0?.let { mTrackingParams = it }
        val value1 = listOf(wire).mapNotNull { it?.teaser }.mapNotNull { it?.simpleCardTeaserRenderer }.mapNotNull { it?.message }.firstOrNull()
        value1?.let { mMessage = it }
        val value2 = listOf(wire).mapNotNull { it?.teaser }.mapNotNull { it?.simpleCardTeaserRenderer }.mapNotNull { it?.onTapCommand }.mapNotNull { it?.showEngagementPanelEndpoint }.mapNotNull { it?.engagementPanelExtras }.mapNotNull { it?.sectionListEngagementPanelExtras }.mapNotNull { it?.scrollToItemSectionIdentifier }.firstOrNull()
        value2?.let { mSection = it }
        val value3 = listOf(wire).mapNotNull { it?.cueRanges }.mapNotNull { it?.getOrNull(0) }.mapNotNull { it?.startCardActiveMs }.firstOrNull()
        value3?.let { mStartMs = it }
        val value4 = listOf(wire).mapNotNull { it?.cueRanges }.mapNotNull { it?.getOrNull(0) }.mapNotNull { it?.endCardActiveMs }.firstOrNull()
        value4?.let { mEndMs = it }
        val value5 = listOf(wire).mapNotNull { it?.cueRanges }.mapNotNull { it?.getOrNull(0) }.mapNotNull { it?.teaserDurationMs }.firstOrNull()
        value5?.let { mTeaserDurationMs = it }
    }
}
