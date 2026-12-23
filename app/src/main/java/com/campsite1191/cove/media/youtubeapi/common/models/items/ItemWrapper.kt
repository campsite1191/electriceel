package com.campsite1191.cove.media.youtubeapi.common.models.items

import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder

import com.campsite1191.cove.media.youtubeapi.common.models.V2.TileItem

@Serializable(with = ItemWrapper.JsonSerializer2::class)
class ItemWrapper {
    private var mTileItem: TileItem? = null

    private var mVideoItem: VideoItem? = null

    private var mMusicItem: MusicItem? = null

    private var mRadioItem: RadioItem? = null

    private var mChannelItem: ChannelItem? = null

    private var mPlaylistItem: PlaylistItem? = null

    fun getVideoItem(): VideoItem? = mVideoItem

    fun getMusicItem(): MusicItem? = mMusicItem

    fun getRadioItem(): RadioItem? = mRadioItem

    fun getChannelItem(): ChannelItem? = mChannelItem

    fun getPlaylistItem(): PlaylistItem? = mPlaylistItem

    fun getTileItem(): TileItem? = mTileItem

    fun isLive(): Boolean = mVideoItem?.isLive() ?: mTileItem?.isLive() ?: false

    fun isUpcoming(): Boolean = mVideoItem?.isUpcoming() ?: mTileItem?.isUpcoming() ?: false

    fun isMovie(): Boolean = mVideoItem?.isMovie() ?: mTileItem?.isMovie() ?: false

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
    ) {
    }

    internal object JsonSerializer2 : KSerializer<ItemWrapper> {
        override val descriptor: SerialDescriptor = JsonWire.serializer().descriptor
        override fun deserialize(decoder: Decoder): ItemWrapper =
            ItemWrapper().also { it.applyWire(JsonWire.serializer().deserialize(decoder)) }
        override fun serialize(encoder: Encoder, value: ItemWrapper) {
            error("ItemWrapper is decode-only")
        }
    }

    private fun applyWire(wire: JsonWire) {
        val value0 = listOf(wire).mapNotNull { it?.tileRenderer }.firstOrNull()
        value0?.let { mTileItem = it }
        val value1 = listOf(wire).mapNotNull { it?.gridVideoRenderer }.firstOrNull()
        val value2 = listOf(wire).mapNotNull { it?.pivotVideoRenderer }.firstOrNull()
        val value3 = listOf(wire).mapNotNull { it?.compactVideoRenderer }.firstOrNull()
        val value4 = value1 ?: value2
        val value5 = value4 ?: value3
        value5?.let { mVideoItem = it }
        val value6 = listOf(wire).mapNotNull { it?.tvMusicVideoRenderer }.firstOrNull()
        value6?.let { mMusicItem = it }
        val value7 = listOf(wire).mapNotNull { it?.gridRadioRenderer }.firstOrNull()
        val value8 = listOf(wire).mapNotNull { it?.pivotRadioRenderer }.firstOrNull()
        val value9 = listOf(wire).mapNotNull { it?.compactRadioRenderer }.firstOrNull()
        val value10 = value7 ?: value8
        val value11 = value10 ?: value9
        value11?.let { mRadioItem = it }
        val value12 = listOf(wire).mapNotNull { it?.gridChannelRenderer }.firstOrNull()
        val value13 = listOf(wire).mapNotNull { it?.pivotChannelRenderer }.firstOrNull()
        val value14 = listOf(wire).mapNotNull { it?.compactChannelRenderer }.firstOrNull()
        val value15 = value12 ?: value13
        val value16 = value15 ?: value14
        value16?.let { mChannelItem = it }
        val value17 = listOf(wire).mapNotNull { it?.gridPlaylistRenderer }.firstOrNull()
        val value18 = listOf(wire).mapNotNull { it?.pivotPlaylistRenderer }.firstOrNull()
        val value19 = listOf(wire).mapNotNull { it?.compactPlaylistRenderer }.firstOrNull()
        val value20 = value17 ?: value18
        val value21 = value20 ?: value19
        value21?.let { mPlaylistItem = it }
    }
}
