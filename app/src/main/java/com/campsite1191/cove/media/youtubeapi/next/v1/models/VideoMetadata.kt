package com.campsite1191.cove.media.youtubeapi.next.v1.models

import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder

import com.campsite1191.cove.media.googlecommon.common.helpers.ServiceHelper
import com.campsite1191.cove.media.googlecommon.common.models.items.Thumbnail

@Serializable(with = VideoMetadata.JsonSerializer2::class)
class VideoMetadata {
    companion object {
        const val LIKE_STATUS_LIKE = "LIKE"
        const val LIKE_STATUS_DISLIKE = "DISLIKE"
        const val LIKE_STATUS_INDIFFERENT = "INDIFFERENT"
    }

    private var mThumbnails: List<Thumbnail>? = null

    private var mVideoId: String? = null

    private var mLikeStatus: String? = null

    private var mTitle: String? = null

    private var mShortViewCount1: String? = null

    private var mShortViewCount2: String? = null

    private var mViewCount1: String? = null

    private var mViewCount2: String? = null

    private var mLikesCount: String? = null

    private var mDislikesCount: String? = null

    private var mDescription: String? = null

    private var mPublishedTime: String? = null

    private var mPublishedDate: String? = null

    private var mPercentWatched: Int = 0

    private var mIsLive: Boolean = false

    private var mUpcomingBadge: String? = null

    /**
     * Appeared in YouTube Music
     */
    private var mByLine: String? = null

    /**
     * Appeared in YouTube Music
     */
    private var mAlbumName: String? = null

    fun getVideoId(): String? = mVideoId

    fun getLikeStatus(): String? = mLikeStatus

    fun getTitle(): String? = mTitle

    fun getShortViewCount(): CharSequence? {
        // On live streams short view counter is absent
        return if (mShortViewCount1 != null) ServiceHelper.combineText(mShortViewCount1, mShortViewCount2) else getViewCount()
    }

    fun getViewCount(): CharSequence? = ServiceHelper.combineText(mViewCount1, mViewCount2)

    fun getLikesCount(): String? = mLikesCount

    fun getDislikesCount(): String? = mDislikesCount

    fun getDescription(): String? = mDescription

    fun getPublishedTime(): String? = mPublishedTime

    fun getPublishedDate(): String? = mPublishedDate

    fun getPercentWatched(): Int = mPercentWatched

    fun isLive(): Boolean = mIsLive

    fun getThumbnails(): List<Thumbnail>? = mThumbnails

    fun isUpcoming(): Boolean = mUpcomingBadge != null

    /**
     * Appeared in YouTube Music
     */
    fun getByLine(): String? = mByLine

    /**
     * Appeared in YouTube Music
     */
    fun getAlbumName(): String? = mAlbumName

