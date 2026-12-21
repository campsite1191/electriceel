package com.campsite1191.cove.smartyoutubetv2.sabr.parser.adapter

import androidx.media3.extractor.Extractor
import androidx.media3.extractor.ExtractorInput
import androidx.media3.extractor.ExtractorOutput
import androidx.media3.extractor.PositionHolder
import androidx.media3.extractor.mkv.MatroskaExtractor
import com.campsite1191.cove.smartyoutubetv2.sabr.parser.SabrStream
import com.campsite1191.cove.smartyoutubetv2.sabr.parser.exceptions.PoTokenError
import com.campsite1191.cove.smartyoutubetv2.sabr.parser.exceptions.SabrBackoffError
import com.campsite1191.cove.smartyoutubetv2.sabr.parser.exceptions.SabrProtocolError
import com.campsite1191.cove.smartyoutubetv2.sabr.parser.exceptions.SabrReloadPlayerError
import com.campsite1191.cove.smartyoutubetv2.sabr.parser.misc.SabrExtractorInput
import android.util.Log
import java.io.IOException

/**
 * Media3's MatroskaExtractor.read() is final, so this delegates instead of extending.
 */
class SabrMatroskaAdapter : Extractor {
    private val sabrStream: SabrStream
    private val extractorInput: SabrExtractorInput
    private val delegate: MatroskaExtractor

    constructor(sabrStream: SabrStream) {
        this.sabrStream = sabrStream
        this.extractorInput = SabrExtractorInput(sabrStream, true) // a live WebM segment is a whole WebM file
        this.delegate = MatroskaExtractor()
    }

    constructor(flags: Int, sabrStream: SabrStream) {
        this.sabrStream = sabrStream
        this.extractorInput = SabrExtractorInput(sabrStream, true) // a live WebM segment is a whole WebM file
        this.delegate = MatroskaExtractor(flags)
    }

    override fun init(output: ExtractorOutput) {
        delegate.init(output)
    }

    @Throws(IOException::class)
    override fun sniff(input: ExtractorInput): Boolean {
        return delegate.sniff(input)
    }

    @Throws(IOException::class)
    override fun read(input: ExtractorInput, seekPosition: PositionHolder): Int {
        var result = Extractor.RESULT_END_OF_INPUT

        try {
            extractorInput.init(input)
            val read = delegate.read(extractorInput, seekPosition)

            // A live stream's init response that gave a sample: its formats came, the rest isn't read (see
            // SabrExtractorInput#endInitResponseAtSample). Kept apart till that returns: a backoff it throws leaves the result
            // unset, so the input is disposed below.
            result = if (read == Extractor.RESULT_CONTINUE && extractorInput.endInitResponseAtSample()) Extractor.RESULT_END_OF_INPUT else read
        } catch (e: SabrReloadPlayerError) {
            // Swallowed below, a SabrProtocolError ended the chunk as if it had loaded, empty, and the app never heard of it
            Log.e(TAG, String.format("Propagating SABR control signal: %s", e.message))
            throw e
        } catch (e: SabrBackoffError) {
            Log.e(TAG, String.format("Propagating SABR control signal: %s", e.message))
            throw e
        } catch (e: PoTokenError) {
            Log.e(TAG, String.format("Propagating SABR control signal: %s", e.message))
            throw e
        } catch (e: SabrProtocolError) {
            Log.e(TAG, String.format("Propagating SABR control signal: %s", e.message))
            throw e
        } catch (e: Exception) {
            Log.e(TAG, String.format("User doing seek? %s: %s", e.javaClass.simpleName, e.message))
            e.printStackTrace()

            val connectionError = SabrStream.getConnectionError(e)

            if (connectionError != null) {
                // FIX: the connection broke in the middle of the response. A media network that stalls is left as after a
                // failed load (see DefaultSabrChunkSource.onChunkLoadCompleted).
                sabrStream.setResponseError(connectionError)
            }
        } finally {
            if (result != Extractor.RESULT_CONTINUE) {
                Log.d(TAG, String.format("MatroskaAdapter: disposing, result=%s", result))
                extractorInput.dispose()
            }
        }

        return result
    }

    override fun seek(position: Long, timeUs: Long) {
        delegate.seek(position, timeUs)
    }

    override fun release() {
        delegate.release()
    }

    companion object {
        private val TAG = SabrMatroskaAdapter::class.java.simpleName

        const val FLAG_DISABLE_SEEK_FOR_CUES = MatroskaExtractor.FLAG_DISABLE_SEEK_FOR_CUES
    }
}
