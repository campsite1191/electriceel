package com.campsite1191.cove.media.youtubeapi.common.models.items

import com.campsite1191.cove.media.youtubeapi.common.models.TileItem
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder

@Serializable(with = ItemWrapper.JsonSerializer2::class)
class ItemWrapper {
    private var tileItemValue: TileItem? = null

    private var videoItemValue: VideoItem? = null

    private var musicItemValue: MusicItem? = null

    private var radioItemValue: RadioItem? = null

    private var channelItemValue: ChannelItem? = null

    private var playlistItemValue: PlaylistItem? = null

    val videoItem: VideoItem? get() = videoItemValue

    val musicItem: MusicItem? get() = musicItemValue

    val radioItem: RadioItem? get() = radioItemValue

    val channelItem: ChannelItem? get() = channelItemValue

    val playlistItem: PlaylistItem? get() = playlistItemValue

    val tileItem: TileItem? get() = tileItemValue

    fun isLive(): Boolean = videoItemValue?.isLive() ?: tileItemValue?.isLive() ?: false

    fun isUpcoming(): Boolean = videoItemValue?.isUpcoming() ?: tileItemValue?.isUpcoming() ?: false

    fun isMovie(): Boolean = videoItemValue?.isMovie() ?: tileItemValue?.isMovie() ?: false

    @Serializable
    internal data class JsonWire(
        val tileRenderer: TileItem? = null,
        val gridVideoRenderer: VideoItem? = null,
        val pivotVideoRenderer: VideoItem? = null,
        val compactVideoRenderer: VideoItem? = null,
        val tvMusicVideoRenderer: MusicItem? = null,
        val gridRadioRenderer: RadioItem? = null,
        val pivotRadioRenderer: RadioItem? = null,
        val compactRadioRenderer: RadioItem? = null,
        val gridChannelRenderer: ChannelItem? = null,
        val pivotChannelRenderer: ChannelItem? = null,
        val compactChannelRenderer: ChannelItem? = null,
        val gridPlaylistRenderer: PlaylistItem? = null,
        val pivotPlaylistRenderer: PlaylistItem? = null,
        val compactPlaylistRenderer: PlaylistItem? = null
    )

    internal object JsonSerializer2 : KSerializer<ItemWrapper> {
        override val descriptor: SerialDescriptor = JsonWire.serializer().descriptor
        override fun deserialize(decoder: Decoder): ItemWrapper = ItemWrapper().also { it.applyWire(JsonWire.serializer().deserialize(decoder)) }
        override fun serialize(encoder: Encoder, value: ItemWrapper) {
            error("ItemWrapper is decode-only")
        }
    }

    private fun applyWire(wire: JsonWire) {
        val value0 = listOf(wire).mapNotNull { it?.tileRenderer }.firstOrNull()
        value0?.let { tileItemValue = it }
        val value1 = listOf(wire).mapNotNull { it?.gridVideoRenderer }.firstOrNull()
        val value2 = listOf(wire).mapNotNull { it?.pivotVideoRenderer }.firstOrNull()
        val value3 = listOf(wire).mapNotNull { it?.compactVideoRenderer }.firstOrNull()
        val value4 = value1 ?: value2
        val value5 = value4 ?: value3
        value5?.let { videoItemValue = it }
        val value6 = listOf(wire).mapNotNull { it?.tvMusicVideoRenderer }.firstOrNull()
        value6?.let { musicItemValue = it }
        val value7 = listOf(wire).mapNotNull { it?.gridRadioRenderer }.firstOrNull()
        val value8 = listOf(wire).mapNotNull { it?.pivotRadioRenderer }.firstOrNull()
        val value9 = listOf(wire).mapNotNull { it?.compactRadioRenderer }.firstOrNull()
        val value10 = value7 ?: value8
        val value11 = value10 ?: value9
        value11?.let { radioItemValue = it }
        val value12 = listOf(wire).mapNotNull { it?.gridChannelRenderer }.firstOrNull()
        val value13 = listOf(wire).mapNotNull { it?.pivotChannelRenderer }.firstOrNull()
        val value14 = listOf(wire).mapNotNull { it?.compactChannelRenderer }.firstOrNull()
        val value15 = value12 ?: value13
        val value16 = value15 ?: value14
        value16?.let { channelItemValue = it }
        val value17 = listOf(wire).mapNotNull { it?.gridPlaylistRenderer }.firstOrNull()
        val value18 = listOf(wire).mapNotNull { it?.pivotPlaylistRenderer }.firstOrNull()
        val value19 = listOf(wire).mapNotNull { it?.compactPlaylistRenderer }.firstOrNull()
        val value20 = value17 ?: value18
        val value21 = value20 ?: value19
        value21?.let { playlistItemValue = it }
    }
}
