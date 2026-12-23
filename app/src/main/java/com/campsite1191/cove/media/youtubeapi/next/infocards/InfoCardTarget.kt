package com.campsite1191.cove.media.youtubeapi.next.infocards

import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder


/**
 * What an info card opens, in the description ($.engagementPanels[*]...videoDescriptionInfocardsSectionRenderer.infocards[*]
 * .compactInfocardRenderer): a video, a channel or a link, in the order of their teasers (see InfoCardTeaser).
 */
@Serializable(with = InfoCardTarget.JsonSerializer2::class)
class InfoCardTarget {
    // Every target has it: one of a kind this doesn't read is still read, so that the teasers pair up with the targets by position
    private var mTrackingParams: String? = null

    private var mLockup: InfoCardLockup? = null

    /**
     * Null for a kind of card this doesn't read
     */
    fun getLockup(): InfoCardLockup? = mLockup

    @Serializable
    internal data class JsonWire(
            val trackingParams: String? = null,
            val content: JsonWireContent? = null
    ) {

        @Serializable
        internal data class JsonWireContent(
                val structuredDescriptionVideoLockupRenderer: InfoCardLockup? = null,
                val structuredDescriptionChannelLockupRenderer: InfoCardLockup? = null,
                val mediaLockupRenderer: InfoCardLockup? = null
        )
    }

    internal object JsonSerializer2 : KSerializer<InfoCardTarget> {
        override val descriptor: SerialDescriptor = JsonWire.serializer().descriptor
        override fun deserialize(decoder: Decoder): InfoCardTarget =
            InfoCardTarget().also { it.applyWire(JsonWire.serializer().deserialize(decoder)) }
        override fun serialize(encoder: Encoder, value: InfoCardTarget) {
            error("InfoCardTarget is decode-only")
        }
    }

    private fun applyWire(wire: JsonWire) {
        val value0 = listOf(wire).mapNotNull { it?.trackingParams }.firstOrNull()
        value0?.let { mTrackingParams = it }
        val value1 = listOf(wire).mapNotNull { it?.content }.mapNotNull { it?.structuredDescriptionVideoLockupRenderer }.firstOrNull()
        val value2 = listOf(wire).mapNotNull { it?.content }.mapNotNull { it?.structuredDescriptionChannelLockupRenderer }.firstOrNull()
        val value3 = listOf(wire).mapNotNull { it?.content }.mapNotNull { it?.mediaLockupRenderer }.firstOrNull()
        val value4 = value1 ?: value2
        val value5 = value4 ?: value3
        value5?.let { mLockup = it }
    }
}
