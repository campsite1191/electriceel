package com.campsite1191.cove.media.sabr.chunk

import android.util.SparseArray
import androidx.media3.common.C
import androidx.media3.common.DataReader
import androidx.media3.common.DrmInitData
import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.Assertions
import androidx.media3.common.util.ParsableByteArray
import androidx.media3.common.util.Util
import androidx.media3.exoplayer.source.chunk.ChunkExtractor
import androidx.media3.extractor.ChunkIndex
import androidx.media3.extractor.Extractor
import androidx.media3.extractor.ExtractorInput
import androidx.media3.extractor.ExtractorOutput
import androidx.media3.extractor.PositionHolder
import androidx.media3.extractor.SeekMap
import androidx.media3.extractor.TrackOutput
import java.io.EOFException
import java.io.IOException

/**
 * Media3 has no ChunkExtractorWrapper: SABR's chunk source still needs one to switch the
 * [TrackOutput]s that receive parsed data between chunks of a representation.
 * Adapted from ExoPlayer 2.10's wrapper, on Media3 APIs.
 */
class ChunkExtractorWrapper(
    val extractor: Extractor,
    private val primaryTrackType: Int,
    private val primaryTrackManifestFormat: Format?
) : ChunkExtractor,
    ExtractorOutput {
    private val bindingTrackOutputs = SparseArray<BindingTrackOutput>()
    private val positionHolder = PositionHolder()

    private var extractorInitialized = false
    private var trackOutputProvider: ChunkExtractor.TrackOutputProvider? = null
    private var endTimeUs: Long = 0
    private var seekMap: SeekMap? = null
    private var sampleFormats: Array<Format>? = null

    /** Returns the [SeekMap] most recently output by the extractor, or null. */
    val seekMapValue: SeekMap? get() = seekMap

    /** Returns the sample [Format]s most recently output by the extractor, or null. */
    override fun getSampleFormats(): Array<Format>? = sampleFormats

    override fun getChunkIndex(): ChunkIndex? {
        // SABR tracks segment indices itself; the extractor's seek map is the one consulted.
        return null
    }

    @Throws(IOException::class)
    override fun read(input: ExtractorInput): Boolean {
        val result = extractor.read(input, positionHolder)
        Assertions.checkState(result != Extractor.RESULT_SEEK)
        return result == Extractor.RESULT_CONTINUE
    }

    override fun release() {
        extractor.release()
    }

    /**
     * Initializes the wrapper to output to [TrackOutput]s provided by the specified
     * [TrackOutputProvider], and configures the extractor to receive data from a new chunk.
     *
     * @param trackOutputProvider The provider of [TrackOutput]s that will receive sample data.
     * @param startTimeUs The start position in the new chunk, or [C.TIME_UNSET] to output
     *     samples from the start of the chunk.
     * @param endTimeUs The end position in the new chunk, or [C.TIME_UNSET] to output samples
     *     to the end of the chunk.
     */
    override fun init(
        trackOutputProvider: ChunkExtractor.TrackOutputProvider?,
        startTimeUs: Long,
        endTimeUs: Long
    ) {
        this.trackOutputProvider = trackOutputProvider
        this.endTimeUs = endTimeUs

        if (!extractorInitialized) {
            extractor.init(this)

            if (startTimeUs != C.TIME_UNSET) {
                extractor.seek(0, startTimeUs)
            }

            extractorInitialized = true
        } else {
            extractor.seek(0, if (startTimeUs == C.TIME_UNSET) 0 else startTimeUs)

            for (i in 0 until bindingTrackOutputs.size()) {
                bindingTrackOutputs.valueAt(i).bind(trackOutputProvider, endTimeUs)
            }
        }
    }

    override fun track(id: Int, type: Int): TrackOutput {
        var bindingTrackOutput = bindingTrackOutputs.get(id)

        if (bindingTrackOutput == null) {
            // Assert that if we're seeing a new track we have not seen endTracks.
            Assertions.checkState(sampleFormats == null)
            bindingTrackOutput = BindingTrackOutput(
                id,
                type,
                if (type == primaryTrackType) primaryTrackManifestFormat else null
            )
            bindingTrackOutput.bind(trackOutputProvider, endTimeUs)
            bindingTrackOutputs.put(id, bindingTrackOutput)
        }

        return bindingTrackOutput
    }

    override fun endTracks() {
        val sampleFormats = Array(bindingTrackOutputs.size()) {
            requireNotNull(bindingTrackOutputs.valueAt(it).sampleFormat)
        }

        this.sampleFormats = sampleFormats
    }

    override fun seekMap(seekMap: SeekMap) {
        this.seekMap = seekMap
    }

    private class BindingTrackOutput(
        private val id: Int,
        private val type: Int,
        private val manifestFormat: Format?
    ) : TrackOutput {
        private val dummyTrackOutput = DummyTrackOutput()

        var sampleFormat: Format? = null
        private var trackOutput: TrackOutput? = null
        private var endTimeUs: Long = 0

        // Of the sample being read: bytes the delegate actually took, and whether its input ran out before the declared
        // size was read (a YouTube live caption sample says it's a byte longer than its mdat: the vendored ExoPlayer capped
        // the size at the mdat's end, Media3's extractor has no such cap and its sample queue throws on the missing byte).
        private var sampleBytesAppended = 0L
        private var sampleTruncated = false

        fun bind(trackOutputProvider: ChunkExtractor.TrackOutputProvider?, endTimeUs: Long) {
            if (trackOutputProvider == null) {
                trackOutput = dummyTrackOutput
                return
            }

            this.endTimeUs = endTimeUs
            trackOutput = trackOutputProvider.track(id, type)

            val boundFormat = sampleFormat

            if (boundFormat != null) {
                requireNotNull(trackOutput).format(boundFormat)
            }
        }

        override fun format(format: Format) {
            sampleBytesAppended = 0
            sampleTruncated = false
            var mergedFormat = if (manifestFormat != null) mergeManifestFormatInfo(format, manifestFormat) else format

            // A YouTube live stream's captions (see YouTubeDashManifestFactory) say tx3g in their mp4, but
            // each sample is a WebVTT document. The manifest's mime type is kept, the sample-relative
            // cue times (subsampleOffsetUs) are the mp4's.
            if (manifestFormat != null &&
                MimeTypes.TEXT_VTT == manifestFormat.sampleMimeType &&
                MimeTypes.APPLICATION_TX3G == mergedFormat.sampleMimeType
            ) {
                mergedFormat = mergedFormat.buildUpon()
                    .setSampleMimeType(MimeTypes.TEXT_VTT)
                    .build()
            }

            sampleFormat = mergedFormat
            requireNotNull(trackOutput).format(mergedFormat)
        }

        @Throws(IOException::class)
        override fun sampleData(
            input: DataReader,
            length: Int,
            allowEndOfInput: Boolean,
            sampleDataPart: Int
        ): Int {
            try {
                val read = requireNotNull(trackOutput).sampleData(input, length, allowEndOfInput, sampleDataPart)

                if (read != C.RESULT_END_OF_INPUT) {
                    sampleBytesAppended += read
                }

                return read
            } catch (e: EOFException) {
                // The input ran out before the declared size (see sampleBytesAppended): the bytes there are the sample,
                // the rest is the phantom byte(s) past the mdat. Pretend they were read; the size is clamped below.
                sampleTruncated = true
                return length
            }
        }

        override fun sampleData(data: ParsableByteArray, length: Int, sampleLength: Int) {
            requireNotNull(trackOutput).sampleData(data, length, sampleLength)
            sampleBytesAppended += length
        }

        override fun sampleData(data: ParsableByteArray, length: Int) {
            requireNotNull(trackOutput).sampleData(data, length)
            sampleBytesAppended += length
        }

        override fun sampleMetadata(
            timeUs: Long,
            flags: Int,
            size: Int,
            offset: Int,
            cryptoData: TrackOutput.CryptoData?
        ) {
            var flags = flags
            var size = size

            // A text sample stands on its own. A YouTube live stream's caption ones (see YouTubeDashManifestFactory) say they aren't
            // sync samples, and a sample queue drops every sample before the first sync one: none of the captions would show.
            // (The vendored ExoPlayer's FragmentedMp4Extractor forced this in its sync table; Media3's has no such hook.)
            if (type == C.TRACK_TYPE_TEXT) {
                flags = flags or C.BUFFER_FLAG_KEY_FRAME
            }

            if (sampleTruncated && sampleBytesAppended < size) {
                size = sampleBytesAppended.toInt()
            }

            sampleBytesAppended = 0
            sampleTruncated = false

            if (endTimeUs != C.TIME_UNSET && timeUs >= endTimeUs) {
                trackOutput = dummyTrackOutput
            }

            requireNotNull(trackOutput).sampleMetadata(timeUs, flags, size, offset, cryptoData)
        }
    }

    private class DummyTrackOutput : TrackOutput {
        override fun format(format: Format) {
            // Do nothing
        }

        @Throws(IOException::class)
        override fun sampleData(
            input: DataReader,
            length: Int,
            allowEndOfInput: Boolean,
            sampleDataPart: Int
        ): Int = length

        override fun sampleData(data: ParsableByteArray, length: Int, sampleLength: Int) {
            // Do nothing
        }

        override fun sampleMetadata(
            timeUs: Long,
            flags: Int,
            size: Int,
            offset: Int,
            cryptoData: TrackOutput.CryptoData?
        ) {
            // Do nothing
        }
    }

    companion object {
        /** The sample format merged with the manifest's, as ExoPlayer 2's copyWithManifestFormatInfo did. */
        private fun mergeManifestFormatInfo(sampleFormat: Format, manifestFormat: Format): Format {
            if (sampleFormat === manifestFormat) {
                return sampleFormat
            }

            val trackType = MimeTypes.getTrackType(sampleFormat.sampleMimeType)
            val builder = sampleFormat.buildUpon()
            builder.setId(manifestFormat.id)

            if (manifestFormat.label != null) {
                builder.setLabel(manifestFormat.label)
            }

            if ((trackType == C.TRACK_TYPE_TEXT || trackType == C.TRACK_TYPE_AUDIO) &&
                manifestFormat.language != null
            ) {
                builder.setLanguage(manifestFormat.language)
            }

            if (sampleFormat.bitrate == Format.NO_VALUE) {
                builder.setAverageBitrate(manifestFormat.bitrate)
            }

            if (sampleFormat.codecs == null) {
                val codecsOfType = Util.getCodecsOfType(manifestFormat.codecs, trackType)

                if (Util.splitCodecs(codecsOfType).size == 1) {
                    builder.setCodecs(codecsOfType)
                }
            }

            if (manifestFormat.metadata != null) {
                builder.setMetadata(
                    if (sampleFormat.metadata == null) {
                        manifestFormat.metadata
                    } else {
                        requireNotNull(sampleFormat.metadata).copyWithAppendedEntriesFrom(manifestFormat.metadata)
                    }
                )
            }

            if (sampleFormat.frameRate == Format.NO_VALUE.toFloat() && trackType == C.TRACK_TYPE_VIDEO) {
                builder.setFrameRate(manifestFormat.frameRate)
            }

            builder.setSelectionFlags(sampleFormat.selectionFlags or manifestFormat.selectionFlags)
            builder.setRoleFlags(sampleFormat.roleFlags or manifestFormat.roleFlags)
            builder.setDrmInitData(
                DrmInitData.createSessionCreationData(
                    manifestFormat.drmInitData,
                    sampleFormat.drmInitData
                )
            )

            return builder.build()
        }
    }
}
