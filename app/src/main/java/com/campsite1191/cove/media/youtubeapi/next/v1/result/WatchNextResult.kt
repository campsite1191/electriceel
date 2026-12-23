package com.campsite1191.cove.media.youtubeapi.next.v1.result

import com.campsite1191.cove.media.googlecommon.common.converters.json.APP_JSON
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.nullable
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.JsonElement

import com.campsite1191.cove.media.youtubeapi.common.models.items.ItemWrapper
import com.campsite1191.cove.media.youtubeapi.common.models.items.VideoItem
import com.campsite1191.cove.media.youtubeapi.next.v1.models.ButtonStates
import com.campsite1191.cove.media.youtubeapi.next.v1.models.NextVideo
import com.campsite1191.cove.media.youtubeapi.next.v1.models.Playlist
import com.campsite1191.cove.media.youtubeapi.next.v1.models.SuggestedSection
import com.campsite1191.cove.media.youtubeapi.next.v1.models.VideoMetadata
import com.campsite1191.cove.media.youtubeapi.next.v1.models.VideoOwner

@Serializable(with = WatchNextResult.JsonSerializer2::class)
class WatchNextResult {
    /**
     * Sections == Rows in web app version
     */
    private var mSuggestedSections: List<SuggestedSection>? = null

     // youtube music format
    private var mVideoMetadata: VideoMetadata? = null

    private var mVideoOwner: VideoOwner? = null

     // present only on playlist
    private var mNextVideo: NextVideo? = null

     // V2
    private var mVideoDetails: VideoItem? = null

    private var mPlaylist: Playlist? = null

    private var mReplayItem: ItemWrapper? = null

    private var mButtonStates: ButtonStates? = null

    fun getSuggestedSections(): List<SuggestedSection>? = mSuggestedSections

    fun getVideoMetadata(): VideoMetadata? = mVideoMetadata

    fun getVideoOwner(): VideoOwner? = mVideoOwner

    fun getNextVideo(): NextVideo? = mNextVideo

    fun getPlaylist(): Playlist? = mPlaylist

    /**
     * Contains same info as video item<br/>
     * Used as the mark that next data is correct (other items might be empty).
     */
    fun getReplayItem(): ItemWrapper? = mReplayItem

    fun getButtonStates(): ButtonStates? = mButtonStates

    fun getVideoDetails(): VideoItem? = mVideoDetails

    @Serializable
    internal data class JsonWire(
            val contents: JsonWireContents? = null,
            val transportControls: JsonWireTransportControls? = null
    ) {

        @Serializable
        internal data class JsonWireContentsItem(
                val shelfRenderer: SuggestedSection? = null
        )

        @Serializable
        internal data class JsonWirePivot2(
                val contents: List<JsonWireContentsItem?>? = null
        )

        @Serializable
        internal data class JsonWireContentsItem2(
                val shelfRenderer: SuggestedSection? = null
        )

        @Serializable
        internal data class JsonWireSectionListRenderer(
                val contents: List<JsonWireContentsItem2?>? = null
        )

        @Serializable
        internal data class JsonWirePivot(
                val pivot: JsonWirePivot2? = null,
                val sectionListRenderer: JsonWireSectionListRenderer? = null
        )

        @Serializable
        internal data class JsonWireOwner(
                val videoOwnerRenderer: VideoOwner? = null
        )

        @Serializable
        internal data class JsonWireVideoMetadataRendererExtra(
                val owner: JsonWireOwner? = null
        )

        @Serializable(with = JsonWireVideoMetadataRenderer.NestedSerializer::class)
        internal data class JsonWireVideoMetadataRenderer(
            val whole: VideoMetadata? = null,
            val extra: JsonWireVideoMetadataRendererExtra? = null
        ) {
            internal object NestedSerializer : KSerializer<JsonWireVideoMetadataRenderer> {
                override val descriptor: SerialDescriptor = JsonElement.serializer().descriptor
                override fun deserialize(decoder: Decoder): JsonWireVideoMetadataRenderer {
                    val element = decoder.decodeSerializableValue(JsonElement.serializer())
                    return JsonWireVideoMetadataRenderer(
                        whole = APP_JSON.decodeFromJsonElement(VideoMetadata.serializer().nullable, element),
                        extra = APP_JSON.decodeFromJsonElement(JsonWireVideoMetadataRendererExtra.serializer(), element)
                    )
                }
                override fun serialize(encoder: Encoder, value: JsonWireVideoMetadataRenderer) {
                    error("JsonWireVideoMetadataRenderer is decode-only")
                }
            }
        }

        @Serializable
        internal data class JsonWireContentsItem4(
                val videoMetadataRenderer: JsonWireVideoMetadataRenderer? = null,
                val musicWatchMetadataRenderer: VideoMetadata? = null
        )

        @Serializable
        internal data class JsonWireItemSectionRenderer(
                val contents: List<JsonWireContentsItem4?>? = null
        )

        @Serializable
        internal data class JsonWireContentsItem3(
                val itemSectionRenderer: JsonWireItemSectionRenderer? = null
        )

        @Serializable
        internal data class JsonWireResults2(
                val contents: List<JsonWireContentsItem3?>? = null
        )

        @Serializable
        internal data class JsonWireResults(
                val results: JsonWireResults2? = null
        )

        @Serializable
        internal data class JsonWireNextVideoRenderer(
                val maybeHistoryEndpointRenderer: NextVideo? = null,
                val autoplayEndpointRenderer: NextVideo? = null
        )

        @Serializable
        internal data class JsonWireSetsItem(
                val nextVideoRenderer: JsonWireNextVideoRenderer? = null
        )

        @Serializable
        internal data class JsonWireAutoplay2(
                val sets: List<JsonWireSetsItem?>? = null,
                val replayVideoRenderer: ItemWrapper? = null
        )

        @Serializable
        internal data class JsonWireAutoplay(
                val autoplay: JsonWireAutoplay2? = null
        )

        @Serializable
        internal data class JsonWirePlaylist(
                val playlist: Playlist? = null
        )

        @Serializable
        internal data class JsonWireSingleColumnWatchNextResults(
                val pivot: JsonWirePivot? = null,
                val results: JsonWireResults? = null,
                val autoplay: JsonWireAutoplay? = null,
                val playlist: JsonWirePlaylist? = null
        )

        @Serializable
        internal data class JsonWireContents(
                val singleColumnWatchNextResults: JsonWireSingleColumnWatchNextResults? = null
        )

        @Serializable
        internal data class JsonWireTransportControls(
                val transportControlsRenderer: ButtonStates? = null
        )
    }

