package com.google.android.exoplayer2.source.sabr.chunk;

import android.util.SparseArray;

import androidx.annotation.Nullable;
import androidx.media3.common.C;
import androidx.media3.common.DataReader;
import androidx.media3.common.Format;
import androidx.media3.common.MimeTypes;
import androidx.media3.common.DrmInitData;
import androidx.media3.common.util.Assertions;
import androidx.media3.common.util.ParsableByteArray;
import androidx.media3.common.util.Util;
import androidx.media3.exoplayer.source.chunk.ChunkExtractor;
import androidx.media3.extractor.ChunkIndex;
import androidx.media3.extractor.Extractor;
import androidx.media3.extractor.ExtractorInput;
import androidx.media3.extractor.ExtractorOutput;
import androidx.media3.extractor.PositionHolder;
import androidx.media3.extractor.SeekMap;
import androidx.media3.extractor.TrackOutput;

import java.io.IOException;

/**
 * Media3 has no ChunkExtractorWrapper: SABR's chunk source still needs one to switch the
 * {@link TrackOutput}s that receive parsed data between chunks of a representation.
 * Adapted from ExoPlayer 2.10's wrapper, on Media3 APIs.
 */
public final class ChunkExtractorWrapper implements ChunkExtractor, ExtractorOutput {

    public final Extractor extractor;

    private final int primaryTrackType;
    private final Format primaryTrackManifestFormat;
    private final SparseArray<BindingTrackOutput> bindingTrackOutputs;

    private final PositionHolder positionHolder = new PositionHolder();

    private boolean extractorInitialized;
    private ChunkExtractor.TrackOutputProvider trackOutputProvider;
    private long endTimeUs;
    private SeekMap seekMap;
    private Format[] sampleFormats;

    /**
     * @param extractor The extractor to wrap.
     * @param primaryTrackType The type of the primary track.
     * @param primaryTrackManifestFormat A manifest defined {@link Format} whose data should be
     *     merged into any sample {@link Format} output from the {@link Extractor} for the primary
     *     track.
     */
    public ChunkExtractorWrapper(Extractor extractor, int primaryTrackType,
            Format primaryTrackManifestFormat) {
        this.extractor = extractor;
        this.primaryTrackType = primaryTrackType;
        this.primaryTrackManifestFormat = primaryTrackManifestFormat;
        bindingTrackOutputs = new SparseArray<>();
    }

    /** Returns the {@link SeekMap} most recently output by the extractor, or null. */
    public SeekMap getSeekMap() {
        return seekMap;
    }

    /** Returns the sample {@link Format}s most recently output by the extractor, or null. */
    @Override
    public Format[] getSampleFormats() {
        return sampleFormats;
    }

    @Override
    public ChunkIndex getChunkIndex() {
        // SABR tracks segment indices itself; the extractor's seek map is the one consulted.
        return null;
    }

    @Override
    public boolean read(ExtractorInput input) throws IOException {
        int result = extractor.read(input, positionHolder);
        Assertions.checkState(result != Extractor.RESULT_SEEK);
        return result == Extractor.RESULT_CONTINUE;
    }

    @Override
    public void release() {
        extractor.release();
    }

    /**
     * Initializes the wrapper to output to {@link TrackOutput}s provided by the specified
     * {@link TrackOutputProvider}, and configures the extractor to receive data from a new chunk.
     *
     * @param trackOutputProvider The provider of {@link TrackOutput}s that will receive sample data.
     * @param startTimeUs The start position in the new chunk, or {@link C#TIME_UNSET} to output
     *     samples from the start of the chunk.
     * @param endTimeUs The end position in the new chunk, or {@link C#TIME_UNSET} to output samples
     *     to the end of the chunk.
     */
    @Override
    public void init(
            ChunkExtractor.TrackOutputProvider trackOutputProvider, long startTimeUs, long endTimeUs) {
        this.trackOutputProvider = trackOutputProvider;
        this.endTimeUs = endTimeUs;
        if (!extractorInitialized) {
            extractor.init(this);
            if (startTimeUs != C.TIME_UNSET) {
                extractor.seek(/* position= */ 0, startTimeUs);
            }
            extractorInitialized = true;
        } else {
            extractor.seek(/* position= */ 0, startTimeUs == C.TIME_UNSET ? 0 : startTimeUs);
            for (int i = 0; i < bindingTrackOutputs.size(); i++) {
                bindingTrackOutputs.valueAt(i).bind(trackOutputProvider, endTimeUs);
            }
        }
    }