    @Serializable
    internal data class JsonWire(
            val owner: JsonWireOwner? = null,
            val videoId: String? = null,
            val likeStatus: String? = null,
            val title: JsonWireTitle? = null,
            val viewCount: JsonWireViewCount? = null,
            val shortViewCountText: JsonWireShortViewCountText? = null,
            val viewCountText: JsonWireViewCountText? = null,
            val likesCount: JsonWireLikesCount? = null,
            val dislikesCount: JsonWireDislikesCount? = null,
            val description: JsonWireDescription? = null,
            val publishedTimeText: JsonWirePublishedTimeText? = null,
            val dateText: JsonWireDateText? = null,
            val thumbnailOverlays: List<JsonWireThumbnailOverlaysItem?>? = null,
            val badges: List<JsonWireBadgesItem?>? = null,
            val byline: JsonWireByline? = null,
            val albumName: JsonWireAlbumName? = null
    ) {

        @Serializable
        internal data class JsonWireThumbnail(
                val thumbnails: List<Thumbnail?>? = null
        )

        @Serializable
        internal data class JsonWireVideoOwnerRenderer(
                val thumbnail: JsonWireThumbnail? = null
        )

        @Serializable
        internal data class JsonWireOwner(
                val videoOwnerRenderer: JsonWireVideoOwnerRenderer? = null
        )

        @Serializable
        internal data class JsonWireRunsItem(
                val text: String? = null
        )

        @Serializable
        internal data class JsonWireTitle(
                val simpleText: String? = null,
                val runs: List<JsonWireRunsItem?>? = null
        )

        @Serializable
        internal data class JsonWireShortViewCount(
                val simpleText: String? = null
        )

        @Serializable
        internal data class JsonWireRunsItem2(
                val text: String? = null
        )

        @Serializable
        internal data class JsonWireViewCount2(
                val simpleText: String? = null,
                val runs: List<JsonWireRunsItem2?>? = null
        )

        @Serializable
        internal data class JsonWireVideoViewCountRenderer(
                val shortViewCount: JsonWireShortViewCount? = null,
                val viewCount: JsonWireViewCount2? = null,
                val isLive: Boolean? = null
        )

        @Serializable
        internal data class JsonWireViewCount(
                val videoViewCountRenderer: JsonWireVideoViewCountRenderer? = null
        )

        @Serializable
        internal data class JsonWireRunsItem3(
                val text: String? = null
        )

        @Serializable
        internal data class JsonWireShortViewCountText(
                val runs: List<JsonWireRunsItem3?>? = null
        )

        @Serializable
        internal data class JsonWireRunsItem4(
                val text: String? = null
        )

        @Serializable
        internal data class JsonWireViewCountText(
                val simpleText: String? = null,
                val runs: List<JsonWireRunsItem4?>? = null
        )

        @Serializable
        internal data class JsonWireRunsItem5(
                val text: String? = null
        )

        @Serializable
        internal data class JsonWireLikesCount(
                val simpleText: String? = null,
                val runs: List<JsonWireRunsItem5?>? = null
        )

        @Serializable
        internal data class JsonWireRunsItem6(
                val text: String? = null
        )

        @Serializable
        internal data class JsonWireDislikesCount(
                val simpleText: String? = null,
                val runs: List<JsonWireRunsItem6?>? = null
        )

        @Serializable
        internal data class JsonWireRunsItem7(
                val text: String? = null
        )

        @Serializable
        internal data class JsonWireDescription(
                val simpleText: String? = null,
                val runs: List<JsonWireRunsItem7?>? = null
        )

        @Serializable
        internal data class JsonWireRunsItem8(
                val text: String? = null
        )

        @Serializable
        internal data class JsonWirePublishedTimeText(
                val simpleText: String? = null,
                val runs: List<JsonWireRunsItem8?>? = null
        )

        @Serializable
        internal data class JsonWireRunsItem9(
                val text: String? = null
        )

        @Serializable
        internal data class JsonWireDateText(
                val simpleText: String? = null,
                val runs: List<JsonWireRunsItem9?>? = null
        )

        @Serializable
        internal data class JsonWireThumbnailOverlayResumePlaybackRenderer(
                val percentDurationWatched: Int? = null
        )

        @Serializable
        internal data class JsonWireThumbnailOverlaysItem(
                val thumbnailOverlayResumePlaybackRenderer: JsonWireThumbnailOverlayResumePlaybackRenderer? = null
        )

        @Serializable
        internal data class JsonWireLabel(
                val simpleText: String? = null
        )

        @Serializable
        internal data class JsonWireUpcomingEventBadge(
                val label: JsonWireLabel? = null
        )

        @Serializable
        internal data class JsonWireBadgesItem(
                val upcomingEventBadge: JsonWireUpcomingEventBadge? = null
        )

        @Serializable
        internal data class JsonWireRunsItem10(
                val text: String? = null
        )

        @Serializable
        internal data class JsonWireByline(
                val runs: List<JsonWireRunsItem10?>? = null
        )

        @Serializable
        internal data class JsonWireAlbumName(
                val simpleText: String? = null
        )
    }

    internal object JsonSerializer2 : KSerializer<VideoMetadata> {
        override val descriptor: SerialDescriptor = JsonWire.serializer().descriptor
        override fun deserialize(decoder: Decoder): VideoMetadata =
            VideoMetadata().also { it.applyWire(JsonWire.serializer().deserialize(decoder)) }
        override fun serialize(encoder: Encoder, value: VideoMetadata) {
            error("VideoMetadata is decode-only")
        }
    }

