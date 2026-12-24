package com.campsite1191.cove.media.youtubeapi.block.data

import androidx.core.view.isNotEmpty
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder

/**
 * One video of a hashed skipSegments answer: the full SHA-256 of its id, and its segments
 */
@Serializable(with = HashedSegments.JsonSerializer2::class)
class HashedSegments {
    private var videoId: String? = null

    private var segmentsValue: List<Segment>? = null

    fun getVideoId(): String? = videoId

    fun getSegments(): List<Segment>? = segmentsValue

    @Serializable
    internal data class JsonWire(
        val videoID: String? = null,
        val segments: List<Segment?>? = null
    )

    internal object JsonSerializer2 : KSerializer<HashedSegments> {
        override val descriptor: SerialDescriptor = JsonWire.serializer().descriptor
        override fun deserialize(decoder: Decoder): HashedSegments = HashedSegments().also { it.applyWire(JsonWire.serializer().deserialize(decoder)) }
        override fun serialize(encoder: Encoder, value: HashedSegments) {
            error("HashedSegments is decode-only")
        }
    }

    private fun applyWire(wire: JsonWire) {
        val value0 = listOf(wire).mapNotNull { it?.videoID }.firstOrNull()
        value0?.let { videoId = it }
        val value1 = listOf(wire).mapNotNull { it?.segments }.flatMap { it ?: emptyList() }.takeIf { it.isNotEmpty() }
        val value2 = value1?.filterNotNull()?.takeIf { it.isNotEmpty() }
        value2?.let { segmentsValue = it }
    }
}
