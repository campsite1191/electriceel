package com.campsite1191.cove.smartyoutubetv2.sabr.parser

import androidx.media3.common.C
import androidx.media3.test.utils.FakeExtractorInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.campsite1191.cove.smartyoutubetv2.sabr.parser.exceptions.BrokenPartError
import com.campsite1191.cove.smartyoutubetv2.sabr.parser.exceptions.BrokenResponseError
import com.campsite1191.cove.smartyoutubetv2.sabr.parser.exceptions.UnknownPartError
import com.campsite1191.cove.smartyoutubetv2.sabr.parser.misc.SabrExtractorInput
import com.campsite1191.cove.smartyoutubetv2.sabr.parser.models.AudioSelector
import com.campsite1191.cove.smartyoutubetv2.sabr.parser.ump.UMPPart
import com.campsite1191.cove.smartyoutubetv2.sabr.parser.ump.UMPPartId
import com.campsite1191.cove.smartyoutubetv2.sabr.protos.misc.FormatId
import com.campsite1191.cove.smartyoutubetv2.sabr.protos.videostreaming.FormatInitializationMetadata
import com.campsite1191.cove.smartyoutubetv2.sabr.protos.videostreaming.StreamerContext.ClientInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.io.ByteArrayOutputStream

/**
 * A response whose bytes don't read as UMP parts: the errors say where in the response it went wrong (see BrokenResponseError), and a
 * payload that isn't the protobuf its id says is one of them, not a failure of the connection
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [31])
class SabrStreamBrokenResponseTest {
    /**
     * The parts read before it, with their sizes, and the bytes the parts were read to: a read that went out of step in the middle
     */
    @Test
    fun anUnknownPartTellsThePartsBeforeIt() {
        val out = ByteArrayOutputStream()
        part(out, UMPPartId.FORMAT_INITIALIZATION_METADATA, formatMetadata())
        part(out, UNKNOWN_PART_ID, byteArrayOf(1, 2, 3))

        val error = readFailure(out.toByteArray())

        assertTrue(error is UnknownPartError)
        assertTrue(
            error.message,
            error.message!!.contains(
                "Unknown part encountered: id=" + UNKNOWN_PART_ID + " (" + UMPPartId.nameOf(UNKNOWN_PART_ID) + "), size=3"
            )
        )
        assertTrue(
            error.message,
            error.message!!.contains(
                ", after parts " + UMPPartId.FORMAT_INITIALIZATION_METADATA + ":" +
                    formatMetadata().size + " " + UNKNOWN_PART_ID + ":3"
            )
        )
    }

    /**
     * A response that isn't UMP from its first byte (a page, bytes the connection should have decoded) has no part before it
     */
    @Test
    fun aFirstPartThatIsUnknownHasOnlyItselfInTheTrail() {
        val out = ByteArrayOutputStream()
        part(out, UNKNOWN_PART_ID, byteArrayOf(60, 33, 68))

        val error = readFailure(out.toByteArray())

        assertTrue(error.message, error.message!!.contains(", after parts " + UNKNOWN_PART_ID + ":3"))
    }

    /**
     * The next response's parts start the trail again: the first part of this one isn't told after the last one's
     */
    @Test
    fun theTrailStartsAgainWithAResponse() {
        val sabrStream = newStream()
        val first = ByteArrayOutputStream()
        part(first, UMPPartId.FORMAT_INITIALIZATION_METADATA, formatMetadata())
        read(sabrStream, first.toByteArray())

        val second = ByteArrayOutputStream()
        part(second, UNKNOWN_PART_ID, byteArrayOf(9))

        try {
            read(sabrStream, second.toByteArray())
            fail("An unknown part is a broken response")
        } catch (error: BrokenResponseError) {
            assertTrue(error.message, error.message!!.contains(", after parts " + UNKNOWN_PART_ID + ":1"))
        }
    }

    /**
     * Its id is a known part's and its size is right: the bytes of its payload aren't the message (DMQEWB9B #1: "Protocol message tag
     * had invalid wire type" in a NextRequestPolicy)
     */
    @Test
    fun aPayloadThatIsNotItsMessageIsABrokenPart() {
        val out = ByteArrayOutputStream()
        // Field 15, wire type 7: no such wire type
        part(out, UMPPartId.NEXT_REQUEST_POLICY, byteArrayOf(0x7F))

        val error = readFailure(out.toByteArray())

        assertTrue(error is BrokenPartError)
        assertTrue(error.message, error.message!!.contains("InvalidProtocolBufferException"))
        assertTrue(error.message, error.message!!.contains(", after parts " + UMPPartId.NEXT_REQUEST_POLICY + ":1"))
    }

    /**
     * A size read out of step is past what an int holds (FVNAAYZD #15: -1721324469): it can't be skipped, which isn't a read that failed
     */
    @Test
    fun aNegativeSizeIsABrokenPart() {
        val part = UMPPart(87, -1_721_324_469, FakeExtractorInput.Builder().setData(ByteArray(16)).build())

        try {
            part.skip()
            fail("A negative size can't be skipped")
        } catch (error: BrokenPartError) {
            assertEquals("Cannot skip part with the id: 87, and size: -1721324469", error.message)
        }
    }

    /**
     * What the chunk source adds: what the response was
     */
    @Test
    fun theResponseIsToldAfterThePartsAndLeavesOutWhatIsNotKnown() {
        val error = UnknownPartError("Unknown part encountered: id=120, size=3, position=5")
        error.setPartTrail("120:3")
        error.setResponse("application/vnd.yt-ump", "gzip", 4_096, 1_024)

        assertEquals(
            "Unknown part encountered: id=120, size=3, position=5, after parts 120:3, content type: application/vnd.yt-ump" +
                ", content encoding: gzip, content length: 4096, loaded: 1024",
            error.message
        )

        error.setResponse(null, null, -1, -1)

        assertEquals("Unknown part encountered: id=120, size=3, position=5, after parts 120:3", error.message)
    }

    private fun readFailure(response: ByteArray): BrokenResponseError {
        try {
            read(newStream(), response)
        } catch (error: BrokenResponseError) {
            return error
        }

        fail("A response that doesn't read as parts is a broken response")

        throw AssertionError()
    }

    private fun formatMetadata(): ByteArray {
        return FormatInitializationMetadata.newBuilder()
            .setFormatId(FormatId.newBuilder().setItag(ITAG).build())
            .setMimeType("audio/mp4; codecs=\"mp4a.40.2\"")
            .build().toByteArray()
    }

    private fun newStream(): SabrStream {
        val sabrStream = SabrStream(
            "https://rr1---sn-primary.googlevideo.com/videoplayback", "", ClientInfo.getDefaultInstance(),
            1, -1, -1, null, false, "test", C.TIME_UNSET
        )
        sabrStream.setFormatSelector(AudioSelector("audio", false, FormatId.newBuilder().setItag(ITAG).build()))

        return sabrStream
    }

    /**
     * Ids and sizes below 128: a one-byte varint each
     */
    private fun part(out: ByteArrayOutputStream, partId: Int, payload: ByteArray) {
        out.write(partId)
        out.write(payload.size)
        out.write(payload)
    }

    private fun read(sabrStream: SabrStream, response: ByteArray) {
        val input = SabrExtractorInput(sabrStream)
        input.init(FakeExtractorInput.Builder().setData(response).build())
        val buffer = ByteArray(16)

        while (input.read(buffer, 0, buffer.size) != C.RESULT_END_OF_INPUT) {
            // Read to its end
        }
    }

    private companion object {
        private const val ITAG = 140
        private const val UNKNOWN_PART_ID = 120
    }
}
