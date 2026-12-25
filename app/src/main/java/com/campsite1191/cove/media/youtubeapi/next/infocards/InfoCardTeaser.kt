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
    private var trackingParamsValue: String? = null

    private var messageValue: TextItem? = null

    private var section: String? = null

    private var startMsValue: String? = null

    // "0" when the card stays to the end
    private var endMsValue: String? = null

    private var teaserDurationMsValue: String? = null

    val messageProp: String? get() = messageValue?.let { Helpers.toString(it.textValue) }

    /**
     * Opens one of the cards in the description: another teaser (e.g. the corrections of the video) has no card there
     */
    fun opensInfoCard(): Boolean = INFOCARDS_SECTION == section

    /**
     * -1 when unknown
     */
    val startMs: Long get() = parseMs(startMsValue)

    /**
     * -1 when the card stays to the end
     */
    val endMsProp: Long get() {
        val endMs = parseMs(endMsValue)

        return if (endMs > startMs) endMs else -1
    }

    /**
     * 0 for a card without a teaser
     */
    val teaserDurationMsProp: Long get() = Math.max(0, parseMs(teaserDurationMsValue))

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
        override fun deserialize(decoder: Decoder): InfoCardTeaser = InfoCardTeaser().also { it.applyWire(JsonWire.serializer().deserialize(decoder)) }
        override fun serialize(encoder: Encoder, value: InfoCardTeaser) {
            error("InfoCardTeaser is decode-only")
        }
    }

    private fun applyWire(wire: JsonWire) {
        val value0 = listOf(wire).mapNotNull { it?.trackingParams }.firstOrNull()
        value0?.let { trackingParamsValue = it }
        val value1 = listOf(wire).mapNotNull { it?.teaser }.mapNotNull { it?.simpleCardTeaserRenderer }.mapNotNull { it?.message }.firstOrNull()
        value1?.let { messageValue = it }
        val value2 = listOf(wire).mapNotNull { it?.teaser }.mapNotNull { it?.simpleCardTeaserRenderer }.mapNotNull { it?.onTapCommand }.mapNotNull { it?.showEngagementPanelEndpoint }.mapNotNull { it?.engagementPanelExtras }.mapNotNull { it?.sectionListEngagementPanelExtras }.mapNotNull { it?.scrollToItemSectionIdentifier }.firstOrNull()
        value2?.let { section = it }
        val value3 = listOf(wire).mapNotNull { it?.cueRanges }.mapNotNull { it?.getOrNull(0) }.mapNotNull { it?.startCardActiveMs }.firstOrNull()
        value3?.let { startMsValue = it }
        val value4 = listOf(wire).mapNotNull { it?.cueRanges }.mapNotNull { it?.getOrNull(0) }.mapNotNull { it?.endCardActiveMs }.firstOrNull()
        value4?.let { endMsValue = it }
        val value5 = listOf(wire).mapNotNull { it?.cueRanges }.mapNotNull { it?.getOrNull(0) }.mapNotNull { it?.teaserDurationMs }.firstOrNull()
        value5?.let { teaserDurationMsValue = it }
    }
}
