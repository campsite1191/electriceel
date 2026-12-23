package com.campsite1191.cove.media.youtubeapi.videoinfo.models

import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder

import com.campsite1191.cove.media.googlecommon.common.models.items.Thumbnail

@Serializable(with = VideoDetails.JsonSerializer2::class)
class VideoDetails {
    private var mLengthSeconds: String? = null

    private var mTitle: String? = null

    private var mChannelId: String? = null

    private var mVideoId: String? = null

    private var mShortDescription: String? = null

    private var mViewCount: String? = null

    private var mAuthor: String? = null

    private var mIsLive = false

    private var mIsLiveContent = false

    private var mIsOwnerViewing = false

    private var mThumbnails: List<Thumbnail>? = null

    private var mIsLowLatencyLiveStream = false

    /**
     * Of a live stream. Null when the answer doesn't say (e.g. a video's).
     */
    private var mIsLiveDvrEnabled: Boolean? = null

    fun getLengthSeconds(): String? {
        return mLengthSeconds
    }

    fun getTitle(): String? {
        return mTitle
    }

    fun getChannelId(): String? {
        return mChannelId
    }

    fun getVideoId(): String? {
        return mVideoId
    }

    fun getShortDescription(): String? {
        return mShortDescription
    }

    fun getViewCount(): String? {
        return mViewCount
    }

    fun getAuthor(): String? {
        return mAuthor
    }

    /**
     * Live content != live translation
     */
    fun isLiveContent(): Boolean {
        return mIsLiveContent
    }

    /**
     * Live translation
     */
    fun isLive(): Boolean {
        return mIsLive
    }

    /**
     * Personal videos
     */
    fun isOwnerViewing(): Boolean {
        return mIsOwnerViewing
    }

    fun getThumbnails(): List<Thumbnail>? {
        return mThumbnails
    }

    fun isLowLatencyLiveStream(): Boolean {
        return mIsLowLatencyLiveStream
    }

    /**
     * A live stream with its DVR turned off (YouTube's "Station" is one): YouTube plays it at one position only, behind its head, and
     * answers a request for any other time with that one, so it can't be rewound (see MediaItemFormatInfo#isLiveDvrDisabled). Only
     * when the answer says so: one that doesn't say is taken for a stream that can be.
     */
    fun isLiveDvrDisabled(): Boolean {
        return mIsLive && mIsLiveDvrEnabled == false
    }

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
        override fun deserialize(decoder: Decoder): VideoDetails =
            VideoDetails().also { it.applyWire(JsonWire.serializer().deserialize(decoder)) }
        override fun serialize(encoder: Encoder, value: VideoDetails) {
            error("VideoDetails is decode-only")
        }
    }

    private fun applyWire(wire: JsonWire) {
        val value0 = listOf(wire).mapNotNull { it?.lengthSeconds }.firstOrNull()
        value0?.let { mLengthSeconds = it }
        val value1 = listOf(wire).mapNotNull { it?.title }.firstOrNull()
        value1?.let { mTitle = it }
        val value2 = listOf(wire).mapNotNull { it?.channelId }.firstOrNull()
        value2?.let { mChannelId = it }
        val value3 = listOf(wire).mapNotNull { it?.videoId }.firstOrNull()
        value3?.let { mVideoId = it }
        val value4 = listOf(wire).mapNotNull { it?.shortDescription }.firstOrNull()
        value4?.let { mShortDescription = it }
        val value5 = listOf(wire).mapNotNull { it?.viewCount }.firstOrNull()
        value5?.let { mViewCount = it }
        val value6 = listOf(wire).mapNotNull { it?.author }.firstOrNull()
        value6?.let { mAuthor = it }
        val value7 = listOf(wire).mapNotNull { it?.isLive }.firstOrNull()
        value7?.let { mIsLive = it }
        val value8 = listOf(wire).mapNotNull { it?.isLiveContent }.firstOrNull()
        value8?.let { mIsLiveContent = it }
        val value9 = listOf(wire).mapNotNull { it?.isOwnerViewing }.firstOrNull()
        value9?.let { mIsOwnerViewing = it }
        val value10 = listOf(wire).mapNotNull { it?.thumbnail }.mapNotNull { it?.thumbnails }.flatMap { it ?: emptyList() }.takeIf { it.isNotEmpty() }
        val value11 = value10?.filterNotNull()?.takeIf { it.isNotEmpty() }
        value11?.let { mThumbnails = it }
        val value12 = listOf(wire).mapNotNull { it?.isLowLatencyLiveStream }.firstOrNull()
        value12?.let { mIsLowLatencyLiveStream = it }
        val value13 = listOf(wire).mapNotNull { it?.isLiveDvrEnabled }.firstOrNull()
        value13?.let { mIsLiveDvrEnabled = it }
    }
}
