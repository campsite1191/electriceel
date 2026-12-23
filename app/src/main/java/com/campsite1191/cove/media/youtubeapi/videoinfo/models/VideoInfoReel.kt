package com.campsite1191.cove.media.youtubeapi.videoinfo.models

import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder


@Serializable(with = VideoInfoReel.JsonSerializer2::class)
class VideoInfoReel {
    private var mVideoInfo: VideoInfo? = null

    fun getVideoInfo(): VideoInfo? {
        return mVideoInfo
    }

    @Serializable
    internal data class JsonWire(
            val playerResponse: VideoInfo? = null
    ) {
    }

    internal object JsonSerializer2 : KSerializer<VideoInfoReel> {
        override val descriptor: SerialDescriptor = JsonWire.serializer().descriptor
        override fun deserialize(decoder: Decoder): VideoInfoReel =
            VideoInfoReel().also { it.applyWire(JsonWire.serializer().deserialize(decoder)) }
        override fun serialize(encoder: Encoder, value: VideoInfoReel) {
            error("VideoInfoReel is decode-only")
        }
    }

    private fun applyWire(wire: JsonWire) {
        val value0 = listOf(wire).mapNotNull { it?.playerResponse }.firstOrNull()
        value0?.let { mVideoInfo = it }
    }
}