    @Override
    public TrackOutput track(int id, int type) {
        BindingTrackOutput bindingTrackOutput = bindingTrackOutputs.get(id);
        if (bindingTrackOutput == null) {
            // Assert that if we're seeing a new track we have not seen endTracks.
            Assertions.checkState(sampleFormats == null);
            bindingTrackOutput = new BindingTrackOutput(id, type,
                    type == primaryTrackType ? primaryTrackManifestFormat : null);
            bindingTrackOutput.bind(trackOutputProvider, endTimeUs);
            bindingTrackOutputs.put(id, bindingTrackOutput);
        }
        return bindingTrackOutput;
    }

    @Override
    public void endTracks() {
        Format[] sampleFormats = new Format[bindingTrackOutputs.size()];
        for (int i = 0; i < bindingTrackOutputs.size(); i++) {
            sampleFormats[i] = bindingTrackOutputs.valueAt(i).sampleFormat;
        }
        this.sampleFormats = sampleFormats;
    }

    @Override
    public void seekMap(SeekMap seekMap) {
        this.seekMap = seekMap;
    }

    /** The sample format merged with the manifest's, as ExoPlayer 2's copyWithManifestFormatInfo did. */
    private static Format mergeManifestFormatInfo(Format sampleFormat, Format manifestFormat) {
        if (sampleFormat == manifestFormat) {
            return sampleFormat;
        }

        int trackType = MimeTypes.getTrackType(sampleFormat.sampleMimeType);
        Format.Builder builder = sampleFormat.buildUpon();
        builder.setId(manifestFormat.id);

        if (manifestFormat.label != null) {
            builder.setLabel(manifestFormat.label);
        }

        if ((trackType == C.TRACK_TYPE_TEXT || trackType == C.TRACK_TYPE_AUDIO)
                && manifestFormat.language != null) {
            builder.setLanguage(manifestFormat.language);
        }

        if (sampleFormat.bitrate == Format.NO_VALUE) {
            builder.setAverageBitrate(manifestFormat.bitrate);
        }

        if (sampleFormat.codecs == null) {
            String codecsOfType = Util.getCodecsOfType(manifestFormat.codecs, trackType);
            if (Util.splitCodecs(codecsOfType).length == 1) {
                builder.setCodecs(codecsOfType);
            }
        }

        if (manifestFormat.metadata != null) {
            builder.setMetadata(sampleFormat.metadata == null
                    ? manifestFormat.metadata
                    : sampleFormat.metadata.copyWithAppendedEntriesFrom(manifestFormat.metadata));
        }

        if (sampleFormat.frameRate == Format.NO_VALUE && trackType == C.TRACK_TYPE_VIDEO) {
            builder.setFrameRate(manifestFormat.frameRate);
        }

        builder.setSelectionFlags(sampleFormat.selectionFlags | manifestFormat.selectionFlags);
        builder.setRoleFlags(sampleFormat.roleFlags | manifestFormat.roleFlags);
        builder.setDrmInitData(DrmInitData.createSessionCreationData(
                manifestFormat.drmInitData, sampleFormat.drmInitData));

        return builder.build();
    }

    private static final class BindingTrackOutput implements TrackOutput {

        private final int id;
        private final int type;
        private final Format manifestFormat;
        private final DummyTrackOutput dummyTrackOutput;

        public Format sampleFormat;
        private TrackOutput trackOutput;
        private long endTimeUs;
        // Of the sample being read: bytes the delegate actually took, and whether its input ran out before the declared
        // size was read (a YouTube live caption sample says it's a byte longer than its mdat: the vendored ExoPlayer capped
        // the size at the mdat's end, Media3's extractor has no such cap and its sample queue throws on the missing byte).
        private long sampleBytesAppended;
        private boolean sampleTruncated;

