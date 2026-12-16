package com.google.android.exoplayer2.source.sabr.parser.adapter;

import androidx.media3.extractor.Extractor;
import androidx.media3.extractor.ExtractorInput;
import androidx.media3.extractor.ExtractorOutput;
import androidx.media3.extractor.PositionHolder;
import androidx.media3.extractor.mkv.MatroskaExtractor;
import com.google.android.exoplayer2.source.sabr.parser.SabrStream;
import com.google.android.exoplayer2.source.sabr.parser.exceptions.SabrReloadPlayerError;
import com.google.android.exoplayer2.source.sabr.parser.exceptions.PoTokenError;
import com.google.android.exoplayer2.source.sabr.parser.exceptions.SabrBackoffError;
import com.google.android.exoplayer2.source.sabr.parser.exceptions.SabrProtocolError;
import com.google.android.exoplayer2.source.sabr.parser.misc.SabrExtractorInput;
import com.liskovsoft.sharedutils.mylogger.Log;

import java.io.IOException;

/**
 * Media3's MatroskaExtractor.read() is final, so this delegates instead of extending.
 */
public class SabrMatroskaAdapter implements Extractor {
    private static final String TAG = SabrMatroskaAdapter.class.getSimpleName();

    public static final int FLAG_DISABLE_SEEK_FOR_CUES = MatroskaExtractor.FLAG_DISABLE_SEEK_FOR_CUES;

    private final SabrStream sabrStream;
    private final SabrExtractorInput extractorInput;
    private final MatroskaExtractor delegate;

    public SabrMatroskaAdapter(SabrStream sabrStream) {
        this.sabrStream = sabrStream;
        this.extractorInput = new SabrExtractorInput(sabrStream, true); // a live WebM segment is a whole WebM file
        this.delegate = new MatroskaExtractor();
    }

    public SabrMatroskaAdapter(int flags, SabrStream sabrStream) {
        this.sabrStream = sabrStream;
        this.extractorInput = new SabrExtractorInput(sabrStream, true); // a live WebM segment is a whole WebM file
        this.delegate = new MatroskaExtractor(flags);
    }

    @Override
    public void init(ExtractorOutput output) {
        delegate.init(output);
    }

    @Override
    public boolean sniff(ExtractorInput input) throws IOException {
        return delegate.sniff(input);
    }

    @Override
    public int read(ExtractorInput input, PositionHolder seekPosition)
            throws IOException {
        int result = RESULT_END_OF_INPUT;

        try {
            extractorInput.init(input);
            int read = delegate.read(extractorInput, seekPosition);

            // A live stream's init response that gave a sample: its formats came, the rest isn't read (see
            // SabrExtractorInput#endInitResponseAtSample). Kept apart till that returns: a backoff it throws leaves the result
            // unset, so the input is disposed below.
            result = read == RESULT_CONTINUE && extractorInput.endInitResponseAtSample() ? RESULT_END_OF_INPUT : read;
        } catch (SabrReloadPlayerError | SabrBackoffError | PoTokenError | SabrProtocolError e) {
            // Swallowed below, a SabrProtocolError ended the chunk as if it had loaded, empty, and the app never heard of it
            Log.e(TAG, "Propagating SABR control signal: %s", e.getMessage());
            throw e;
        } catch (Exception e) {
            Log.e(TAG, "User doing seek? %s: %s", e.getClass().getSimpleName(), e.getMessage());
            e.printStackTrace();

            IOException connectionError = SabrStream.getConnectionError(e);

            if (connectionError != null) {
                // FIX: the connection broke in the middle of the response. A media network that stalls is left as after a
                // failed load (see DefaultSabrChunkSource.onChunkLoadCompleted).
                sabrStream.setResponseError(connectionError);
            }
        } finally {
            if (result != RESULT_CONTINUE) {
                Log.e(TAG, "MatroskaAdapter: disposing, result=%s", result);
                extractorInput.dispose();
            }
        }

        return result;
    }

    @Override
    public void seek(long position, long timeUs) {
        delegate.seek(position, timeUs);
    }

    @Override
    public void release() {
        delegate.release();
    }
}
