package com.campsite1191.cove.smartyoutubetv2.sabr.parser.adapter

import androidx.media3.extractor.ExtractorInput
import androidx.media3.extractor.PositionHolder
import androidx.media3.extractor.mp4.FragmentedMp4Extractor
import com.campsite1191.cove.smartyoutubetv2.sabr.parser.SabrStream
import com.campsite1191.cove.smartyoutubetv2.sabr.parser.misc.SabrExtractorInput
import android.util.Log
import java.io.IOException

class SabrFragmentedMp4Adapter(private val sabrStream: SabrStream) : FragmentedMp4Extractor() {
    private val extractorInput: SabrExtractorInput = SabrExtractorInput(sabrStream)

    @Throws(IOException::class)
    override fun read(input: ExtractorInput, seekPosition: PositionHolder): Int {
        var result = RESULT_END_OF_INPUT

        try {
            extractorInput.init(input)
            val read = super.read(extractorInput, seekPosition)

            // A live stream's init response that gave a sample: its formats came, the rest isn't read (see
            // SabrExtractorInput#endInitResponseAtSample). Kept apart till that returns: a backoff it throws leaves the result
            // unset, so the input is disposed below.
            result = if (read == RESULT_CONTINUE && extractorInput.endInitResponseAtSample()) RESULT_END_OF_INPUT else read
        } catch (e: IOException) {
            val connectionError = SabrStream.getConnectionError(e)
                ?: throw e

            // FIX: a retry would resume the response at a byte offset, which a SABR request can't do ("Unknown part
            // encountered"), and fail the playback. The chunk ends with the media it has instead: the next request
            // gets the segment again, and SabrSampleDeduplicator drops what is already queued.
            Log.e(TAG, String.format("Mp4Adapter: the response broke off: %s", e.message))
            sabrStream.setResponseError(connectionError)
        } catch (e: IllegalStateException) {
            val connectionError = SabrStream.getConnectionError(e)
                ?: throw e

            Log.e(TAG, String.format("Mp4Adapter: the response broke off: %s", e.message))
            sabrStream.setResponseError(connectionError)
        } finally {
            if (result != RESULT_CONTINUE) {
                Log.d(TAG, String.format("Mp4Adapter: disposing, result=%s", result))
                extractorInput.dispose()
            }
        }

        return result
    }

    companion object {
        private val TAG = SabrFragmentedMp4Adapter::class.java.simpleName
    }
}
