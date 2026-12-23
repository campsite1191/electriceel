package com.campsite1191.cove.media.youtubeapi.videoinfo.models.formats

import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder


@Serializable(with = AdaptiveVideoFormat.JsonSerializer2::class)
open class AdaptiveVideoFormat : VideoFormat() {
@Serializable(with = Range.JsonSerializer2::class)
    class Range {
        private var start: String? = null

        private var end: String? = null

        override fun toString(): String {
            if (start == null || end == null) {
                return ""
            }

            return String.format("%s-%s", start, end)
        }

    @Serializable
    internal data class JsonWire(
            val start: String? = null,
            val end: String? = null
    ) {
    }

    internal object JsonSerializer2 : KSerializer<Range> {
        override val descriptor: SerialDescriptor = JsonWire.serializer().descriptor
        override fun deserialize(decoder: Decoder): Range =
            Range().also { it.applyWire(JsonWire.serializer().deserialize(decoder)) }
        override fun serialize(encoder: Encoder, value: Range) {
            error("Range is decode-only")
        }
    }

    private fun applyWire(wire: JsonWire) {
        val value0 = listOf(wire).mapNotNull { it?.start }.firstOrNull()
        value0?.let { start = it }
        val value1 = listOf(wire).mapNotNull { it?.end }.firstOrNull()
        value1?.let { end = it }
    }
}

    private var mIndexRange: Range? = null

    private var mInitRange: Range? = null

    private var mIndex: String? = null
    private var mInit: String? = null

    fun getIndex(): String? {
        if (mIndex == null && mIndexRange != null) {
            mIndex = mIndexRange.toString()
        }

        return mIndex
    }

    fun setIndex(index: String?) {
        mIndex = index
    }

    fun getInit(): String? {
        if (mInit == null && mInitRange != null) {
            mInit = mInitRange.toString()
        }

        return mInit
    }

    fun setInit(init: String?) {
        mInit = init
    }

    fun getIndexRange(): Range? {
        return mIndexRange
    }

    fun getInitRange(): Range? {
        return mInitRange
    }

    @Serializable
    internal data class JsonWire(
            val itag: Int? = null,
            val url: String? = null,
            val cipher: String? = null,
            val signatureCipher: String? = null,
            val mimeType: String? = null,
            val contentLength: String? = null,
            val bitrate: Int? = null,
            val averageBitrate: Int? = null,
            val projectionType: String? = null,
            val xtags: String? = null,
            val audioTrack: JsonWireAudioTrack? = null,
            val width: Int? = null,
            val height: Int? = null,
            val fps: Int? = null,
            val qualityLabel: String? = null,
            val quality: String? = null,
            val audioSampleRate: String? = null,
            val type: String? = null,
            val approxDurationMs: String? = null,
            val lastModified: String? = null,
            val targetDurationSec: Int? = null,
            val maxDvrDurationSec: Int? = null,
            val isDrc: Boolean? = null,
            val isVb: Boolean? = null,
            val captionTrack: JsonWireCaptionTrack? = null,
            val indexRange: Range? = null,
            val initRange: Range? = null
    ) {

        @Serializable
        internal data class JsonWireAudioTrack(
                val id: String? = null,
                val audioIsDefault: Boolean? = null,
                val isAutoDubbed: Boolean? = null
        )

        @Serializable
        internal data class JsonWireCaptionTrack(
                val displayName: String? = null,
                val vssId: String? = null,
                val kind: String? = null
        )
    }

    internal object JsonSerializer2 : KSerializer<AdaptiveVideoFormat> {
        override val descriptor: SerialDescriptor = JsonWire.serializer().descriptor
        override fun deserialize(decoder: Decoder): AdaptiveVideoFormat =
            AdaptiveVideoFormat().also { it.applyWire(JsonWire.serializer().deserialize(decoder)) }
        override fun serialize(encoder: Encoder, value: AdaptiveVideoFormat) {
            error("AdaptiveVideoFormat is decode-only")
        }
    }

