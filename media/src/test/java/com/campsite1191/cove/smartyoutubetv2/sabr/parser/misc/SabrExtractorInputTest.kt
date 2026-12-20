package com.campsite1191.cove.smartyoutubetv2.sabr.parser.misc

import androidx.media3.common.C
import androidx.media3.test.utils.FakeExtractorInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.campsite1191.cove.smartyoutubetv2.sabr.parser.SabrStream
import com.campsite1191.cove.smartyoutubetv2.sabr.parser.exceptions.PoTokenError
import com.campsite1191.cove.smartyoutubetv2.sabr.parser.exceptions.SabrProtocolError
import com.campsite1191.cove.smartyoutubetv2.sabr.parser.models.VideoSelector
import com.campsite1191.cove.smartyoutubetv2.sabr.parser.parts.PoTokenStatusSabrPart.PoTokenStatus
import com.campsite1191.cove.smartyoutubetv2.sabr.parser.ump.UMPPartId
import com.campsite1191.cove.smartyoutubetv2.sabr.protos.misc.FormatId
import com.campsite1191.cove.smartyoutubetv2.sabr.protos.videostreaming.FormatInitializationMetadata
import com.campsite1191.cove.smartyoutubetv2.sabr.protos.videostreaming.MediaHeader
import com.campsite1191.cove.smartyoutubetv2.sabr.protos.videostreaming.SabrError
import com.campsite1191.cove.smartyoutubetv2.sabr.protos.videostreaming.StreamProtectionStatus
import com.campsite1191.cove.smartyoutubetv2.sabr.protos.videostreaming.StreamProtectionStatus.Status
import com.campsite1191.cove.smartyoutubetv2.sabr.protos.videostreaming.StreamerContext.ClientInfo
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.io.ByteArrayOutputStream

@RunWith(AndroidJUnit4::class)
@Config(sdk = [31])
class SabrExtractorInputTest {
    /**
     * Attestation required with the poToken sent: the server rejected it, and won't send media past its grace period
     */
    @Test
    fun aRejectedPoTokenFailsTheLoad() {
        assertEquals(PoTokenStatus.INVALID, readFailure(ATTESTATION, Status.ATTESTATION_REQUIRED).status)
    }

    /**
     * Attestation required with none sent: the client needs one
     */
    @Test
    fun aMissingPoTokenFailsTheLoad() {
        assertEquals(PoTokenStatus.MISSING, readFailure(null, Status.ATTESTATION_REQUIRED).status)
    }

    /**
     * A response each, pending and OK go on: the media still comes
     */
    @Test
    fun otherStatusesDontFailTheLoad() {
        assertEquals(C.RESULT_END_OF_INPUT, read(ATTESTATION, Status.ATTESTATION_PENDING))
        assertEquals(C.RESULT_END_OF_INPUT, read(null, Status.ATTESTATION_PENDING))
        assertEquals(C.RESULT_END_OF_INPUT, read(ATTESTATION, Status.OK))
        assertEquals(C.RESULT_END_OF_INPUT, read(null, Status.OK))
    }

    /**
     * Past its grace period with the poToken's attestation pending, the server answers each request at once with no media: the
     * player stalled at 0:59, and the same client's reload froze there (51AQC7FS, BQ0MY38T). The load fails as the media
     * stops coming, a poToken sent or not.
     */
    @Test
    fun pendingResponsesWithoutMediaFailTheLoad() {
        val input = SabrExtractorInput(newStream(ATTESTATION))
        readResponse(input, statusResponse(Status.ATTESTATION_PENDING))
        readResponse(input, statusResponse(Status.ATTESTATION_PENDING))

        assertEquals(PoTokenStatus.PENDING, readFailure(input, statusResponse(Status.ATTESTATION_PENDING)).status)

        val withoutAttestation = SabrExtractorInput(newStream(null))
        readResponse(withoutAttestation, statusResponse(Status.ATTESTATION_PENDING))
        readResponse(withoutAttestation, statusResponse(Status.ATTESTATION_PENDING))

        assertEquals(
            PoTokenStatus.PENDING_MISSING,
            readFailure(withoutAttestation, statusResponse(Status.ATTESTATION_PENDING)).status
        )
    }