    internal object JsonSerializer2 : KSerializer<WatchNextResult> {
        override val descriptor: SerialDescriptor = JsonWire.serializer().descriptor
        override fun deserialize(decoder: Decoder): WatchNextResult =
            WatchNextResult().also { it.applyWire(JsonWire.serializer().deserialize(decoder)) }
        override fun serialize(encoder: Encoder, value: WatchNextResult) {
            error("WatchNextResult is decode-only")
        }
    }

    private fun applyWire(wire: JsonWire) {
        val value0 = listOf(wire).mapNotNull { it?.contents }.mapNotNull { it?.singleColumnWatchNextResults }.mapNotNull { it?.pivot }.mapNotNull { it?.pivot }.mapNotNull { it?.contents }.flatMap { it ?: emptyList() }.mapNotNull { it?.shelfRenderer }.takeIf { it.isNotEmpty() }
        val value1 = listOf(wire).mapNotNull { it?.contents }.mapNotNull { it?.singleColumnWatchNextResults }.mapNotNull { it?.pivot }.mapNotNull { it?.sectionListRenderer }.mapNotNull { it?.contents }.flatMap { it ?: emptyList() }.mapNotNull { it?.shelfRenderer }.takeIf { it.isNotEmpty() }
        val value2 = value0 ?: value1
        val value3 = value2?.filterNotNull()?.takeIf { it.isNotEmpty() }
        value3?.let { mSuggestedSections = it }
        val value4 = listOf(wire).mapNotNull { it?.contents }.mapNotNull { it?.singleColumnWatchNextResults }.mapNotNull { it?.results }.mapNotNull { it?.results }.mapNotNull { it?.contents }.mapNotNull { it?.getOrNull(0) }.mapNotNull { it?.itemSectionRenderer }.mapNotNull { it?.contents }.mapNotNull { it?.getOrNull(0) }.mapNotNull { it?.videoMetadataRenderer }.mapNotNull { it?.whole }.firstOrNull()
        val value5 = listOf(wire).mapNotNull { it?.contents }.mapNotNull { it?.singleColumnWatchNextResults }.mapNotNull { it?.results }.mapNotNull { it?.results }.mapNotNull { it?.contents }.mapNotNull { it?.getOrNull(0) }.mapNotNull { it?.itemSectionRenderer }.mapNotNull { it?.contents }.mapNotNull { it?.getOrNull(0) }.mapNotNull { it?.musicWatchMetadataRenderer }.firstOrNull()
        val value6 = value4 ?: value5
        value6?.let { mVideoMetadata = it }
        val value7 = listOf(wire).mapNotNull { it?.contents }.mapNotNull { it?.singleColumnWatchNextResults }.mapNotNull { it?.results }.mapNotNull { it?.results }.mapNotNull { it?.contents }.mapNotNull { it?.getOrNull(0) }.mapNotNull { it?.itemSectionRenderer }.mapNotNull { it?.contents }.mapNotNull { it?.getOrNull(0) }.mapNotNull { it?.videoMetadataRenderer }.mapNotNull { it?.extra?.owner }.mapNotNull { it?.videoOwnerRenderer }.firstOrNull()
        value7?.let { mVideoOwner = it }
        val value8 = listOf(wire).mapNotNull { it?.contents }.mapNotNull { it?.singleColumnWatchNextResults }.mapNotNull { it?.autoplay }.mapNotNull { it?.autoplay }.mapNotNull { it?.sets }.mapNotNull { it?.getOrNull(0) }.mapNotNull { it?.nextVideoRenderer }.mapNotNull { it?.maybeHistoryEndpointRenderer }.firstOrNull()
        val value9 = listOf(wire).mapNotNull { it?.contents }.mapNotNull { it?.singleColumnWatchNextResults }.mapNotNull { it?.autoplay }.mapNotNull { it?.autoplay }.mapNotNull { it?.sets }.mapNotNull { it?.getOrNull(0) }.mapNotNull { it?.nextVideoRenderer }.mapNotNull { it?.autoplayEndpointRenderer }.firstOrNull()
        val value10 = value8 ?: value9
        value10?.let { mNextVideo = it }
        val value11 = listOf(wire).mapNotNull { it?.contents }.mapNotNull { it?.singleColumnWatchNextResults }.mapNotNull { it?.playlist }.mapNotNull { it?.playlist }.firstOrNull()
        value11?.let { mPlaylist = it }
        val value12 = listOf(wire).mapNotNull { it?.contents }.mapNotNull { it?.singleColumnWatchNextResults }.mapNotNull { it?.autoplay }.mapNotNull { it?.autoplay }.mapNotNull { it?.replayVideoRenderer }.firstOrNull()
        value12?.let { mReplayItem = it }
        val value13 = listOf(wire).mapNotNull { it?.transportControls }.mapNotNull { it?.transportControlsRenderer }.firstOrNull()
        value13?.let { mButtonStates = it }
    }
}
