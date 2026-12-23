package com.campsite1191.cove.media.youtubeapi.next.v1.models

import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder


@Serializable(with = Playlist.JsonSerializer2::class)
class Playlist {
    private var mTitle: String? = null

    private var mPlaylistId: String? = null

    private var mPlaylistIndex: Int = -1

    private var mTotalVideos: Int = 0

    fun getTitle(): String? = mTitle

    fun getPlaylistId(): String? = mPlaylistId

    fun getPlaylistIndex(): Int = mPlaylistIndex

    fun getTotalVideos(): Int = mTotalVideos

    @Serializable
    internal data class JsonWire(
            val title: String? = null,
            val playlistId: String? = null,
            val currentIndex: Int? = null,
            val totalVideos: Int? = null
    ) {
    }

    internal object JsonSerializer2 : KSerializer<Playlist> {
        override val descriptor: SerialDescriptor = JsonWire.serializer().descriptor
        override fun deserialize(decoder: Decoder): Playlist =
            Playlist().also { it.applyWire(JsonWire.serializer().deserialize(decoder)) }
        override fun serialize(encoder: Encoder, value: Playlist) {
            error("Playlist is decode-only")
        }
    }

    private fun applyWire(wire: JsonWire) {
        val value0 = listOf(wire).mapNotNull { it?.title }.firstOrNull()
        value0?.let { mTitle = it }
        val value1 = listOf(wire).mapNotNull { it?.playlistId }.firstOrNull()
        value1?.let { mPlaylistId = it }
        val value2 = listOf(wire).mapNotNull { it?.currentIndex }.firstOrNull()
        value2?.let { mPlaylistIndex = it }
        val value3 = listOf(wire).mapNotNull { it?.totalVideos }.firstOrNull()
        value3?.let { mTotalVideos = it }
    }
}
