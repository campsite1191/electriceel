package com.campsite1191.cove.media.youtubeapi.common.models.V2

import com.campsite1191.cove.media.googlecommon.common.converters.json.APP_JSON
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.nullable
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.JsonElement

import com.campsite1191.cove.media.googlecommon.common.helpers.ServiceHelper
import com.campsite1191.cove.media.googlecommon.common.helpers.YouTubeHelper
import com.campsite1191.cove.media.googlecommon.common.models.V2.TextItem
import com.campsite1191.cove.util.helpers.Helpers

@Serializable(with = Metadata.JsonSerializer2::class)
class Metadata {
    private var mTitle: TextItem? = null

    private var mViewsAndDateText1: List<TextItem>? = null

    private var mViewsAndDateText2: List<TextItem>? = null

    private var mBadgeStyles: List<String>? = null

    private var mBadgeLabels: List<String>? = null

    /**
     * Of every item, not only the first: the members' badge may follow another (e.g. "New")
     */
    private var mBadges: List<MetadataBadge>? = null

    fun getTitle(): String? = mTitle?.let { Helpers.toString(it.getText()) }

    fun getUserName(): String? = null // no user name, just generic lines

    fun getViewCountText(): CharSequence? = YouTubeHelper.createInfo(getViewCountText1(), getViewCountText2())

    fun getPublishedTime(): String? = null // should be null (views and dates is combined)

    fun getBadgeStyles(): List<String>? = mBadgeStyles

    fun getBadgeLabels(): List<String>? = mBadgeLabels

    /**
     * See MediaItem#getMembersLabel
     */
    fun getMembersLabel(): String? = MetadataBadge.findMembersLabel(mBadges)

    private fun getViewCountText1(): CharSequence? = mViewsAndDateText1?.let { ServiceHelper.combineItems(" ", *it.toTypedArray()) }

    private fun getViewCountText2(): CharSequence? = mViewsAndDateText2?.let { ServiceHelper.combineItems(" ", *it.toTypedArray()) }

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
        override fun deserialize(decoder: Decoder): Metadata =
            Metadata().also { it.applyWire(JsonWire.serializer().deserialize(decoder)) }
        override fun serialize(encoder: Encoder, value: Metadata) {
            error("Metadata is decode-only")
        }
    }

    private fun applyWire(wire: JsonWire) {
        val value0 = listOf(wire).mapNotNull { it?.title }.firstOrNull()
        value0?.let { mTitle = it }
        val value1 = listOf(wire).mapNotNull { it?.lines }.mapNotNull { it?.getOrNull(0) }.mapNotNull { it?.lineRenderer }.mapNotNull { it?.items }.flatMap { it ?: emptyList() }.mapNotNull { it?.lineItemRenderer }.mapNotNull { it?.text }.takeIf { it.isNotEmpty() }
        val value2 = value1?.filterNotNull()?.takeIf { it.isNotEmpty() }
        value2?.let { mViewsAndDateText1 = it }
        val value3 = listOf(wire).mapNotNull { it?.lines }.mapNotNull { it?.getOrNull(1) }.mapNotNull { it?.lineRenderer }.mapNotNull { it?.items }.flatMap { it ?: emptyList() }.mapNotNull { it?.lineItemRenderer }.mapNotNull { it?.text }.takeIf { it.isNotEmpty() }
        val value4 = value3?.filterNotNull()?.takeIf { it.isNotEmpty() }
        value4?.let { mViewsAndDateText2 = it }
        val value5 = listOf(wire).mapNotNull { it?.lines }.flatMap { it ?: emptyList() }.mapNotNull { it?.lineRenderer }.mapNotNull { it?.items }.mapNotNull { it?.getOrNull(0) }.mapNotNull { it?.lineItemRenderer }.mapNotNull { it?.badge }.mapNotNull { it?.metadataBadgeRenderer }.mapNotNull { it?.extra?.style }.takeIf { it.isNotEmpty() }
        val value6 = value5?.filterNotNull()?.takeIf { it.isNotEmpty() }
        value6?.let { mBadgeStyles = it }
        val value7 = listOf(wire).mapNotNull { it?.lines }.flatMap { it ?: emptyList() }.mapNotNull { it?.lineRenderer }.mapNotNull { it?.items }.mapNotNull { it?.getOrNull(0) }.mapNotNull { it?.lineItemRenderer }.mapNotNull { it?.badge }.mapNotNull { it?.metadataBadgeRenderer }.mapNotNull { it?.extra?.label }.takeIf { it.isNotEmpty() }
        val value8 = value7?.filterNotNull()?.takeIf { it.isNotEmpty() }
        value8?.let { mBadgeLabels = it }
        val value9 = listOf(wire).mapNotNull { it?.lines }.flatMap { it ?: emptyList() }.mapNotNull { it?.lineRenderer }.mapNotNull { it?.items }.flatMap { it ?: emptyList() }.mapNotNull { it?.lineItemRenderer }.mapNotNull { it?.badge }.mapNotNull { it?.metadataBadgeRenderer }.mapNotNull { it?.whole }.takeIf { it.isNotEmpty() }
        val value10 = value9?.filterNotNull()?.takeIf { it.isNotEmpty() }
        value10?.let { mBadges = it }
    }
}
