package com.google.android.exoplayer2.source.sabr.chunk;

import androidx.media3.common.C;
import androidx.media3.common.Format;
import androidx.media3.common.ParserException;
import androidx.media3.common.util.ParsableByteArray;
import androidx.media3.common.util.Util;
import androidx.media3.extractor.Extractor;
import androidx.media3.extractor.ExtractorInput;
import androidx.media3.extractor.ExtractorOutput;
import androidx.media3.extractor.PositionHolder;
import androidx.media3.extractor.SeekMap;
import androidx.media3.extractor.TrackOutput;

import java.io.IOException;

/**
 * Extracts data from the RawCC container format. (Media3 dropped ExoPlayer 2's RawCcExtractor;
 * SABR's caption chunks still arrive in it.)
 */
public final class RawCcExtractor implements Extractor {

    private static final int SCRATCH_SIZE = 9;
    private static final int HEADER_SIZE = 8;
    private static final int HEADER_ID = Util.getIntegerCodeForString("RCC\u0001");
    private static final int TIMESTAMP_SIZE_V0 = 4;
    private static final int TIMESTAMP_SIZE_V1 = 8;

    // Parser states.
    private static final int STATE_READING_HEADER = 0;
    private static final int STATE_READING_TIMESTAMP_AND_COUNT = 1;
    private static final int STATE_READING_SAMPLES = 2;

    private final Format format;

    private final ParsableByteArray dataScratch;

    private TrackOutput trackOutput;

    private int parserState;
    private int version;
    private long timestampUs;
    private int remainingSampleCount;
    private int sampleBytesWritten;

    public RawCcExtractor(Format format) {
        this.format = format;
        dataScratch = new ParsableByteArray(SCRATCH_SIZE);
        parserState = STATE_READING_HEADER;
    }

    @Override
    public void init(ExtractorOutput output) {
        output.seekMap(new SeekMap.Unseekable(C.TIME_UNSET));
        trackOutput = output.track(0, C.TRACK_TYPE_TEXT);
        output.endTracks();
        trackOutput.format(format);
    }

    @Override
    public boolean sniff(ExtractorInput input) throws IOException {
        dataScratch.reset(0);
        input.peekFully(dataScratch.getData(), 0, HEADER_SIZE);
        return dataScratch.readInt() == HEADER_ID;
    }

    @Override
    public int read(ExtractorInput input, PositionHolder seekPosition) throws IOException {
        while (true) {
            switch (parserState) {
                case STATE_READING_HEADER:
                    if (parseHeader(input)) {
                        parserState = STATE_READING_TIMESTAMP_AND_COUNT;
                    } else {
                        return RESULT_END_OF_INPUT;
                    }
                    break;
                case STATE_READING_TIMESTAMP_AND_COUNT:
                    if (parseTimestampAndSampleCount(input)) {
                        parserState = STATE_READING_SAMPLES;
                    } else {
                        parserState = STATE_READING_HEADER;
                        return RESULT_END_OF_INPUT;
                    }
                    break;
                case STATE_READING_SAMPLES:
                    parseSamples(input);
                    parserState = STATE_READING_TIMESTAMP_AND_COUNT;
                    return RESULT_CONTINUE;
                default:
                    throw new IllegalStateException();
            }
        }
    }

    @Override
    public void seek(long position, long timeUs) {
        parserState = STATE_READING_HEADER;
    }

    @Override
    public void release() {
        // Do nothing
    }

    private boolean parseHeader(ExtractorInput input) throws IOException {
        dataScratch.reset(0);
        if (input.readFully(dataScratch.getData(), 0, HEADER_SIZE, true)) {
            if (dataScratch.readInt() != HEADER_ID) {
                throw new IOException("Input not RawCC");
            }
            version = dataScratch.readUnsignedByte();
            // no versions use the flag fields yet
            return true;
        } else {
            return false;
        }
    }

    private boolean parseTimestampAndSampleCount(ExtractorInput input) throws IOException {
        dataScratch.reset(0);
        if (version == 0) {
            if (!input.readFully(dataScratch.getData(), 0, TIMESTAMP_SIZE_V0 + 1, true)) {
                return false;
            }
            // version 0 timestamps are 45kHz, so we need to convert them into us
            timestampUs = dataScratch.readUnsignedInt() * 1000 / 45;
        } else if (version == 1) {
            if (!input.readFully(dataScratch.getData(), 0, TIMESTAMP_SIZE_V1 + 1, true)) {
                return false;
            }
            timestampUs = dataScratch.readLong();
        } else {
            throw new IOException("Unsupported version number: " + version);
        }

        remainingSampleCount = dataScratch.readUnsignedByte();
        sampleBytesWritten = 0;
        return true;
    }

    private void parseSamples(ExtractorInput input) throws IOException {
        for (; remainingSampleCount > 0; remainingSampleCount--) {
            dataScratch.reset(0);
            input.readFully(dataScratch.getData(), 0, 3);

            trackOutput.sampleData(dataScratch, 3);
            sampleBytesWritten += 3;
        }

        if (sampleBytesWritten > 0) {
            trackOutput.sampleMetadata(timestampUs, C.BUFFER_FLAG_KEY_FRAME, sampleBytesWritten, 0, null);
        }
    }
}