    /**
     * Media in between: the responses without any were for another reason (e.g. a redirect), and the count starts over
     */
    @Test
    fun mediaBetweenPendingResponsesKeepsTheLoadGoing() {
        val input = SabrExtractorInput(newStream(ATTESTATION))
        readResponse(input, statusResponse(Status.ATTESTATION_PENDING))
        readResponse(input, statusResponse(Status.ATTESTATION_PENDING))

        assertArrayEquals(INIT_AND_MEDIA_DATA, readResponse(input, mediaResponse(Status.ATTESTATION_PENDING)))

        readResponse(input, statusResponse(Status.ATTESTATION_PENDING))
        readResponse(input, statusResponse(Status.ATTESTATION_PENDING))
    }

    /**
     * A seek cancels a chunk partway through a segment, leaving the input undisposed (see ContainerMediaChunk#load), and the next
     * chunk's response is read with it: from its own start, not through the cancelled response's segment. In the app the old segment
     * read the new response through the chunk source's one data source, swallowing its first bytes, and its next part was read out of
     * step: "Unknown part encountered" 95-786 ms after a seek in 15 of 16 cases (V9H5DRS0, AYTTSQJK, FVNAAYZD, RF6HBNNH, F8DMFX2M…).
     */
    @Test
    fun aResponseAfterACancelledOneIsReadFromItsStart() {
        val input = SabrExtractorInput(newStream(ATTESTATION))
        input.init(FakeExtractorInput.Builder().setData(mediaResponse(Status.OK)).build())
        input.read(ByteArray(2), 0, 2) // into the init segment, then cancelled

        assertArrayEquals(INIT_AND_MEDIA_DATA, readResponse(input, mediaResponse(Status.OK)))
    }

    /**
     * An init segment isn't the media: the server sends it past the grace period too (51AQC7FS: both tracks' to the reload at 0:59)
     */
    @Test
    fun anInitSegmentIsntTheMedia() {
        val input = SabrExtractorInput(newStream(ATTESTATION))
        readResponse(input, statusResponse(Status.ATTESTATION_PENDING))
        readResponse(input, statusResponse(Status.ATTESTATION_PENDING))

        assertEquals(PoTokenStatus.PENDING, readFailure(input, initSegmentResponse(Status.ATTESTATION_PENDING)).status)
    }

    /**
     * Attested, the server sends the media: a response without any is for another reason
     */
    @Test
    fun okResponsesWithoutMediaDontFailTheLoad() {
        val input = SabrExtractorInput(newStream(ATTESTATION))

        for (i in 0 until 5) {
            readResponse(input, statusResponse(Status.OK))
        }
    }

    /**
     * A live stream's response has none while the segment asked for doesn't exist yet (see DefaultSabrChunkSource)
     */
    @Test
    fun aLiveStreamsPendingResponsesWithoutMediaDontFailTheLoad() {
        val sabrStream = newStream(ATTESTATION)
        sabrStream.setLive(true)
        val input = SabrExtractorInput(sabrStream)

        for (i in 0 until 5) {
            readResponse(input, statusResponse(Status.ATTESTATION_PENDING))
        }
    }

    /**
     * The init chunk's response isn't a media one: it's cut at its init segment (see theInitChunkReadsUpToItsInitSegment)
     */
    @Test
    fun initResponsesDontCount() {
        val sabrStream = newStream(ATTESTATION)
        sabrStream.setInitRequest(true)
        val input = SabrExtractorInput(sabrStream)

        for (i in 0 until 5) {
            readResponse(input, statusResponse(Status.ATTESTATION_PENDING))
        }
    }

    /**
     * Read again past its end (the extractor may), a response is still one
     */
    @Test
    fun aResponseReadPastItsEndIsOne() {
        val input = SabrExtractorInput(newStream(ATTESTATION))
        input.init(FakeExtractorInput.Builder().setData(statusResponse(Status.ATTESTATION_PENDING)).build())

        for (i in 0 until 5) {
            assertEquals(C.RESULT_END_OF_INPUT, input.read(ByteArray(1), 0, 1))
        }

        input.dispose()
        readResponse(input, statusResponse(Status.ATTESTATION_PENDING))

        assertEquals(PoTokenStatus.PENDING, readFailure(input, statusResponse(Status.ATTESTATION_PENDING)).status)
    }

