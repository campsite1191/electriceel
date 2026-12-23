package com.campsite1191.cove.media.youtubeapi.playlist.models

import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder


@Serializable(with = PlaylistInfoItem.JsonSerializer2::class)
class PlaylistInfoItem {
    companion object {
        private const val CONTAINS_SELECTED_NONE = "NONE"
        private const val CONTAINS_SELECTED_ALL = "ALL"
    }

    private var mPlaylistId: String? = null

    private var mTitle: String? = null

    private var mContainsSelected: String? = null

    fun getPlaylistId(): String? = mPlaylistId

    fun getTitle(): String? = mTitle

    fun getContainsSelected(): String? = mContainsSelected

    fun isSelected(): Boolean = CONTAINS_SELECTED_ALL == mContainsSelected

    @Serializable
    internal data class JsonWire(
            val playlistId: String? = null,
            val title: JsonWireTitle? = null,
            val containsSelectedVideos: String? = null
    ) {

        @Serializable
        internal data class JsonWireTitle(
                val simpleText: String? = null
        )
    }

    internal object JsonSerializer2 : KSerializer<PlaylistInfoItem> {
        override val descriptor: SerialDescriptor = JsonWire.serializer().descriptor
        override fun deserialize(decoder: Decoder): PlaylistInfoItem =
            PlaylistInfoItem().also { it.applyWire(JsonWire.serializer().deserialize(decoder)) }
        override fun serialize(encoder: Encoder, value: PlaylistInfoItem) {
            error("PlaylistInfoItem is decode-only")
        }
    }

    private fun applyWire(wire: JsonWire) {
        val value0 = listOf(wire).mapNotNull { it?.playlistId }.firstOrNull()
        value0?.let { mPlaylistId = it }
        val value1 = listOf(wire).mapNotNull { it?.title }.mapNotNull { it?.simpleText }.firstOrNull()
        value1?.let { mTitle = it }
        val value2 = listOf(wire).mapNotNull { it?.containsSelectedVideos }.firstOrNull()
        value2?.let { mContainsSelected = it }
    }
}
