package com.campsite1191.cove.media.sabr.chunk

import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.util.ParsableByteArray
import androidx.media3.common.util.Util
import androidx.media3.extractor.Extractor
import androidx.media3.extractor.ExtractorInput
import androidx.media3.extractor.ExtractorOutput
import androidx.media3.extractor.PositionHolder
import androidx.media3.extractor.SeekMap
import androidx.media3.extractor.TrackOutput
import java.io.IOException
import kotlin.properties.Delegates

/**
 * Extracts data from the RawCC container format. (Media3 dropped ExoPlayer 2's RawCcExtractor;
 * SABR's caption chunks still arrive in it.)
 */
class RawCcExtractor(private val format: Format) : Extractor {
    private val dataScratch = ParsableByteArray(SCRATCH_SIZE)

    private var trackOutput: TrackOutput by Delegates.notNull()

    private var parserState = STATE_READING_HEADER
    private var version = 0
    private var timestampUs: Long = 0
    private var remainingSampleCount = 0
    private var sampleBytesWritten = 0

    override fun init(output: ExtractorOutput) {
        output.seekMap(SeekMap.Unseekable(C.TIME_UNSET))
        trackOutput = output.track(0, C.TRACK_TYPE_TEXT)
        output.endTracks()
        trackOutput.format(format)
    }

    @Throws(IOException::class)
    override fun sniff(input: ExtractorInput): Boolean {
        dataScratch.reset(0)
        input.peekFully(dataScratch.getData(), 0, HEADER_SIZE)

        return dataScratch.readInt() == HEADER_ID
    }

    @Throws(IOException::class)
    override fun read(input: ExtractorInput, seekPosition: PositionHolder): Int {
        while (true) {
            when (parserState) {
                STATE_READING_HEADER -> {
                    if (parseHeader(input)) {
                        parserState = STATE_READING_TIMESTAMP_AND_COUNT
                    } else {
                        return Extractor.RESULT_END_OF_INPUT
                    }
                }

                STATE_READING_TIMESTAMP_AND_COUNT -> {
                    if (parseTimestampAndSampleCount(input)) {
                        parserState = STATE_READING_SAMPLES
                    } else {
                        parserState = STATE_READING_HEADER
                        return Extractor.RESULT_END_OF_INPUT
                    }
                }

                STATE_READING_SAMPLES -> {
                    parseSamples(input)
                    parserState = STATE_READING_TIMESTAMP_AND_COUNT
                    return Extractor.RESULT_CONTINUE
                }

                else -> throw IllegalStateException()
            }
        }
    }

    override fun seek(position: Long, timeUs: Long) {
        parserState = STATE_READING_HEADER
    }

    override fun release() {
        // Do nothing
    }

    @Throws(IOException::class)
    private fun parseHeader(input: ExtractorInput): Boolean {
        dataScratch.reset(0)

        return if (input.readFully(dataScratch.getData(), 0, HEADER_SIZE, true)) {
            if (dataScratch.readInt() != HEADER_ID) {
                throw IOException("Input not RawCC")
            }

            version = dataScratch.readUnsignedByte()
            // no versions use the flag fields yet
            true
        } else {
            false
        }
    }

    @Throws(IOException::class)
    private fun parseTimestampAndSampleCount(input: ExtractorInput): Boolean {
        dataScratch.reset(0)

        if (version == 0) {
            if (!input.readFully(dataScratch.getData(), 0, TIMESTAMP_SIZE_V0 + 1, true)) {
                return false
            }

            // version 0 timestamps are 45kHz, so we need to convert them into us
            timestampUs = dataScratch.readUnsignedInt() * 1000 / 45
        } else if (version == 1) {
            if (!input.readFully(dataScratch.getData(), 0, TIMESTAMP_SIZE_V1 + 1, true)) {
                return false
            }

            timestampUs = dataScratch.readLong()
        } else {
            throw IOException("Unsupported version number: $version")
        }

        remainingSampleCount = dataScratch.readUnsignedByte()
        sampleBytesWritten = 0
        return true
    }

    @Throws(IOException::class)
    private fun parseSamples(input: ExtractorInput) {
        while (remainingSampleCount > 0) {
            dataScratch.reset(0)
            input.readFully(dataScratch.getData(), 0, 3)

            trackOutput.sampleData(dataScratch, 3)
            sampleBytesWritten += 3
            remainingSampleCount--
        }

        if (sampleBytesWritten > 0) {
            trackOutput.sampleMetadata(timestampUs, C.BUFFER_FLAG_KEY_FRAME, sampleBytesWritten, 0, null)
        }
    }

    companion object {
        private const val SCRATCH_SIZE = 9
        private const val HEADER_SIZE = 8
        private val HEADER_ID = Util.getIntegerCodeForString("RCC\u0001")
        private const val TIMESTAMP_SIZE_V0 = 4
        private const val TIMESTAMP_SIZE_V1 = 8

        // Parser states.
        private const val STATE_READING_HEADER = 0
        private const val STATE_READING_TIMESTAMP_AND_COUNT = 1
        private const val STATE_READING_SAMPLES = 2
    }
}