    /**
     * The server refused the request (e.g. its ustreamer config no longer applies): the load fails with what it said
     */
    @Test
    fun aSabrErrorFailsTheLoad() {
        val input = SabrExtractorInput(newStream())
        input.init(FakeExtractorInput.Builder().setData(sabrErrorResponse()).build())

        try {
            input.read(ByteArray(1), 0, 1)
            fail("No SabrProtocolError")
        } catch (e: SabrProtocolError) {
            assertEquals("sabr.malformed_config", e.type)
            assertEquals(2, e.action)
            assertEquals(400, e.statusCode)
        }
    }

    /**
     * The init chunk's request is answered with the init segment, then a media segment: only the init segment is read, the media
     * segment is left to the media chunk that asks for it
     */
    @Test
    fun theInitChunkReadsUpToItsInitSegment() {
        val sabrStream = newStream()
        sabrStream.setInitRequest(true)
        val response = FakeExtractorInput.Builder().setData(initResponse()).build()

        assertArrayEquals(INIT_DATA, readAll(sabrStream, response))
        // The media segment wasn't downloaded
        assertTrue(response.position < response.length)
    }

    /**
     * A media chunk's response is read whole, an init segment in it too
     */
    @Test
    fun aMediaChunkReadsTheWholeResponse() {
        val sabrStream = newStream()
        sabrStream.setInitRequest(false)
        val response = FakeExtractorInput.Builder().setData(initResponse()).build()
        val expected = INIT_DATA.copyOf(INIT_DATA.size + MEDIA_DATA.size)
        System.arraycopy(MEDIA_DATA, 0, expected, INIT_DATA.size, MEDIA_DATA.size)

        assertArrayEquals(expected, readAll(sabrStream, response))
        assertEquals(response.length.toLong(), response.position)
    }

