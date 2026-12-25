package com.campsite1191.cove.media.youtubeapi.videoinfo.models

import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder

@Serializable(with = VideoInfoHls.JsonSerializer2::class)
class VideoInfoHls {
    private var hlsManifestUrlValue: String? = null

    private var storyboardSpecValue: String? = null

    private var dashManifestUrlValue: String? = null

    val hlsManifestUrlProp: String? get() = hlsManifestUrlValue

    val storyboardSpec: String? get() = storyboardSpecValue

    val dashManifestUrlProp: String? get() = dashManifestUrlValue

    @Serializable
    internal data class JsonWire(
        val streamingData: JsonWireStreamingData? = null,
        val storyboards: JsonWireStoryboards? = null
    ) {

        @Serializable
        internal data class JsonWireStreamingData(
            val hlsManifestUrl: String? = null,
            val dashManifestUrl: String? = null
        )

        @Serializable
        internal data class JsonWirePlayerStoryboardSpecRenderer(
            val spec: String? = null
        )

        @Serializable
        internal data class JsonWireStoryboards(
            val playerStoryboardSpecRenderer: JsonWirePlayerStoryboardSpecRenderer? = null
        )
    }

    internal object JsonSerializer2 : KSerializer<VideoInfoHls> {
        override val descriptor: SerialDescriptor = JsonWire.serializer().descriptor
        override fun deserialize(decoder: Decoder): VideoInfoHls = VideoInfoHls().also { it.applyWire(JsonWire.serializer().deserialize(decoder)) }
        override fun serialize(encoder: Encoder, value: VideoInfoHls) {
            error("VideoInfoHls is decode-only")
        }
    }

    private fun applyWire(wire: JsonWire) {
        val value0 = listOf(wire).mapNotNull { it?.streamingData }.mapNotNull { it?.hlsManifestUrl }.firstOrNull()
        value0?.let { hlsManifestUrlValue = it }
        val value1 = listOf(wire).mapNotNull { it?.storyboards }.mapNotNull { it?.playerStoryboardSpecRenderer }.mapNotNull { it?.spec }.firstOrNull()
        value1?.let { storyboardSpecValue = it }
        val value2 = listOf(wire).mapNotNull { it?.streamingData }.mapNotNull { it?.dashManifestUrl }.firstOrNull()
        value2?.let { dashManifestUrlValue = it }
    }
}
