package com.liskovsoft.smartyoutubetv2.sabr.parser.adapter

import androidx.annotation.Nullable
import androidx.media3.common.DrmInitData
import androidx.media3.common.Format
import androidx.media3.common.util.TimestampAdjuster
import androidx.media3.extractor.ExtractorInput
import androidx.media3.extractor.PositionHolder
import androidx.media3.extractor.TrackOutput
import androidx.media3.extractor.mp4.FragmentedMp4Extractor
import androidx.media3.extractor.mp4.Track
import com.liskovsoft.smartyoutubetv2.sabr.parser.SabrStream
import com.liskovsoft.smartyoutubetv2.sabr.parser.misc.SabrExtractorInput
import com.liskovsoft.sharedutils.mylogger.Log
import java.io.IOException

class SabrFragmentedMp4Adapter : FragmentedMp4Extractor {
    private val sabrStream: SabrStream
    private val extractorInput: SabrExtractorInput

    constructor(sabrStream: SabrStream) : super() {
        this.sabrStream = sabrStream
        this.extractorInput = SabrExtractorInput(sabrStream)
    }

    constructor(flags: Int, sabrStream: SabrStream) : super(flags) {
        this.sabrStream = sabrStream
        this.extractorInput = SabrExtractorInput(sabrStream)
    }

    constructor(
        flags: Int,
        @Nullable timestampAdjuster: TimestampAdjuster?,
        sabrStream: SabrStream
    ) : super(flags, timestampAdjuster) {
        this.sabrStream = sabrStream
        this.extractorInput = SabrExtractorInput(sabrStream)
    }

    constructor(
        flags: Int,
        @Nullable timestampAdjuster: TimestampAdjuster?,
        @Nullable sideloadedTrack: Track?,
        @Nullable sideloadedDrmInitData: DrmInitData?,
        sabrStream: SabrStream
    ) : super(flags, timestampAdjuster, sideloadedTrack) {
        // Media3's FragmentedMp4Extractor takes no sideloaded DRM data.
        this.sabrStream = sabrStream
        this.extractorInput = SabrExtractorInput(sabrStream)
    }

    constructor(
        flags: Int,
        @Nullable timestampAdjuster: TimestampAdjuster?,
        @Nullable sideloadedTrack: Track?,
        @Nullable sideloadedDrmInitData: DrmInitData?,
        closedCaptionFormats: List<Format>,
        sabrStream: SabrStream
    ) : super(flags, timestampAdjuster, sideloadedTrack, closedCaptionFormats) {
        this.sabrStream = sabrStream
        this.extractorInput = SabrExtractorInput(sabrStream)
    }

    constructor(
        flags: Int,
        @Nullable timestampAdjuster: TimestampAdjuster?,
        @Nullable sideloadedTrack: Track?,
        @Nullable sideloadedDrmInitData: DrmInitData?,
        closedCaptionFormats: List<Format>,
        @Nullable additionalEmsgTrackOutput: TrackOutput?,
        sabrStream: SabrStream
    ) : super(flags, timestampAdjuster, sideloadedTrack, closedCaptionFormats, additionalEmsgTrackOutput) {
        this.sabrStream = sabrStream
        this.extractorInput = SabrExtractorInput(sabrStream)
    }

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
            Log.e(TAG, "Mp4Adapter: the response broke off: %s", e.message)
            sabrStream.setResponseError(connectionError)
        } catch (e: IllegalStateException) {
            val connectionError = SabrStream.getConnectionError(e)
                ?: throw e

            Log.e(TAG, "Mp4Adapter: the response broke off: %s", e.message)
            sabrStream.setResponseError(connectionError)
        } finally {
            if (result != RESULT_CONTINUE) {
                Log.e(TAG, "Mp4Adapter: disposing, result=%s", result)
                extractorInput.dispose()
            }
        }

        return result
    }

    companion object {
        private val TAG = SabrFragmentedMp4Adapter::class.java.simpleName
    }
}
