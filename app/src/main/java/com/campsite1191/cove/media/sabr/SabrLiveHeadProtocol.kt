package com.campsite1191.cove.media.sabr

import android.util.Base64
import android.util.Log
import androidx.core.view.isNotEmpty
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaItemFormatInfo
import com.campsite1191.cove.media.sabr.manifest.SabrManifestBuilder
import com.campsite1191.cove.media.sabr.parser.misc.EnabledTrackTypes
import com.campsite1191.cove.media.sabr.parser.ump.UMPPartId
import com.campsite1191.cove.media.sabr.protos.misc.FormatId
import com.campsite1191.cove.media.sabr.protos.videostreaming.ClientAbrState
import com.campsite1191.cove.media.sabr.protos.videostreaming.LiveMetadata
import com.campsite1191.cove.media.sabr.protos.videostreaming.SabrRedirect
import com.campsite1191.cove.media.sabr.protos.videostreaming.StreamerContext
import com.campsite1191.cove.media.sabr.protos.videostreaming.VideoPlaybackAbrRequest
import com.campsite1191.cove.media.youtubeapi.videoinfo.SabrLiveHead
import java.io.DataInputStream
import java.io.EOFException
import java.io.IOException
import java.io.InputStream
import okio.ByteString.Companion.toByteString

/**
 * The SABR side of a live stream's head (see SabrLiveHead): the player's first request (its init chunk's, see
 * SabrManifest#createVideoPlaybackAbrRequest), audio only, and the live metadata its response starts with, before any media. The
 * HTTP is the app's.
 */
object SabrLiveHeadProtocol {
    private val TAG = SabrLiveHeadProtocol::class.java.simpleName

    /**
     * Of a response read for its live metadata, which comes before the media (seen in each response, 2026-11-15)
     */
    private const val MAX_READ_BYTES = 256 * 1024

    /**
     * What a response said: the head, or the URL the server sends the stream to, or neither (an error, the media came first)
     */
    class Result(
        val head: SabrLiveHead?,
        val redirectUrl: String?
    )

    /**
     * As the player's first request for its audio track (see SabrManifest#createVideoPlaybackAbrRequest): both tracks' formats named,
     * audio enabled
     */
    fun createRequestBody(
        videoPlaybackUstreamerConfig: String,
        `poToken`: String?,
        clientInfo: MediaItemFormatInfo.ClientInfo,
        audio: SabrLiveHead.Format,
        video: SabrLiveHead.Format?
    ): ByteArray {
        var streamerContext = StreamerContext(client_info = SabrManifestBuilder.createClientInfo(clientInfo))

        if (!poToken.isNullOrEmpty()) {
            streamerContext = streamerContext.copy(
                po_token = Base64.decode(poToken, Base64.URL_SAFE).toByteString()
            )
        }

        val request = VideoPlaybackAbrRequest(
            client_abr_state = ClientAbrState(
                sabr_force_max_network_interruption_duration_ms = 0L,
                playback_rate = 1f,
                player_time_ms = 0L,
                client_viewport_is_flexible = false,
                bandwidth_estimate = audio.bitrate.toLong(),
                drc_enabled = false,
                enabled_track_types_bitfield = EnabledTrackTypes.AUDIO_ONLY
            ),
            preferred_audio_format_ids = listOf(toFormatId(audio)),
            video_playback_ustreamer_config = Base64.decode(videoPlaybackUstreamerConfig, Base64.URL_SAFE).toByteString(),
            streamer_context = streamerContext,
            preferred_video_format_ids = if (video != null) listOf(toFormatId(video)) else emptyList()
        )

        return VideoPlaybackAbrRequest.ADAPTER.encode(request)
    }

    private fun toFormatId(format: SabrLiveHead.Format): FormatId = FormatId(
        itag = format.itag,
        // A live stream's formats have none: -1 named a format the server doesn't have, and it answered with a reload
        last_modified = if (format.lastModified > 0) format.lastModified else null,
        xtags = format.xtags?.takeIf { it.isNotEmpty() }
    )

    /**
     * Reads the response up to its live metadata (the rest is left unread, to be closed)
     */
    @Throws(IOException::class)
    fun readResponse(stream: InputStream): Result {
        val input = DataInputStream(stream)
        var read = 0L

        while (read < MAX_READ_BYTES) {
            val partId = readVarInt(input).toInt()

            if (partId == -1) {
                return Result(null, null) // the response ended
            }

            val size = readVarInt(input).toInt()

            if (size < 0) {
                throw EOFException("UMP part $partId without a size")
            }

            when (partId) {
                UMPPartId.LIVE_METADATA -> {
                    val metadata = LiveMetadata.ADAPTER.decode(readPart(input, size))
                    return Result(
                        SabrLiveHead(
                            metadata.head_sequence_number ?: 0,
                            metadata.head_sequence_time_ms ?: 0L,
                            metadata.wall_time_ms ?: 0L
                        ),
                        null
                    )
                }

                UMPPartId.SABR_REDIRECT -> {
                    val redirect = SabrRedirect.ADAPTER.decode(readPart(input, size))
                    return Result(null, redirect.redirect_url)
                }

                UMPPartId.SABR_ERROR,
                UMPPartId.RELOAD_PLAYER_RESPONSE,
                UMPPartId.MEDIA_HEADER,
                UMPPartId.MEDIA -> {
                    Log.e(TAG, String.format("UMP part %s before the live metadata", partId))
                    return Result(null, null)
                }

                else -> skipFully(input, size)
            }

            read += size
        }

        return Result(null, null)
    }

    @Throws(IOException::class)
    private fun readPart(input: DataInputStream, size: Int): ByteArray {
        val data = ByteArray(size)
        input.readFully(data)
        return data
    }

    @Throws(IOException::class)
    private fun skipFully(input: DataInputStream, size: Int) {
        var skipped = 0

        while (skipped < size) {
            var count = input.skipBytes(size - skipped)

            if (count <= 0) {
                if (input.read() == -1) {
                    throw EOFException("UMP part cut short")
                }
                count = 1
            }

            skipped += count
        }
    }

    /**
     * UMP's (see UMPDecoder#readVarInt), -1 at the end of the stream
     */
    @Throws(IOException::class)
    private fun readVarInt(input: DataInputStream): Long {
        val first = input.read()

        if (first == -1) {
            return -1
        }

        val size = if (first < 128) {
            1
        } else if (first < 192) {
            2
        } else if (first < 224) {
            3
        } else if (first < 240) {
            4
        } else {
            5
        }
        var result = 0L
        var shift = 0

        if (size != 5) {
            shift = 8 - size
            result = (first and ((1 shl shift) - 1)).toLong()
        }

        for (i in 1 until size) {
            val next = input.read()

            if (next == -1) {
                throw EOFException("UMP varint cut short")
            }

            result = result or (next.toLong() shl shift)
            shift += 8
        }

        return result
    }
}