        public BindingTrackOutput(int id, int type, Format manifestFormat) {
            this.id = id;
            this.type = type;
            this.manifestFormat = manifestFormat;
            dummyTrackOutput = new DummyTrackOutput();
        }

        public void bind(ChunkExtractor.TrackOutputProvider trackOutputProvider, long endTimeUs) {
            if (trackOutputProvider == null) {
                trackOutput = dummyTrackOutput;
                return;
            }
            this.endTimeUs = endTimeUs;
            trackOutput = trackOutputProvider.track(id, type);
            if (sampleFormat != null) {
                trackOutput.format(sampleFormat);
            }
        }

        @Override
        public void format(Format format) {
            sampleBytesAppended = 0;
            sampleTruncated = false;
            sampleFormat = manifestFormat != null ? mergeManifestFormatInfo(format, manifestFormat)
                    : format;
            // A YouTube live stream's captions (see YouTubeDashManifestFactory) say tx3g in their mp4, but
            // each sample is a WebVTT document. The manifest's mime type is kept, the sample-relative
            // cue times (subsampleOffsetUs) are the mp4's.
            if (manifestFormat != null
                    && MimeTypes.TEXT_VTT.equals(manifestFormat.sampleMimeType)
                    && MimeTypes.APPLICATION_TX3G.equals(sampleFormat.sampleMimeType)) {
                sampleFormat = sampleFormat.buildUpon()
                        .setSampleMimeType(MimeTypes.TEXT_VTT)
                        .build();
            }
            trackOutput.format(sampleFormat);
        }

        @Override
        public int sampleData(DataReader input, int length, boolean allowEndOfInput, int sampleDataPart)
                throws IOException {
            try {
                int read = trackOutput.sampleData(input, length, allowEndOfInput, sampleDataPart);

                if (read != C.RESULT_END_OF_INPUT) {
                    sampleBytesAppended += read;
                }

                return read;
            } catch (java.io.EOFException e) {
                // The input ran out before the declared size (see sampleBytesAppended): the bytes there are the sample,
                // the rest is the phantom byte(s) past the mdat. Pretend they were read; the size is clamped below.
                sampleTruncated = true;
                return length;
            }
        }

        @Override
        public void sampleData(ParsableByteArray data, int length, int sampleLength) {
            trackOutput.sampleData(data, length, sampleLength);
            sampleBytesAppended += length;
        }

        @Override
        public void sampleData(ParsableByteArray data, int length) {
            trackOutput.sampleData(data, length);
            sampleBytesAppended += length;
        }

        @Override
        public void sampleMetadata(long timeUs, int flags, int size, int offset, CryptoData cryptoData) {
            // A text sample stands on its own. A YouTube live stream's caption ones (see YouTubeDashManifestFactory) say they aren't
            // sync samples, and a sample queue drops every sample before the first sync one: none of the captions would show.
            // (The vendored ExoPlayer's FragmentedMp4Extractor forced this in its sync table; Media3's has no such hook.)
            if (type == C.TRACK_TYPE_TEXT) {
                flags |= C.BUFFER_FLAG_KEY_FRAME;
            }

            if (sampleTruncated && sampleBytesAppended < size) {
                size = (int) sampleBytesAppended;
            }

            sampleBytesAppended = 0;
            sampleTruncated = false;

            if (endTimeUs != C.TIME_UNSET && timeUs >= endTimeUs) {
                trackOutput = dummyTrackOutput;
            }
            trackOutput.sampleMetadata(timeUs, flags, size, offset, cryptoData);
        }
    }

    private static final class DummyTrackOutput implements TrackOutput {

        @Override
        public void format(Format format) {
            // Do nothing
        }

        @Override
        public int sampleData(DataReader input, int length, boolean allowEndOfInput, int sampleDataPart)
                throws IOException {
            return length;
        }

        @Override
        public void sampleData(ParsableByteArray data, int length, int sampleLength) {
            // Do nothing
        }

        @Override
        public void sampleMetadata(
                long timeUs, int flags, int size, int offset, CryptoData cryptoData) {
            // Do nothing
        }
    }
}
