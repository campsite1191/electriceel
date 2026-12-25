package com.campsite1191.cove.media.youtubeapi.videoinfo.models

import com.campsite1191.cove.media.googlecommon.common.models.items.Thumbnail
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder

@Serializable(with = VideoDetails.JsonSerializer2::class)
class VideoDetails {
    private var lengthSecondsValue: String? = null

    private var titleValue: String? = null

    private var channelIdValue: String? = null

    private var videoIdValue: String? = null

    private var shortDescriptionValue: String? = null

    private var viewCountValue: String? = null

    private var authorValue: String? = null

    private var isLiveValue = false

    private var isLiveContentValue = false

    private var isOwnerViewingValue = false

    private var thumbnailsValue: List<Thumbnail>? = null

    private var isLowLatencyLiveStreamValue = false

    /**
     * Of a live stream. Null when the answer doesn't say (e.g. a video's).
     */
    private var isLiveDvrEnabledValue: Boolean? = null

    val lengthSecondsProp: String? get() = lengthSecondsValue

    val titleProp: String? get() = titleValue

    val channelIdProp: String? get() = channelIdValue

    val videoIdProp: String? get() = videoIdValue

    val shortDescriptionProp: String? get() = shortDescriptionValue

    val viewCountProp: String? get() = viewCountValue

    val authorProp: String? get() = authorValue

    /**
     * Live content != live translation
     */
    fun isLiveContent(): Boolean = isLiveContentValue

    /**
     * Live translation
     */
    fun isLive(): Boolean = isLiveValue

    /**
     * Personal videos
     */
    fun isOwnerViewing(): Boolean = isOwnerViewingValue

    val thumbnailsProp: List<Thumbnail>? get() = thumbnailsValue

    fun isLowLatencyLiveStream(): Boolean = isLowLatencyLiveStreamValue

    /**
     * A live stream with its DVR turned off (YouTube's "Station" is one): YouTube plays it at one position only, behind its head, and
     * answers a request for any other time with that one, so it can't be rewound (see MediaItemFormatInfo#isLiveDvrDisabled). Only
     * when the answer says so: one that doesn't say is taken for a stream that can be.
     */
    fun isLiveDvrDisabled(): Boolean = isLiveValue && isLiveDvrEnabledValue == false

    @Serializable
    internal data class JsonWire(
        val lengthSeconds: String? = null,
        val title: String? = null,
        val channelId: String? = null,
        val videoId: String? = null,
        val shortDescription: String? = null,
        val viewCount: String? = null,
        val author: String? = null,
        val isLive: Boolean? = null,
        val isLiveContent: Boolean? = null,
        val isOwnerViewing: Boolean? = null,
        val thumbnail: JsonWireThumbnail? = null,
        val isLowLatencyLiveStream: Boolean? = null,
        val isLiveDvrEnabled: Boolean? = null
    ) {

        @Serializable
        internal data class JsonWireThumbnail(
            val thumbnails: List<Thumbnail?>? = null
        )
    }

    internal object JsonSerializer2 : KSerializer<VideoDetails> {
        override val descriptor: SerialDescriptor = JsonWire.serializer().descriptor
        override fun deserialize(decoder: Decoder): VideoDetails = VideoDetails().also { it.applyWire(JsonWire.serializer().deserialize(decoder)) }
        override fun serialize(encoder: Encoder, value: VideoDetails) {
            error("VideoDetails is decode-only")
        }
    }

    private fun applyWire(wire: JsonWire) {
        val value0 = listOf(wire).mapNotNull { it?.lengthSeconds }.firstOrNull()
        value0?.let { lengthSecondsValue = it }
        val value1 = listOf(wire).mapNotNull { it?.title }.firstOrNull()
        value1?.let { titleValue = it }
        val value2 = listOf(wire).mapNotNull { it?.channelId }.firstOrNull()
        value2?.let { channelIdValue = it }
        val value3 = listOf(wire).mapNotNull { it?.videoId }.firstOrNull()
        value3?.let { videoIdValue = it }
        val value4 = listOf(wire).mapNotNull { it?.shortDescription }.firstOrNull()
        value4?.let { shortDescriptionValue = it }
        val value5 = listOf(wire).mapNotNull { it?.viewCount }.firstOrNull()
        value5?.let { viewCountValue = it }
        val value6 = listOf(wire).mapNotNull { it?.author }.firstOrNull()
        value6?.let { authorValue = it }
        val value7 = listOf(wire).mapNotNull { it?.isLive }.firstOrNull()
        value7?.let { isLiveValue = it }
        val value8 = listOf(wire).mapNotNull { it?.isLiveContent }.firstOrNull()
        value8?.let { isLiveContentValue = it }
        val value9 = listOf(wire).mapNotNull { it?.isOwnerViewing }.firstOrNull()
        value9?.let { isOwnerViewingValue = it }
        val value10 = listOf(wire).mapNotNull { it?.thumbnail }.mapNotNull { it?.thumbnails }.flatMap { it ?: emptyList() }.takeIf { it.isNotEmpty() }
        val value11 = value10?.filterNotNull()?.takeIf { it.isNotEmpty() }
        value11?.let { thumbnailsValue = it }
        val value12 = listOf(wire).mapNotNull { it?.isLowLatencyLiveStream }.firstOrNull()
        value12?.let { isLowLatencyLiveStreamValue = it }
        val value13 = listOf(wire).mapNotNull { it?.isLiveDvrEnabled }.firstOrNull()
        value13?.let { isLiveDvrEnabledValue = it }
    }
}
