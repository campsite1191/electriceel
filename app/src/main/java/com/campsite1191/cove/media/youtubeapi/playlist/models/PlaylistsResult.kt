package com.campsite1191.cove.media.youtubeapi.playlist.models

import androidx.core.view.isNotEmpty
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder

@Serializable(with = PlaylistsResult.JsonSerializer2::class)
class PlaylistsResult {
    private var mPlaylists: List<PlaylistInfoItem>? = null

    fun getPlaylists(): List<PlaylistInfoItem>? = mPlaylists

    @Serializable
    internal data class JsonWire(
        val contents: List<JsonWireContentsItem?>? = null
    ) {

        @Serializable
        internal data class JsonWirePlaylistsItem(
            val playlistAddToOptionRenderer: PlaylistInfoItem? = null
        )

        @Serializable
        internal data class JsonWireAddToPlaylistRenderer(
            val playlists: List<JsonWirePlaylistsItem?>? = null
        )

        @Serializable
        internal data class JsonWireContentsItem(
            val addToPlaylistRenderer: JsonWireAddToPlaylistRenderer? = null
        )
    }

    internal object JsonSerializer2 : KSerializer<PlaylistsResult> {
        override val descriptor: SerialDescriptor = JsonWire.serializer().descriptor
        override fun deserialize(decoder: Decoder): PlaylistsResult = PlaylistsResult().also { it.applyWire(JsonWire.serializer().deserialize(decoder)) }
        override fun serialize(encoder: Encoder, value: PlaylistsResult) {
            error("PlaylistsResult is decode-only")
        }
    }

    private fun applyWire(wire: JsonWire) {
        val value0 = listOf(wire).mapNotNull { it?.contents }.mapNotNull { it?.getOrNull(0) }.mapNotNull { it?.addToPlaylistRenderer }.mapNotNull { it?.playlists }.flatMap { it ?: emptyList() }.mapNotNull { it?.playlistAddToOptionRenderer }.takeIf { it.isNotEmpty() }
        val value1 = value0?.filterNotNull()?.takeIf { it.isNotEmpty() }
        value1?.let { mPlaylists = it }
    }
}
