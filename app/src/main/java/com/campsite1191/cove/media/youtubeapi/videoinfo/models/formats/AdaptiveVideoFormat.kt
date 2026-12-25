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
        )

        internal object JsonSerializer2 : KSerializer<Range> {
            override val descriptor: SerialDescriptor = JsonWire.serializer().descriptor
            override fun deserialize(decoder: Decoder): Range = Range().also { it.applyWire(JsonWire.serializer().deserialize(decoder)) }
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

    private var indexRangeValue: Range? = null

    private var initRangeValue: Range? = null

    private var indexValue: String? = null
    private var initValue: String? = null

    val indexProp: String? get() {
        if (indexValue == null && indexRangeValue != null) {
            indexValue = indexRangeValue.toString()
        }

        return indexValue
    }

    fun updateIndex(index: String?) {
        indexValue = index
    }

    val init: String? get() {
        if (initValue == null && initRangeValue != null) {
            initValue = initRangeValue.toString()
        }

        return initValue
    }

    fun updateInit(init: String?) {
        initValue = init
    }

    val indexRangeProp: Range? get() = indexRangeValue

    val initRangeProp: Range? get() = initRangeValue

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
        override fun deserialize(decoder: Decoder): AdaptiveVideoFormat = AdaptiveVideoFormat().also { it.applyWire(JsonWire.serializer().deserialize(decoder)) }
        override fun serialize(encoder: Encoder, value: AdaptiveVideoFormat) {
            error("AdaptiveVideoFormat is decode-only")
        }
    }

    private fun applyWire(wire: JsonWire) {
        val value0 = listOf(wire).mapNotNull { it?.itag }.firstOrNull()
        value0?.let { iTag = it }
        val value1 = listOf(wire).mapNotNull { it?.url }.firstOrNull()
        value1?.let { url = it }
        val value2 = listOf(wire).mapNotNull { it?.cipher }.firstOrNull()
        value2?.let { cipher = it }
        val value3 = listOf(wire).mapNotNull { it?.signatureCipher }.firstOrNull()
        value3?.let { signatureCipher = it }
        val value4 = listOf(wire).mapNotNull { it?.mimeType }.firstOrNull()
        value4?.let { mimeType = it }
        val value5 = listOf(wire).mapNotNull { it?.contentLength }.firstOrNull()
        value5?.let { contentLength = it }
        val value6 = listOf(wire).mapNotNull { it?.bitrate }.firstOrNull()
        value6?.let { bitrate = it }
        val value7 = listOf(wire).mapNotNull { it?.averageBitrate }.firstOrNull()
        value7?.let { averageBitrate = it }
        val value8 = listOf(wire).mapNotNull { it?.projectionType }.firstOrNull()
        value8?.let { projectionType = it }
        val value9 = listOf(wire).mapNotNull { it?.xtags }.firstOrNull()
        value9?.let { xtags = it }
        val value10 = listOf(wire).mapNotNull { it?.audioTrack }.mapNotNull { it?.id }.firstOrNull()
        value10?.let { audioTrackId = it }
        val value11 = listOf(wire).mapNotNull { it?.audioTrack }.mapNotNull { it?.audioIsDefault }.firstOrNull()
        value11?.let { isDefaultAudio = it }
        val value12 = listOf(wire).mapNotNull { it?.audioTrack }.mapNotNull { it?.isAutoDubbed }.firstOrNull()
        value12?.let { isAutoDubbed = it }
        val value13 = listOf(wire).mapNotNull { it?.width }.firstOrNull()
        value13?.let { width = it }
        val value14 = listOf(wire).mapNotNull { it?.height }.firstOrNull()
        value14?.let { height = it }
        val value15 = listOf(wire).mapNotNull { it?.fps }.firstOrNull()
        value15?.let { fps = it }
        val value16 = listOf(wire).mapNotNull { it?.qualityLabel }.firstOrNull()
        value16?.let { qualityLabel = it }
        val value17 = listOf(wire).mapNotNull { it?.quality }.firstOrNull()
        value17?.let { quality = it }
        val value18 = listOf(wire).mapNotNull { it?.audioSampleRate }.firstOrNull()
        value18?.let { audioSamplingRate = it }
        val value19 = listOf(wire).mapNotNull { it?.type }.firstOrNull()
        value19?.let { format = it }
        val value20 = listOf(wire).mapNotNull { it?.approxDurationMs }.firstOrNull()
        value20?.let { approxDurationMs = it }
        val value21 = listOf(wire).mapNotNull { it?.lastModified }.firstOrNull()
        value21?.let { lastModified = it }
        val value22 = listOf(wire).mapNotNull { it?.targetDurationSec }.firstOrNull()
        value22?.let { targetDurationSec = it }
        val value23 = listOf(wire).mapNotNull { it?.maxDvrDurationSec }.firstOrNull()
        value23?.let { maxDvrDurationSec = it }
        val value24 = listOf(wire).mapNotNull { it?.isDrc }.firstOrNull()
        value24?.let { isDrc = it }
        val value25 = listOf(wire).mapNotNull { it?.isVb }.firstOrNull()
        value25?.let { isVb = it }
        val value26 = listOf(wire).mapNotNull { it?.captionTrack }.mapNotNull { it?.displayName }.firstOrNull()
        value26?.let { captionName = it }
        val value27 = listOf(wire).mapNotNull { it?.captionTrack }.mapNotNull { it?.vssId }.firstOrNull()
        value27?.let { captionVssId = it }
        val value28 = listOf(wire).mapNotNull { it?.captionTrack }.mapNotNull { it?.kind }.firstOrNull()
        value28?.let { captionKind = it }
        val value29 = listOf(wire).mapNotNull { it?.indexRange }.firstOrNull()
        value29?.let { indexRangeValue = it }
        val value30 = listOf(wire).mapNotNull { it?.initRange }.firstOrNull()
        value30?.let { initRangeValue = it }
    }
}
