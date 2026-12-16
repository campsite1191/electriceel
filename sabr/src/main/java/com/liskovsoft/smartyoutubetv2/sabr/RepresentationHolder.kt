package com.liskovsoft.smartyoutubetv2.sabr

import androidx.annotation.CheckResult
import androidx.annotation.Nullable
import androidx.media3.common.MimeTypes
import androidx.media3.extractor.Extractor
import com.liskovsoft.smartyoutubetv2.sabr.chunk.ChunkExtractorWrapper
import com.liskovsoft.smartyoutubetv2.sabr.chunk.RawCcExtractor
import com.liskovsoft.smartyoutubetv2.sabr.manifest.Representation
import com.liskovsoft.smartyoutubetv2.sabr.parser.SabrStream
import com.liskovsoft.smartyoutubetv2.sabr.parser.adapter.SabrFragmentedMp4Adapter
import com.liskovsoft.smartyoutubetv2.sabr.parser.adapter.SabrMatroskaAdapter

/** Holds information about a snapshot of a single {@link Representation}. */
class RepresentationHolder internal constructor(
    internal val periodDurationUs: Long,
    @JvmField val representation: Representation,
    @JvmField internal val extractorWrapper: ChunkExtractorWrapper?
) {

    /* package */ internal constructor(
        periodDurationUs: Long,
        trackType: Int,
        representation: Representation,
        sabrStream: SabrStream?
    ) : this(
        periodDurationUs,
        representation,
        createExtractorWrapper(trackType, representation, sabrStream)
    )

    @CheckResult
    /* package */ internal open fun copyWithNewRepresentation(
        newPeriodDurationUs: Long, newRepresentation: Representation
    ): RepresentationHolder {
        return RepresentationHolder(newPeriodDurationUs, newRepresentation, extractorWrapper)
    }

    companion object {
        private fun mimeTypeIsWebm(mimeType: String): Boolean {
            return mimeType.startsWith(MimeTypes.VIDEO_WEBM) || mimeType.startsWith(MimeTypes.AUDIO_WEBM)
                    || mimeType.startsWith(MimeTypes.APPLICATION_WEBM)
        }

        private fun mimeTypeIsRawText(mimeType: String): Boolean {
            return MimeTypes.isText(mimeType) || MimeTypes.APPLICATION_TTML == mimeType
        }

        internal fun needsExtractor(representation: Representation): Boolean {
            val containerMimeType = representation.format.containerMimeType
            return containerMimeType != null && !mimeTypeIsRawText(containerMimeType)
        }

        @Nullable
        private fun createExtractorWrapper(
            trackType: Int,
            representation: Representation,
            sabrStream: SabrStream?
        ): ChunkExtractorWrapper? {
            val containerMimeType = representation.format.containerMimeType
            if (!needsExtractor(representation)) {
                return null
            }

            val extractor: Extractor
            if (MimeTypes.APPLICATION_RAWCC == containerMimeType) {
                extractor = RawCcExtractor(representation.format)
            } else if (mimeTypeIsWebm(containerMimeType!!)) {
                extractor = SabrMatroskaAdapter(SabrMatroskaAdapter.FLAG_DISABLE_SEEK_FOR_CUES, sabrStream!!)
            } else {
                extractor = SabrFragmentedMp4Adapter(sabrStream!!)
            }

            // Prefer drmInitData obtained from the manifest over drmInitData obtained from the stream,
            // as per DASH IF Interoperability Recommendations V3.0, 7.5.3.
            return ChunkExtractorWrapper(extractor, trackType, representation.format)
        }
    }
}
