package com.campsite1191.cove.media.youtubeapi.browse.v1.models.guide

import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder


@Serializable(with = GuideItem.JsonSerializer2::class)
class GuideItem {
    private var mTitle: String? = null

    private var mTitleAlt: String? = null

    private var mIconType: String? = null

    private var mBrowseId: String? = null

    private var mParams: String? = null

    fun getTitle(): String? = mTitle

    fun getTitleAlt(): String? = mTitleAlt

    fun getIconType(): String? = mIconType

    fun getBrowseId(): String? = mBrowseId

    fun getParams(): String? = mParams

    @Serializable
    internal data class JsonWire(
            val title: String? = null,
            val formattedTitle: JsonWireFormattedTitle? = null,
            val icon: JsonWireIcon? = null,
            val navigationEndpoint: JsonWireNavigationEndpoint? = null
    ) {

        @Serializable
        internal data class JsonWireFormattedTitle(
                val simpleText: String? = null
        )

        @Serializable
        internal data class JsonWireIcon(
                val iconType: String? = null
        )

        @Serializable
        internal data class JsonWireBrowseEndpoint(
                val browseId: String? = null,
                val params: String? = null
        )

        @Serializable
        internal data class JsonWireNavigationEndpoint(
                val browseEndpoint: JsonWireBrowseEndpoint? = null
        )
    }

    internal object JsonSerializer2 : KSerializer<GuideItem> {
        override val descriptor: SerialDescriptor = JsonWire.serializer().descriptor
        override fun deserialize(decoder: Decoder): GuideItem =
            GuideItem().also { it.applyWire(JsonWire.serializer().deserialize(decoder)) }
        override fun serialize(encoder: Encoder, value: GuideItem) {
            error("GuideItem is decode-only")
        }
    }

    private fun applyWire(wire: JsonWire) {
        val value0 = listOf(wire).mapNotNull { it?.title }.firstOrNull()
        value0?.let { mTitle = it }
        val value1 = listOf(wire).mapNotNull { it?.formattedTitle }.mapNotNull { it?.simpleText }.firstOrNull()
        value1?.let { mTitleAlt = it }
        val value2 = listOf(wire).mapNotNull { it?.icon }.mapNotNull { it?.iconType }.firstOrNull()
        value2?.let { mIconType = it }
        val value3 = listOf(wire).mapNotNull { it?.navigationEndpoint }.mapNotNull { it?.browseEndpoint }.mapNotNull { it?.browseId }.firstOrNull()
        value3?.let { mBrowseId = it }
        val value4 = listOf(wire).mapNotNull { it?.navigationEndpoint }.mapNotNull { it?.browseEndpoint }.mapNotNull { it?.params }.firstOrNull()
        value4?.let { mParams = it }
    }
}
