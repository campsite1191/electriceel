package com.campsite1191.cove.smartyoutubetv2.sabr

import android.util.Base64
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaItemFormatInfo
import com.campsite1191.cove.smartyoutubetv2.sabr.parser.misc.EnabledTrackTypes
import com.campsite1191.cove.smartyoutubetv2.sabr.parser.ump.UMPPartId
import com.campsite1191.cove.smartyoutubetv2.sabr.protos.videostreaming.LiveMetadata
import com.campsite1191.cove.smartyoutubetv2.sabr.protos.videostreaming.SabrRedirect
import com.campsite1191.cove.smartyoutubetv2.sabr.protos.videostreaming.VideoPlaybackAbrRequest
import com.campsite1191.cove.media.youtubeapi.videoinfo.SabrLiveHead
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.Mockito.`when`
import org.mockito.Mockito.mock
import org.robolectric.annotation.Config
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.EOFException

/**
 * A live stream's head over SABR, for one whose formats have no URLs: the player's first request, and the live metadata its response
 * starts with
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [31])
class SabrLiveHeadProtocolTest {
    @Test
    fun theRequestAsksForTheAudioAndNamesTheVideo() {
        val request = VideoPlaybackAbrRequest.parseFrom(
            SabrLiveHeadProtocol.createRequestBody(
                USTREAMER_CONFIG, PO_TOKEN, clientInfo(), SabrLiveHead.Format(140, -1, null, 144_000),
                SabrLiveHead.Format(278, -1, null, 95_000)
            )
        )

        assertEquals(EnabledTrackTypes.AUDIO_ONLY, request.getClientAbrState().getEnabledTrackTypesBitfield())
        assertEquals(0, request.getClientAbrState().getPlayerTimeMs())
        assertEquals(144_000, request.getClientAbrState().getBandwidthEstimate())
        assertEquals(140, request.getPreferredAudioFormatIds(0).getItag())
        assertEquals(278, request.getPreferredVideoFormatIds(0).getItag())
        assertEquals(0, request.getSelectedFormatIdsCount())
        assertArrayEquals(Base64.decode(PO_TOKEN, Base64.URL_SAFE), request.getStreamerContext().getPoToken().toByteArray())
        assertArrayEquals(Base64.decode(USTREAMER_CONFIG, Base64.URL_SAFE), request.getVideoPlaybackUstreamerConfig().toByteArray())
        assertEquals("WEB", request.getStreamerContext().getClientInfo().getClientName().name)
    }

    /**
     * A live stream's formats have no lastModified: -1 named a format the server doesn't have, and it answered with a reload of the
     * player response (2026-11-15)
     */
    @Test
    fun anUnknownLastModifiedIsntSent() {
        val request = VideoPlaybackAbrRequest.parseFrom(
            SabrLiveHeadProtocol.createRequestBody(
                USTREAMER_CONFIG, null, clientInfo(), SabrLiveHead.Format(140, -1, null, 144_000),
                SabrLiveHead.Format(278, 1_766_955_883_819_090L, "CgcKAnZiEgEw", 95_000)
            )
        )

        assertFalse(request.getPreferredAudioFormatIds(0).hasLastModified())
        assertEquals(1_766_955_883_819_090L, request.getPreferredVideoFormatIds(0).getLastModified())
        assertEquals("CgcKAnZiEgEw", request.getPreferredVideoFormatIds(0).getXtags())
        assertFalse(request.getStreamerContext().hasPoToken())
    }

    /**
     * As the server sends it: the protection status and request parts first (their sizes in varints of each length), then the live
     * metadata, then the media, which isn't read
     */
    @Test
    fun readsTheHeadFromTheLiveMetadata() {
        val response = ByteArrayOutputStream()
        part(response, UMPPartId.STREAM_PROTECTION_STATUS, ByteArray(3))
        part(response, UMPPartId.PLAYBACK_START_POLICY, ByteArray(300)) // a 2-byte size
        part(response, UMPPartId.REQUEST_IDENTIFIER, ByteArray(20_000)) // a 3-byte size
        // Sizes in 4 and 5 bytes, as the decoder takes them for any value (a part that needs them is megabytes)
        response.write(UMPPartId.REQUEST_CANCELLATION_POLICY)
        response.write(byteArrayOf((0xE0 or 5).toByte(), 0, 0, 0))
        response.write(ByteArray(5))
        response.write(UMPPartId.SELECTABLE_FORMATS)
        response.write(byteArrayOf(0xF0.toByte(), 7, 0, 0, 0))
        response.write(ByteArray(7))
        part(
            response, UMPPartId.LIVE_METADATA,
            LiveMetadata.newBuilder()
                .setHeadSequenceNumber(HEAD_SEQUENCE)
                .setHeadSequenceTimeMs(HEAD_TIME_MS)
                .setWallTimeMs(WALL_TIME_MS)
                .build().toByteArray()
        )
        response.write(UMPPartId.MEDIA_HEADER) // cut short: never read
        val stream = ByteArrayInputStream(response.toByteArray())

        val result = SabrLiveHeadProtocol.readResponse(stream)

        assertEquals(HEAD_SEQUENCE, result.head!!.headSequenceNumber)
        assertEquals(HEAD_TIME_MS, result.head!!.headTimeMs)
        assertEquals(WALL_TIME_MS, result.head!!.wallTimeMs)
        assertNull(result.redirectUrl)
        assertEquals(1, stream.available())
    }

    @Test
    fun aRedirectIsFollowed() {
        val response = ByteArrayOutputStream()
        part(
            response, UMPPartId.SABR_REDIRECT,
            SabrRedirect.newBuilder()
                .setRedirectUrl("https://rr2---sn-other.googlevideo.com/videoplayback").build().toByteArray()
        )

        val result = SabrLiveHeadProtocol.readResponse(ByteArrayInputStream(response.toByteArray()))

        assertNull(result.head)
        assertEquals("https://rr2---sn-other.googlevideo.com/videoplayback", result.redirectUrl)
    }

    @Test
    fun noHeadWithoutLiveMetadataBeforeTheMedia() {
        for (partId in intArrayOf(UMPPartId.RELOAD_PLAYER_RESPONSE, UMPPartId.SABR_ERROR, UMPPartId.MEDIA_HEADER)) {
            val response = ByteArrayOutputStream()
            part(response, partId, ByteArray(4))
            part(response, UMPPartId.LIVE_METADATA, LiveMetadata.newBuilder().setHeadSequenceNumber(1).build().toByteArray())

            val result = SabrLiveHeadProtocol.readResponse(ByteArrayInputStream(response.toByteArray()))

            assertNull("part " + partId, result.head)
            assertNull("part " + partId, result.redirectUrl)
        }

        assertNull(SabrLiveHeadProtocol.readResponse(ByteArrayInputStream(ByteArray(0))).head)
    }

    @Test(expected = EOFException::class)
    fun aPartCutShortFails() {
        val response = ByteArrayOutputStream()
        response.write(UMPPartId.LIVE_METADATA)
        response.write(10)
        response.write(ByteArray(4))

        SabrLiveHeadProtocol.readResponse(ByteArrayInputStream(response.toByteArray()))
    }

    private fun clientInfo(): MediaItemFormatInfo.ClientInfo {
        val clientInfo = mock(MediaItemFormatInfo.ClientInfo::class.java)
        `when`(clientInfo.clientName).thenReturn("WEB")
        `when`(clientInfo.clientVersion).thenReturn("test")
        `when`(clientInfo.osName).thenReturn("")
        `when`(clientInfo.osVersion).thenReturn("")
        return clientInfo
    }

    /**
     * Its id and size as UMP varints (see UMPDecoder#readVarInt)
     */
    private fun part(out: ByteArrayOutputStream, partId: Int, payload: ByteArray) {
        writeVarInt(out, partId.toLong())
        writeVarInt(out, payload.size.toLong())
        out.write(payload)
    }

    private fun writeVarInt(out: ByteArrayOutputStream, value: Long) {
        if (value < 0x80) {
            out.write(value.toInt())
        } else if (value < 1L shl 14) {
            out.write(0x80 or (value and 0x3F).toInt())
            out.write((value shr 6).toInt())
        } else if (value < 1L shl 21) { // 3 bytes
            out.write(0xC0 or (value and 0x1F).toInt())
            out.write((value shr 5).toInt() and 0xFF)
            out.write((value shr 13).toInt())
        } else {
            throw IllegalArgumentException("A test part of " + value + " bytes")
        }
    }

    private companion object {
        private const val PO_TOKEN = "dG9rZW4"
        private const val USTREAMER_CONFIG = "CgQIARAB"
        private const val HEAD_SEQUENCE = 408_802
        private const val HEAD_TIME_MS = 2_043_944_253L
        private const val WALL_TIME_MS = 1_794_723_091_761L
    }
}
