package com.campsite1191.cove.media.youtubeapi.browse.v1.models.guide

import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder


@Serializable(with = Guide.JsonSerializer2::class)
class Guide {
    private var mItems: List<GuideItem>? = null

    private var mTrackingParams: List<TrackingParam>? = null

    private var mSuggestToken: String? = null

    fun getItems(): List<GuideItem>? = mItems

    fun getSuggestToken(): String? {
        val suggestToken = mSuggestToken
        if (suggestToken != null) {
            return suggestToken
        }

        val trackingParams = mTrackingParams
        if (trackingParams != null) {
            for (param in trackingParams) {
                if (TrackingParam.SERVICE_SUGGEST == param.getService()) {
                    val params = param.getParams()
                    if (params != null) {
                        for (innerParam in params) {
                            if (TrackingParam.Param.KEY_SUGGEST_TOKEN == innerParam.getKey()) {
                                mSuggestToken = innerParam.getValue()
                                break
                            }
                        }
                    }
                    break
                }
            }
        }

        return mSuggestToken
    }

    @Serializable
    internal data class JsonWire(
            val items: List<JsonWireItemsItem?>? = null,
            val responseContext: JsonWireResponseContext? = null
    ) {

        @Serializable
        internal data class JsonWireItemsItem2(
                val guideEntryRenderer: GuideItem? = null
        )

        @Serializable
        internal data class JsonWireGuideSectionRenderer(
                val items: List<JsonWireItemsItem2?>? = null
        )

        @Serializable
        internal data class JsonWireItemsItem(
                val guideSectionRenderer: JsonWireGuideSectionRenderer? = null
        )

        @Serializable
        internal data class JsonWireResponseContext(
                val serviceTrackingParams: List<TrackingParam?>? = null
        )
    }

    internal object JsonSerializer2 : KSerializer<Guide> {
        override val descriptor: SerialDescriptor = JsonWire.serializer().descriptor
        override fun deserialize(decoder: Decoder): Guide =
            Guide().also { it.applyWire(JsonWire.serializer().deserialize(decoder)) }
        override fun serialize(encoder: Encoder, value: Guide) {
            error("Guide is decode-only")
        }
    }

    private fun applyWire(wire: JsonWire) {
        val value0 = listOf(wire).mapNotNull { it?.items }.flatMap { it ?: emptyList() }.mapNotNull { it?.guideSectionRenderer }.mapNotNull { it?.items }.flatMap { it ?: emptyList() }.mapNotNull { it?.guideEntryRenderer }.takeIf { it.isNotEmpty() }
        val value1 = value0?.filterNotNull()?.takeIf { it.isNotEmpty() }
        value1?.let { mItems = it }
        val value2 = listOf(wire).mapNotNull { it?.responseContext }.mapNotNull { it?.serviceTrackingParams }.flatMap { it ?: emptyList() }.takeIf { it.isNotEmpty() }
        val value3 = value2?.filterNotNull()?.takeIf { it.isNotEmpty() }
        value3?.let { mTrackingParams = it }
    }
}