    companion object {
        private const val ATTESTATION = "dG9rZW4"

        /**
         * A response that has only a SabrError, as the server sends it
         */
        @JvmStatic
        fun sabrErrorResponse(): ByteArray {
            val out = ByteArrayOutputStream()
            part(
                out, UMPPartId.SABR_ERROR, SabrError.newBuilder()
                    .setType("sabr.malformed_config")
                    .setAction(2)
                    .setError(com.campsite1191.cove.smartyoutubetv2.sabr.protos.videostreaming.Error.newBuilder().setStatusCode(400))
                    .build().toByteArray()
            )
            return out.toByteArray()
        }

        private const val ITAG = 315
        private val INIT_DATA = byteArrayOf(1, 2, 3, 4)
        private val MEDIA_DATA = byteArrayOf(5, 6, 7, 8, 9, 10)
        private val INIT_AND_MEDIA_DATA = byteArrayOf(1, 2, 3, 4, 5, 6, 7, 8, 9, 10)

        private fun newStream(): SabrStream {
            return newStream(null)
        }

        private fun newStream(attestation: String?): SabrStream {
            val sabrStream = SabrStream(
                "https://rr1---sn-primary.googlevideo.com/videoplayback", "", ClientInfo.getDefaultInstance(),
                -1, -1, -1, attestation, false, "test", 60_000
            )
            sabrStream.setFormatSelector(VideoSelector("video", false, FormatId.newBuilder().setItag(ITAG).build()))
            return sabrStream
        }

        /**
         * As the server sends it: the format's metadata, its init segment (header 0), then its first media segment (header 1)
         */
        private fun initResponse(): ByteArray {
            return formatResponse(true)
        }

        /**
         * The format's metadata and its init segment (header 0), then with the media, its first media segment (header 1)
         */
        private fun formatResponse(withMedia: Boolean): ByteArray {
            val formatId = FormatId.newBuilder().setItag(ITAG).build()
            val out = ByteArrayOutputStream()
            part(
                out, UMPPartId.FORMAT_INITIALIZATION_METADATA, FormatInitializationMetadata.newBuilder()
                    .setFormatId(formatId)
                    .setMimeType("video/webm; codecs=\"vp09.00.51.08\"")
                    .setEndSegmentNumber(10)
                    .setDurationUnits(50_000)
                    .setDurationTimescale(1_000)
                    .build().toByteArray()
            )
            segment(
                out, MediaHeader.newBuilder().setHeaderId(0).setFormatId(formatId).setIsInitSeg(true)
                    .setContentLength(INIT_DATA.size.toLong()).build(), 0, INIT_DATA
            )

            if (withMedia) {
                segment(
                    out, MediaHeader.newBuilder().setHeaderId(1).setFormatId(formatId).setSequenceNumber(1).setStartMs(0)
                        .setDurationMs(5_000L).setContentLength(MEDIA_DATA.size.toLong()).build(), 1, MEDIA_DATA
                )
            }

            return out.toByteArray()
        }

        /**
         * A response that has only the StreamProtectionStatus, as the server answers past the grace period
         */
        private fun statusResponse(status: Status): ByteArray {
            val out = ByteArrayOutputStream()
            part(out, UMPPartId.STREAM_PROTECTION_STATUS, StreamProtectionStatus.newBuilder().setStatus(status).build().toByteArray())
            return out.toByteArray()
        }

        /**
         * The StreamProtectionStatus, the format's metadata, its init segment and its first media segment
         */
        private fun mediaResponse(status: Status): ByteArray {
            val out = ByteArrayOutputStream()
            out.write(statusResponse(status))
            out.write(formatResponse(true))
            return out.toByteArray()
        }

        /**
         * The StreamProtectionStatus, the format's metadata and its init segment: no media
         */
        private fun initSegmentResponse(status: Status): ByteArray {
            val out = ByteArrayOutputStream()
            out.write(statusResponse(status))
            out.write(formatResponse(false))
            return out.toByteArray()
        }

        private fun segment(out: ByteArrayOutputStream, header: MediaHeader, headerId: Int, data: ByteArray) {
            part(out, UMPPartId.MEDIA_HEADER, header.toByteArray())
            val media = ByteArray(1 + data.size)
            media[0] = headerId.toByte()
            System.arraycopy(data, 0, media, 1, data.size)
            part(out, UMPPartId.MEDIA, media)
            part(out, UMPPartId.MEDIA_END, byteArrayOf(headerId.toByte()))
        }

        /**
         * Ids and sizes below 128: a one-byte varint each
         */
        private fun part(out: ByteArrayOutputStream, partId: Int, payload: ByteArray) {
            out.write(partId)
            out.write(payload.size)
            out.write(payload)
        }

        private fun readAll(sabrStream: SabrStream, response: FakeExtractorInput): ByteArray {
            val input = SabrExtractorInput(sabrStream)
            input.init(response)
            val result = ByteArrayOutputStream()
            val buffer = ByteArray(16)
            while (true) {
                val read = input.read(buffer, 0, buffer.size)
                if (read == C.RESULT_END_OF_INPUT) {
                    break
                }
                result.write(buffer, 0, read)
            }

            return result.toByteArray()
        }

        /**
         * As the adapters read a media chunk's response (see SabrMatroskaAdapter): to its end, then the input disposed
         */
        private fun readResponse(input: SabrExtractorInput, response: ByteArray): ByteArray {
            input.init(FakeExtractorInput.Builder().setData(response).build())
            val result = ByteArrayOutputStream()
            val buffer = ByteArray(16)

            try {
                while (true) {
                    val read = input.read(buffer, 0, buffer.size)
                    if (read == C.RESULT_END_OF_INPUT) {
                        break
                    }
                    result.write(buffer, 0, read)
                }
            } finally {
                input.dispose()
            }

            return result.toByteArray()
        }

        private fun readFailure(input: SabrExtractorInput, response: ByteArray): PoTokenError {
            try {
                readResponse(input, response)
            } catch (e: PoTokenError) {
                return e
            }

            throw AssertionError("No PoTokenError")
        }

        private fun readFailure(attestation: String?, status: Status): PoTokenError {
            try {
                read(attestation, status)
            } catch (e: PoTokenError) {
                return e
            }

            throw AssertionError("No PoTokenError for $status")
        }

        /**
         * A response that has only the StreamProtectionStatus
         */
        private fun read(attestation: String?, status: Status): Int {
            val sabrStream = SabrStream(
                "https://rr1---sn-primary.googlevideo.com/videoplayback", "", ClientInfo.getDefaultInstance(),
                -1, -1, -1, attestation, false, "test", 60_000
            )
            val input = SabrExtractorInput(sabrStream)
            val payload = StreamProtectionStatus.newBuilder().setStatus(status).build().toByteArray()
            // Both are below 128: a one-byte varint each
            val response = ByteArray(2 + payload.size)
            response[0] = UMPPartId.STREAM_PROTECTION_STATUS.toByte()
            response[1] = payload.size.toByte()
            System.arraycopy(payload, 0, response, 2, payload.size)

            input.init(FakeExtractorInput.Builder().setData(response).build())

            return input.read(ByteArray(1), 0, 1)
        }
    }
}
