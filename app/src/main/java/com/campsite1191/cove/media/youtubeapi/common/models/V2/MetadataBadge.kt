package com.campsite1191.cove.media.youtubeapi.common.models.V2

import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder


/**
 * A badge of a card's line (metadataBadgeRenderer), e.g. "4K", "New" or "Members only"
 */
@Serializable(with = MetadataBadge.JsonSerializer2::class)
class MetadataBadge {
    private var mStyle: String? = null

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

    @Serializable
    internal data class JsonWire(
            val style: String? = null,
            val label: String? = null
    ) {
    }

    internal object JsonSerializer2 : KSerializer<MetadataBadge> {
        override val descriptor: SerialDescriptor = JsonWire.serializer().descriptor
        override fun deserialize(decoder: Decoder): MetadataBadge =
            MetadataBadge().also { it.applyWire(JsonWire.serializer().deserialize(decoder)) }
        override fun serialize(encoder: Encoder, value: MetadataBadge) {
            error("MetadataBadge is decode-only")
        }
    }

    private fun applyWire(wire: JsonWire) {
        val value0 = listOf(wire).mapNotNull { it?.style }.firstOrNull()
        value0?.let { mStyle = it }
        val value1 = listOf(wire).mapNotNull { it?.label }.firstOrNull()
        value1?.let { mLabel = it }
    }
}