    private fun applyWire(wire: JsonWire) {
        val value0 = listOf(wire).mapNotNull { it?.itag }.firstOrNull()
        value0?.let { mITag = it }
        val value1 = listOf(wire).mapNotNull { it?.url }.firstOrNull()
        value1?.let { mUrl = it }
        val value2 = listOf(wire).mapNotNull { it?.cipher }.firstOrNull()
        value2?.let { mCipher = it }
        val value3 = listOf(wire).mapNotNull { it?.signatureCipher }.firstOrNull()
        value3?.let { mSignatureCipher = it }
        val value4 = listOf(wire).mapNotNull { it?.mimeType }.firstOrNull()
        value4?.let { mMimeType = it }
        val value5 = listOf(wire).mapNotNull { it?.contentLength }.firstOrNull()
        value5?.let { mContentLength = it }
        val value6 = listOf(wire).mapNotNull { it?.bitrate }.firstOrNull()
        value6?.let { mBitrate = it }
        val value7 = listOf(wire).mapNotNull { it?.averageBitrate }.firstOrNull()
        value7?.let { mAverageBitrate = it }
        val value8 = listOf(wire).mapNotNull { it?.projectionType }.firstOrNull()
        value8?.let { mProjectionType = it }
        val value9 = listOf(wire).mapNotNull { it?.xtags }.firstOrNull()
        value9?.let { mXtags = it }
        val value10 = listOf(wire).mapNotNull { it?.audioTrack }.mapNotNull { it?.id }.firstOrNull()
        value10?.let { mAudioTrackId = it }
        val value11 = listOf(wire).mapNotNull { it?.audioTrack }.mapNotNull { it?.audioIsDefault }.firstOrNull()
        value11?.let { mIsDefaultAudio = it }
        val value12 = listOf(wire).mapNotNull { it?.audioTrack }.mapNotNull { it?.isAutoDubbed }.firstOrNull()
        value12?.let { mIsAutoDubbed = it }
        val value13 = listOf(wire).mapNotNull { it?.width }.firstOrNull()
        value13?.let { mWidth = it }
        val value14 = listOf(wire).mapNotNull { it?.height }.firstOrNull()
        value14?.let { mHeight = it }
        val value15 = listOf(wire).mapNotNull { it?.fps }.firstOrNull()
        value15?.let { mFps = it }
        val value16 = listOf(wire).mapNotNull { it?.qualityLabel }.firstOrNull()
        value16?.let { mQualityLabel = it }
        val value17 = listOf(wire).mapNotNull { it?.quality }.firstOrNull()
        value17?.let { mQuality = it }
        val value18 = listOf(wire).mapNotNull { it?.audioSampleRate }.firstOrNull()
        value18?.let { mAudioSamplingRate = it }
        val value19 = listOf(wire).mapNotNull { it?.type }.firstOrNull()
        value19?.let { mFormat = it }
        val value20 = listOf(wire).mapNotNull { it?.approxDurationMs }.firstOrNull()
        value20?.let { mApproxDurationMs = it }
        val value21 = listOf(wire).mapNotNull { it?.lastModified }.firstOrNull()
        value21?.let { mLastModified = it }
        val value22 = listOf(wire).mapNotNull { it?.targetDurationSec }.firstOrNull()
        value22?.let { mTargetDurationSec = it }
        val value23 = listOf(wire).mapNotNull { it?.maxDvrDurationSec }.firstOrNull()
        value23?.let { mMaxDvrDurationSec = it }
        val value24 = listOf(wire).mapNotNull { it?.isDrc }.firstOrNull()
        value24?.let { mIsDrc = it }
        val value25 = listOf(wire).mapNotNull { it?.isVb }.firstOrNull()
        value25?.let { mIsVb = it }
        val value26 = listOf(wire).mapNotNull { it?.captionTrack }.mapNotNull { it?.displayName }.firstOrNull()
        value26?.let { mCaptionName = it }
        val value27 = listOf(wire).mapNotNull { it?.captionTrack }.mapNotNull { it?.vssId }.firstOrNull()
        value27?.let { mCaptionVssId = it }
        val value28 = listOf(wire).mapNotNull { it?.captionTrack }.mapNotNull { it?.kind }.firstOrNull()
        value28?.let { mCaptionKind = it }
        val value29 = listOf(wire).mapNotNull { it?.indexRange }.firstOrNull()
        value29?.let { mIndexRange = it }
        val value30 = listOf(wire).mapNotNull { it?.initRange }.firstOrNull()
        value30?.let { mInitRange = it }
    }
}