    private fun applyWire(wire: JsonWire) {
        val value0 = listOf(wire).mapNotNull { it?.owner }.mapNotNull { it?.videoOwnerRenderer }.mapNotNull { it?.thumbnail }.mapNotNull { it?.thumbnails }.flatMap { it ?: emptyList() }.takeIf { it.isNotEmpty() }
        val value1 = value0?.filterNotNull()?.takeIf { it.isNotEmpty() }
        value1?.let { mThumbnails = it }
        val value2 = listOf(wire).mapNotNull { it?.videoId }.firstOrNull()
        value2?.let { mVideoId = it }
        val value3 = listOf(wire).mapNotNull { it?.likeStatus }.firstOrNull()
        value3?.let { mLikeStatus = it }
        val value4 = listOf(wire).mapNotNull { it?.title }.mapNotNull { it?.simpleText }.firstOrNull()
        val value5 = listOf(wire).mapNotNull { it?.title }.mapNotNull { it?.runs }.mapNotNull { it?.getOrNull(0) }.mapNotNull { it?.text }.firstOrNull()
        val value6 = value4 ?: value5
        value6?.let { mTitle = it }
        val value7 = listOf(wire).mapNotNull { it?.viewCount }.mapNotNull { it?.videoViewCountRenderer }.mapNotNull { it?.shortViewCount }.mapNotNull { it?.simpleText }.firstOrNull()
        val value8 = listOf(wire).mapNotNull { it?.shortViewCountText }.mapNotNull { it?.runs }.mapNotNull { it?.getOrNull(0) }.mapNotNull { it?.text }.firstOrNull()
        val value9 = value7 ?: value8
        value9?.let { mShortViewCount1 = it }
        val value10 = listOf(wire).mapNotNull { it?.shortViewCountText }.mapNotNull { it?.runs }.mapNotNull { it?.getOrNull(1) }.mapNotNull { it?.text }.firstOrNull()
        value10?.let { mShortViewCount2 = it }
        val value11 = listOf(wire).mapNotNull { it?.viewCount }.mapNotNull { it?.videoViewCountRenderer }.mapNotNull { it?.viewCount }.mapNotNull { it?.simpleText }.firstOrNull()
        val value12 = listOf(wire).mapNotNull { it?.viewCountText }.mapNotNull { it?.simpleText }.firstOrNull()
        val value13 = listOf(wire).mapNotNull { it?.viewCount }.mapNotNull { it?.videoViewCountRenderer }.mapNotNull { it?.viewCount }.mapNotNull { it?.runs }.mapNotNull { it?.getOrNull(0) }.mapNotNull { it?.text }.firstOrNull()
        val value14 = listOf(wire).mapNotNull { it?.viewCountText }.mapNotNull { it?.runs }.mapNotNull { it?.getOrNull(0) }.mapNotNull { it?.text }.firstOrNull()
        val value15 = value11 ?: value12
        val value16 = value15 ?: value13
        val value17 = value16 ?: value14
        value17?.let { mViewCount1 = it }
        val value18 = listOf(wire).mapNotNull { it?.viewCount }.mapNotNull { it?.videoViewCountRenderer }.mapNotNull { it?.viewCount }.mapNotNull { it?.runs }.mapNotNull { it?.getOrNull(1) }.mapNotNull { it?.text }.firstOrNull()
        val value19 = listOf(wire).mapNotNull { it?.viewCountText }.mapNotNull { it?.runs }.mapNotNull { it?.getOrNull(1) }.mapNotNull { it?.text }.firstOrNull()
        val value20 = value18 ?: value19
        value20?.let { mViewCount2 = it }
        val value21 = listOf(wire).mapNotNull { it?.likesCount }.mapNotNull { it?.simpleText }.firstOrNull()
        val value22 = listOf(wire).mapNotNull { it?.likesCount }.mapNotNull { it?.runs }.mapNotNull { it?.getOrNull(0) }.mapNotNull { it?.text }.firstOrNull()
        val value23 = value21 ?: value22
        value23?.let { mLikesCount = it }
        val value24 = listOf(wire).mapNotNull { it?.dislikesCount }.mapNotNull { it?.simpleText }.firstOrNull()
        val value25 = listOf(wire).mapNotNull { it?.dislikesCount }.mapNotNull { it?.runs }.mapNotNull { it?.getOrNull(0) }.mapNotNull { it?.text }.firstOrNull()
        val value26 = value24 ?: value25
        value26?.let { mDislikesCount = it }
        val value27 = listOf(wire).mapNotNull { it?.description }.mapNotNull { it?.simpleText }.firstOrNull()
        val value28 = listOf(wire).mapNotNull { it?.description }.mapNotNull { it?.runs }.mapNotNull { it?.getOrNull(0) }.mapNotNull { it?.text }.firstOrNull()
        val value29 = value27 ?: value28
        value29?.let { mDescription = it }
        val value30 = listOf(wire).mapNotNull { it?.publishedTimeText }.mapNotNull { it?.simpleText }.firstOrNull()
        val value31 = listOf(wire).mapNotNull { it?.publishedTimeText }.mapNotNull { it?.runs }.mapNotNull { it?.getOrNull(0) }.mapNotNull { it?.text }.firstOrNull()
        val value32 = value30 ?: value31
        value32?.let { mPublishedTime = it }
        val value33 = listOf(wire).mapNotNull { it?.dateText }.mapNotNull { it?.simpleText }.firstOrNull()
        val value34 = listOf(wire).mapNotNull { it?.dateText }.mapNotNull { it?.runs }.mapNotNull { it?.getOrNull(0) }.mapNotNull { it?.text }.firstOrNull()
        val value35 = value33 ?: value34
        value35?.let { mPublishedDate = it }
        val value36 = listOf(wire).mapNotNull { it?.thumbnailOverlays }.mapNotNull { it?.getOrNull(0) }.mapNotNull { it?.thumbnailOverlayResumePlaybackRenderer }.mapNotNull { it?.percentDurationWatched }.firstOrNull()
        value36?.let { mPercentWatched = it }
        val value37 = listOf(wire).mapNotNull { it?.viewCount }.mapNotNull { it?.videoViewCountRenderer }.mapNotNull { it?.isLive }.firstOrNull()
        value37?.let { mIsLive = it }
        val value38 = listOf(wire).mapNotNull { it?.badges }.mapNotNull { it?.getOrNull(0) }.mapNotNull { it?.upcomingEventBadge }.mapNotNull { it?.label }.mapNotNull { it?.simpleText }.firstOrNull()
        value38?.let { mUpcomingBadge = it }
        val value39 = listOf(wire).mapNotNull { it?.byline }.mapNotNull { it?.runs }.mapNotNull { it?.getOrNull(0) }.mapNotNull { it?.text }.firstOrNull()
        value39?.let { mByLine = it }
        val value40 = listOf(wire).mapNotNull { it?.albumName }.mapNotNull { it?.simpleText }.firstOrNull()
        value40?.let { mAlbumName = it }
    }
}
