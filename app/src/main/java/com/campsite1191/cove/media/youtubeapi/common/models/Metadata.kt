package com.campsite1191.cove.media.youtubeapi.common.models

import com.campsite1191.cove.media.googlecommon.common.converters.json.APP_JSON
import com.campsite1191.cove.media.googlecommon.common.helpers.ServiceHelper
import com.campsite1191.cove.media.googlecommon.common.helpers.YouTubeHelper
import com.campsite1191.cove.media.googlecommon.common.models.items.TextItem
import com.campsite1191.cove.util.helpers.Helpers
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.nullable
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.JsonElement

@Serializable(with = Metadata.JsonSerializer2::class)
class Metadata {
    private var titleValue: TextItem? = null

    private var viewsAndDateText1: List<TextItem>? = null

    private var viewsAndDateText2: List<TextItem>? = null

    private var badgeStylesValue: List<String>? = null

    private var badgeLabelsValue: List<String>? = null

    /**
     * Of every item, not only the first: the members' badge may follow another (e.g. "New")
     */
    private var badges: List<MetadataBadge>? = null

    val titleProp: String? get() = titleValue?.let { Helpers.toString(it.textValue) }

    val userName: String? get() = null // no user name, just generic lines

    val viewCountTextProp: CharSequence? get() = YouTubeHelper.createInfo(viewCountText1, viewCountText2)

    val publishedTime: String? get() = null // should be null (views and dates is combined)

    val badgeStyles: List<String>? get() = badgeStylesValue

    val badgeLabels: List<String>? get() = badgeLabelsValue

    /**
     * See MediaItem#getMembersLabel
     */
    val membersLabelValue: String? get() = MetadataBadge.findMembersLabel(badges)

    private val viewCountText1: CharSequence? get() = viewsAndDateText1?.let { ServiceHelper.combineItems(" ", *it.toTypedArray()) }

    private val viewCountText2: CharSequence? get() = viewsAndDateText2?.let { ServiceHelper.combineItems(" ", *it.toTypedArray()) }

    @Serializable
    internal data class JsonWire(
        val title: TextItem? = null,
        val lines: List<JsonWireLinesItem?>? = null
    ) {

        @Serializable
        internal data class JsonWireMetadataBadgeRendererExtra(
            val style: String? = null,
            val label: String? = null
        )

        @Serializable(with = JsonWireMetadataBadgeRenderer.NestedSerializer::class)
        internal data class JsonWireMetadataBadgeRenderer(
            val whole: MetadataBadge? = null,
            val extra: JsonWireMetadataBadgeRendererExtra? = null
        ) {
            internal object NestedSerializer : KSerializer<JsonWireMetadataBadgeRenderer> {
                override val descriptor: SerialDescriptor = JsonElement.serializer().descriptor
                override fun deserialize(decoder: Decoder): JsonWireMetadataBadgeRenderer {
                    val element = decoder.decodeSerializableValue(JsonElement.serializer())
                    return JsonWireMetadataBadgeRenderer(
                        whole = APP_JSON.decodeFromJsonElement(MetadataBadge.serializer().nullable, element),
                        extra = APP_JSON.decodeFromJsonElement(JsonWireMetadataBadgeRendererExtra.serializer(), element)
                    )
                }
                override fun serialize(encoder: Encoder, value: JsonWireMetadataBadgeRenderer) {
                    error("JsonWireMetadataBadgeRenderer is decode-only")
                }
            }
        }

        @Serializable
        internal data class JsonWireBadge(
            val metadataBadgeRenderer: JsonWireMetadataBadgeRenderer? = null
        )

        @Serializable
        internal data class JsonWireLineItemRenderer(
            val text: TextItem? = null,
            val badge: JsonWireBadge? = null
        )

        @Serializable
        internal data class JsonWireItemsItem(
            val lineItemRenderer: JsonWireLineItemRenderer? = null
        )

        @Serializable
        internal data class JsonWireLineRenderer(
            val items: List<JsonWireItemsItem?>? = null
        )

        @Serializable
        internal data class JsonWireLinesItem(
            val lineRenderer: JsonWireLineRenderer? = null
        )
    }

    internal object JsonSerializer2 : KSerializer<Metadata> {
        override val descriptor: SerialDescriptor = JsonWire.serializer().descriptor
        override fun deserialize(decoder: Decoder): Metadata = Metadata().also { it.applyWire(JsonWire.serializer().deserialize(decoder)) }
        override fun serialize(encoder: Encoder, value: Metadata) {
            error("Metadata is decode-only")
        }
    }

    private fun applyWire(wire: JsonWire) {
        val value0 = listOf(wire).mapNotNull { it?.title }.firstOrNull()
        value0?.let { titleValue = it }
        val value1 = listOf(wire).mapNotNull { it?.lines }.mapNotNull { it?.getOrNull(0) }.mapNotNull { it?.lineRenderer }.mapNotNull { it?.items }.flatMap { it ?: emptyList() }.mapNotNull { it?.lineItemRenderer }.mapNotNull { it?.text }.takeIf { it.isNotEmpty() }
        val value2 = value1?.filterNotNull()?.takeIf { it.isNotEmpty() }
        value2?.let { viewsAndDateText1 = it }
        val value3 = listOf(wire).mapNotNull { it?.lines }.mapNotNull { it?.getOrNull(1) }.mapNotNull { it?.lineRenderer }.mapNotNull { it?.items }.flatMap { it ?: emptyList() }.mapNotNull { it?.lineItemRenderer }.mapNotNull { it?.text }.takeIf { it.isNotEmpty() }
        val value4 = value3?.filterNotNull()?.takeIf { it.isNotEmpty() }
        value4?.let { viewsAndDateText2 = it }
        val value5 = listOf(wire).mapNotNull { it?.lines }.flatMap { it ?: emptyList() }.mapNotNull { it?.lineRenderer }.mapNotNull { it?.items }.mapNotNull { it?.getOrNull(0) }.mapNotNull { it?.lineItemRenderer }.mapNotNull { it?.badge }.mapNotNull { it?.metadataBadgeRenderer }.mapNotNull { it?.extra?.style }.takeIf { it.isNotEmpty() }
        val value6 = value5?.filterNotNull()?.takeIf { it.isNotEmpty() }
        value6?.let { badgeStylesValue = it }
        val value7 = listOf(wire).mapNotNull { it?.lines }.flatMap { it ?: emptyList() }.mapNotNull { it?.lineRenderer }.mapNotNull { it?.items }.mapNotNull { it?.getOrNull(0) }.mapNotNull { it?.lineItemRenderer }.mapNotNull { it?.badge }.mapNotNull { it?.metadataBadgeRenderer }.mapNotNull { it?.extra?.label }.takeIf { it.isNotEmpty() }
        val value8 = value7?.filterNotNull()?.takeIf { it.isNotEmpty() }
        value8?.let { badgeLabelsValue = it }
        val value9 = listOf(wire).mapNotNull { it?.lines }.flatMap { it ?: emptyList() }.mapNotNull { it?.lineRenderer }.mapNotNull { it?.items }.flatMap { it ?: emptyList() }.mapNotNull { it?.lineItemRenderer }.mapNotNull { it?.badge }.mapNotNull { it?.metadataBadgeRenderer }.mapNotNull { it?.whole }.takeIf { it.isNotEmpty() }
        val value10 = value9?.filterNotNull()?.takeIf { it.isNotEmpty() }
        value10?.let { badges = it }
    }
}
