package com.campsite1191.cove.media.youtubeapi.videoinfo.models.formats

import com.campsite1191.cove.media.googlecommon.common.helpers.YouTubeHelper
import com.campsite1191.cove.media.youtubeapi.formatbuilders.utils.ITagUtils
import com.campsite1191.cove.media.youtubeapi.videoinfo.models.CaptionTrack
import com.campsite1191.cove.media.youtubeapi.videoinfo.models.VideoUrlHolder
import com.campsite1191.cove.util.helpers.Helpers
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder

@Serializable(with = VideoFormat.JsonSerializer2::class)
open class VideoFormat {
    companion object {
        private const val FORMAT_STREAM_TYPE_OTF = "FORMAT_STREAM_TYPE_OTF"

        // DASH params
        const val CLEN = "clen"
        const val BITRATE = "bitrate"
        const val PROJECTION_TYPE = "projection_type"
        const val XTAGS = "xtags"
        const val SIZE = "size"
        const val INDEX = "index"
        const val FPS = "fps"
        const val LMT = "lmt"
        const val QUALITY_LABEL = "quality_label"
        const val INIT = "init"
        // End DASH params

        // Regular video params
        const val QUALITY = "quality"
        // End Regular params
    }

    @get:JvmName("getMITag")
    @set:JvmName("setMITag")
    protected var iTag = 0

    @get:JvmName("getMUrl")
    @set:JvmName("setMUrl")
    protected var url: String? = null

    @get:JvmName("getMCipher")
    @set:JvmName("setMCipher")
    protected var cipher: String? = null

    @get:JvmName("getMSignatureCipher")
    @set:JvmName("setMSignatureCipher")
    protected var signatureCipher: String? = null

    @get:JvmName("getMMimeType")
    @set:JvmName("setMMimeType")
    protected var mimeType: String? = null

    @get:JvmName("getMContentLength")
    @set:JvmName("setMContentLength")
    protected var contentLength: String? = null

    @get:JvmName("getMBitrate")
    @set:JvmName("setMBitrate")
    protected var bitrate = 0

    @get:JvmName("getMAverageBitrate")
    @set:JvmName("setMAverageBitrate")
    protected var averageBitrate = 0

    @get:JvmName("getMProjectionType")
    @set:JvmName("setMProjectionType")
    protected var projectionType: String? = null

    @get:JvmName("getMXtags")
    @set:JvmName("setMXtags")
    protected var xtags: String? = null

    @get:JvmName("getMAudioTrackId")
    @set:JvmName("setMAudioTrackId")
    protected var audioTrackId: String? = null

    @get:JvmName("getMIsDefaultAudio")
    @set:JvmName("setMIsDefaultAudio")
    protected var isDefaultAudio = false

    @get:JvmName("getMIsAutoDubbed")
    @set:JvmName("setMIsAutoDubbed")
    protected var isAutoDubbed = false

    @get:JvmName("getMWidth")
    @set:JvmName("setMWidth")
    protected var width = -1

    @get:JvmName("getMHeight")
    @set:JvmName("setMHeight")
    protected var height = -1

    @get:JvmName("getMFps")
    @set:JvmName("setMFps")
    protected var fps = 0

    private var lmtValue: String? = null

    @get:JvmName("getMQualityLabel")
    @set:JvmName("setMQualityLabel")
    protected var qualityLabel: String? = null

    @get:JvmName("getMQuality")
    @set:JvmName("setMQuality")
    protected var quality: String? = null

    private var realSignature: String? = null

    @get:JvmName("getMAudioSamplingRate")
    @set:JvmName("setMAudioSamplingRate")
    protected var audioSamplingRate: String? = null

    private var sourceURLValue: String? = null
    private var segmentUrlListValue: List<String>? = null
    private var globalSegmentListValue: List<String>? = null

    /**
     * New format type FORMAT_STREAM_TYPE_OTF or null
     */
    @get:JvmName("getMFormat")
    @set:JvmName("setMFormat")
    protected var format: String? = null

    private var templateMetadataUrl: String? = null
    private var templateSegmentUrl: String? = null

    @get:JvmName("getMApproxDurationMs")
    @set:JvmName("setMApproxDurationMs")
    protected var approxDurationMs: String? = null

    @get:JvmName("getMLastModified")
    @set:JvmName("setMLastModified")
    protected var lastModified: String? = null

    private var languageValue: String? = null

    @get:JvmName("getMTargetDurationSec")
    @set:JvmName("setMTargetDurationSec")
    protected var targetDurationSec = 0

    @get:JvmName("getMMaxDvrDurationSec")
    @set:JvmName("setMMaxDvrDurationSec")
    protected var maxDvrDurationSec = 0

    @get:JvmName("getMIsDrc")
    @set:JvmName("setMIsDrc")
    protected var isDrc = false

    @get:JvmName("getMIsVb")
    @set:JvmName("setMIsVb")
    protected var isVb = false

    // A live stream's caption formats (text/mp4) name the caption track they carry
    @get:JvmName("getMCaptionName")
    @set:JvmName("setMCaptionName")
    protected var captionName: String? = null

    @get:JvmName("getMCaptionVssId")
    @set:JvmName("setMCaptionVssId")
    protected var captionVssId: String? = null

    @get:JvmName("getMCaptionKind")
    @set:JvmName("setMCaptionKind")
    protected var captionKind: String? = null

    private var urlHolderValue: VideoUrlHolder? = null

    fun getUrl(): String? = getUrlHolder().getUrl()

