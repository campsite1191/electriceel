package com.campsite1191.cove.smartyoutubetv2.sabr

import android.util.Base64
import com.google.protobuf.ByteString
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaItemFormatInfo
import com.campsite1191.cove.smartyoutubetv2.sabr.manifest.SabrManifestBuilder
import com.campsite1191.cove.smartyoutubetv2.sabr.parser.misc.EnabledTrackTypes
import com.campsite1191.cove.smartyoutubetv2.sabr.parser.ump.UMPPartId
import com.campsite1191.cove.smartyoutubetv2.sabr.protos.misc.FormatId
import com.campsite1191.cove.smartyoutubetv2.sabr.protos.videostreaming.ClientAbrState
import com.campsite1191.cove.smartyoutubetv2.sabr.protos.videostreaming.LiveMetadata
import com.campsite1191.cove.smartyoutubetv2.sabr.protos.videostreaming.SabrRedirect
import com.campsite1191.cove.smartyoutubetv2.sabr.protos.videostreaming.StreamerContext
import com.campsite1191.cove.smartyoutubetv2.sabr.protos.videostreaming.VideoPlaybackAbrRequest
import android.util.Log
import com.campsite1191.cove.media.youtubeapi.videoinfo.SabrLiveHead
import java.io.DataInputStream
import java.io.EOFException
import java.io.IOException
import java.io.InputStream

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
        @JvmField val head: SabrLiveHead?,
        @JvmField val redirectUrl: String?
    )

    /**
     * As the player's first request for its audio track (see SabrManifest#createVideoPlaybackAbrRequest): both tracks' formats named,
     * audio enabled
     */
    @JvmStatic
    fun createRequestBody(
        videoPlaybackUstreamerConfig: String,
        `poToken`: String?,
        clientInfo: MediaItemFormatInfo.ClientInfo,
        audio: SabrLiveHead.Format,
        video: SabrLiveHead.Format?
    ): ByteArray {
        val streamerContext = StreamerContext.newBuilder()
            .setClientInfo(SabrManifestBuilder.createClientInfo(clientInfo))

        if (poToken != null && !poToken.isEmpty()) {
            streamerContext.setPoToken(ByteString.copyFrom(Base64.decode(poToken, Base64.URL_SAFE)))
        }

        val request = VideoPlaybackAbrRequest.newBuilder()
            .setClientAbrState(
                ClientAbrState.newBuilder()
                    .setSabrForceMaxNetworkInterruptionDurationMs(0L)
                    .setPlaybackRate(1f)
                    .setPlayerTimeMs(0L)
                    .setClientViewportIsFlexible(false)
                    .setBandwidthEstimate(audio.bitrate.toLong())
                    .setDrcEnabled(false)
                    .setEnabledTrackTypesBitfield(EnabledTrackTypes.AUDIO_ONLY)
                    .build()
            )
            .addPreferredAudioFormatIds(toFormatId(audio))
            .setVideoPlaybackUstreamerConfig(
                ByteString.copyFrom(Base64.decode(videoPlaybackUstreamerConfig, Base64.URL_SAFE))
            )
            .setStreamerContext(streamerContext.build())

        if (video != null) {
            request.addPreferredVideoFormatIds(toFormatId(video))
        }

        return request.build().toByteArray()
    }

    private fun toFormatId(format: SabrLiveHead.Format): FormatId {
        val formatId = FormatId.newBuilder()
            .setItag(format.itag)

        // A live stream's formats have none: -1 named a format the server doesn't have, and it answered with a reload
        if (format.lastModified > 0) {
            formatId.setLastModified(format.lastModified)
        }

        if (format.xtags != null && !format.xtags!!.isEmpty()) {
            formatId.setXtags(format.xtags)
        }

        return formatId.build()
    }

    /**
     * Reads the response up to its live metadata (the rest is left unread, to be closed)
     */
    @JvmStatic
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
                    val metadata = LiveMetadata.parseFrom(readPart(input, size))
                    return Result(
                        SabrLiveHead(
                            metadata.headSequenceNumber, metadata.headSequenceTimeMs,
                            metadata.wallTimeMs
                        ), null
                    )
                }
                UMPPartId.SABR_REDIRECT -> {
                    val redirect = SabrRedirect.parseFrom(readPart(input, size))
                    return Result(null, if (redirect.hasRedirectUrl()) redirect.redirectUrl else null)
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

        val size = if (first < 128) 1 else if (first < 192) 2 else if (first < 224) 3 else if (first < 240) 4 else 5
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
