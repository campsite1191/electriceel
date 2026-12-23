package com.campsite1191.cove.media.youtubeapi.videoinfo.models

import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder


@Serializable(with = VideoInfoHls.JsonSerializer2::class)
class VideoInfoHls {
    private var mHlsManifestUrl: String? = null

    private var mStoryboardSpec: String? = null

    private var mDashManifestUrl: String? = null

    fun getHlsManifestUrl(): String? {
        return mHlsManifestUrl
    }

    fun getStoryboardSpec(): String? {
        return mStoryboardSpec
    }

    fun getDashManifestUrl(): String? {
        return mDashManifestUrl
    }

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
        override fun deserialize(decoder: Decoder): VideoInfoHls =
            VideoInfoHls().also { it.applyWire(JsonWire.serializer().deserialize(decoder)) }
        override fun serialize(encoder: Encoder, value: VideoInfoHls) {
            error("VideoInfoHls is decode-only")
        }
    }

    private fun applyWire(wire: JsonWire) {
        val value0 = listOf(wire).mapNotNull { it?.streamingData }.mapNotNull { it?.hlsManifestUrl }.firstOrNull()
        value0?.let { mHlsManifestUrl = it }
        val value1 = listOf(wire).mapNotNull { it?.storyboards }.mapNotNull { it?.playerStoryboardSpecRenderer }.mapNotNull { it?.spec }.firstOrNull()
        value1?.let { mStoryboardSpec = it }
        val value2 = listOf(wire).mapNotNull { it?.streamingData }.mapNotNull { it?.dashManifestUrl }.firstOrNull()
        value2?.let { mDashManifestUrl = it }
    }
}