    fun setUrl(url: String?) {
        getUrlHolder().setUrl(url)
    }

    fun getMimeType(): String? = mimeType

    fun setMimeType(mimeType: String?) {
        this.mimeType = mimeType
    }

    fun getITag(): Int = iTag

    fun setITag(itag: Int) {
        iTag = itag
    }

    fun isDrc(): Boolean = isDrc

    fun isVb(): Boolean = isVb

    fun getContentLength(): String? = contentLength

    fun setContentLength(contentLength: String?) {
        this.contentLength = contentLength
    }

    fun getBitrate(): Int = bitrate

    fun setBitrate(bitrate: Int) {
        this.bitrate = bitrate
    }

    fun getProjectionType(): String? = projectionType

    fun setProjectionType(projectionType: String?) {
        this.projectionType = projectionType
    }

    fun getXtags(): String? = xtags

    fun setXtags(xtags: String?) {
        this.xtags = xtags
    }

    fun getAudioTrackId(): String? = audioTrackId

    fun isAutoDubbed(): Boolean = isAutoDubbed

    fun getWidth(): Int = width

    fun setWidth(width: Int) {
        this.width = width
    }

    fun getHeight(): Int = height

    fun setHeight(height: Int) {
        this.height = height
    }

    fun getFps(): Int = fps

    fun setFps(fps: Int) {
        this.fps = fps
    }

    fun getLmt(): String? = lmtValue

    fun setLmt(lmt: String?) {
        lmtValue = lmt
    }

    fun getQualityLabel(): String? = qualityLabel

    fun setQualityLabel(qualityLabel: String?) {
        this.qualityLabel = qualityLabel
    }

    fun getQuality(): String? = quality

    fun setQuality(quality: String?) {
        this.quality = quality
    }

    fun belongsToType(type: String?): Boolean = type == null || ITagUtils.belongsToType(type, getITag())

    fun setAudioSamplingRate(audioSamplingRate: String?) {
        this.audioSamplingRate = audioSamplingRate
    }

    fun getAudioSamplingRate(): String? = audioSamplingRate

    fun getSourceURL(): String? = sourceURLValue

    fun setSourceURL(sourceURL: String?) {
        sourceURLValue = sourceURL
    }

    fun getSegmentUrlList(): List<String>? = segmentUrlListValue

    fun setSegmentUrlList(urls: List<String>?) {
        segmentUrlListValue = urls
    }

    fun getGlobalSegmentList(): List<String>? = globalSegmentListValue

    fun setGlobalSegmentList(segments: List<String>?) {
        globalSegmentListValue = segments
    }

    fun getFormat(): String? = format

    fun isOTF(): Boolean = format == FORMAT_STREAM_TYPE_OTF

    /**
     * Contains segments list and durations (required for stream switch!!!)
     */
    fun getOtfInitUrl(): String? {
        if (templateMetadataUrl == null && getUrl() != null) {
            templateMetadataUrl = getUrl() + "&sq=0"
        }

        return templateMetadataUrl
    }

    fun getOtfTemplateUrl(): String? {
        if (templateSegmentUrl == null && getUrl() != null) {
            templateSegmentUrl = getUrl() + "&sq=\$Number$"
        }

        return templateSegmentUrl
    }

    fun getLanguage(): String? {
        if (languageValue != null) {
            return languageValue
        }

        val urlHolderLang = getUrlHolder().getLanguage()

        return urlHolderLang ?: YouTubeHelper.getSabrLanguage(audioTrackId, isAutoDubbed, isDefaultAudio)
    }

    /**
     * Named as a video's subtitles are (see CaptionTrack#getName): auto-generated ones end with the translate marker
     */
    fun getCaptionName(): String? = CaptionTrack.toName(captionName, captionKind)

    fun getCaptionVssId(): String? = captionVssId

    fun getApproxDurationMs(): String? = approxDurationMs

    fun getAverageBitrate(): Int = averageBitrate

    fun getLastModified(): String? = lastModified

    fun getTargetDurationSec(): Int = targetDurationSec

    fun getMaxDvrDurationSec(): Int = maxDvrDurationSec

    fun getUrlHolder(): VideoUrlHolder {
        if (urlHolderValue == null) {
            urlHolderValue = VideoUrlHolder(url, cipher, signatureCipher)
        }

        return urlHolderValue!!
    }

    override fun toString(): String = String.format(
        "{Url: %s, Source url: %s, Signature: %s, Clen: %s, Width: %s, Height: %s, ITag: %s}",
        getUrl(),
        getSourceURL(),
        getUrlHolder().getSignature(),
        getContentLength(),
        getWidth(),
        getHeight(),
        getITag()
    )

    /**
     * Its URL was refused (see FormatUrlRefusedException): the format is the SABR URL's, as when the answer has no URLs (see isBroken)
     */
    fun clearUrl() {
        url = null
        cipher = null
        signatureCipher = null
        getUrlHolder().clear()
    }

    fun isBroken(): Boolean = listOf(url, cipher, signatureCipher).all { it == null }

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
        val captionTrack: JsonWireCaptionTrack? = null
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

    internal object JsonSerializer2 : KSerializer<VideoFormat> {
        override val descriptor: SerialDescriptor = JsonWire.serializer().descriptor
        override fun deserialize(decoder: Decoder): VideoFormat = VideoFormat().also { it.applyWire(JsonWire.serializer().deserialize(decoder)) }
        override fun serialize(encoder: Encoder, value: VideoFormat) {
            error("VideoFormat is decode-only")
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
    }
}
