package com.campsite1191.cove.media.googlecommon.common.models.items

import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder

import com.campsite1191.cove.media.googlecommon.common.helpers.YouTubeHelper

@Serializable(with = Thumbnail.JsonSerializer2::class)
class Thumbnail {
    private var url: String? = null

    private var mWidth: Int = 0

    private var mHeight: Int = 0

    fun getUrl(): String? {
        // Fix urls without prefix
        val url = this.url

        if (url != null && url.startsWith("//")) {
            this.url = "https:$url"
        }

        this.url = YouTubeHelper.avatarBlockFix(this.url)

        return this.url
    }

    fun getWidth(): Int = mWidth

    fun getHeight(): Int = mHeight

    @Serializable
    internal data class JsonWire(
            val url: String? = null,
            val width: Int? = null,
            val height: Int? = null
    ) {
    }

    internal object JsonSerializer2 : KSerializer<Thumbnail> {
        override val descriptor: SerialDescriptor = JsonWire.serializer().descriptor
        override fun deserialize(decoder: Decoder): Thumbnail =
            Thumbnail().also { it.applyWire(JsonWire.serializer().deserialize(decoder)) }
        override fun serialize(encoder: Encoder, value: Thumbnail) {
            error("Thumbnail is decode-only")
        }
    }

    private fun applyWire(wire: JsonWire) {
        val value0 = listOf(wire).mapNotNull { it?.url }.firstOrNull()
        value0?.let { url = it }
        val value1 = listOf(wire).mapNotNull { it?.width }.firstOrNull()
        value1?.let { mWidth = it }
        val value2 = listOf(wire).mapNotNull { it?.height }.firstOrNull()
        value2?.let { mHeight = it }
    }
}
