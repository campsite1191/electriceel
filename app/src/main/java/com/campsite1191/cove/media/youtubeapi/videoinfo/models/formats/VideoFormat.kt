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

    protected var mITag = 0

    protected var mUrl: String? = null

    protected var mCipher: String? = null

    protected var mSignatureCipher: String? = null

    protected var mMimeType: String? = null

    protected var mContentLength: String? = null

    protected var mBitrate = 0

    protected var mAverageBitrate = 0

    protected var mProjectionType: String? = null

    protected var mXtags: String? = null

    protected var mAudioTrackId: String? = null

    protected var mIsDefaultAudio = false

    protected var mIsAutoDubbed = false

    protected var mWidth = -1

    protected var mHeight = -1

    protected var mFps = 0

    private var mLmt: String? = null

    protected var mQualityLabel: String? = null

    protected var mQuality: String? = null

    private var mRealSignature: String? = null

    protected var mAudioSamplingRate: String? = null

    private var mSourceURL: String? = null
    private var mSegmentUrlList: List<String>? = null
    private var mGlobalSegmentList: List<String>? = null

    /**
     * New format type FORMAT_STREAM_TYPE_OTF or null
     */
    protected var mFormat: String? = null

    private var mTemplateMetadataUrl: String? = null
    private var mTemplateSegmentUrl: String? = null

    protected var mApproxDurationMs: String? = null

    protected var mLastModified: String? = null

    private var mLanguage: String? = null

    protected var mTargetDurationSec = 0

    protected var mMaxDvrDurationSec = 0

    protected var mIsDrc = false

    protected var mIsVb = false

    // A live stream's caption formats (text/mp4) name the caption track they carry
    protected var mCaptionName: String? = null

    protected var mCaptionVssId: String? = null

    protected var mCaptionKind: String? = null

    private var mUrlHolder: VideoUrlHolder? = null

    fun getUrl(): String? {
        return getUrlHolder().getUrl()
    }

    fun setUrl(url: String?) {
        getUrlHolder().setUrl(url)
    }

    fun getMimeType(): String? {
        return mMimeType
    }

    fun setMimeType(mimeType: String?) {
        mMimeType = mimeType
    }

    fun getITag(): Int {
        return mITag
    }

    fun setITag(itag: Int) {
        mITag = itag
    }

    fun isDrc(): Boolean {
        return mIsDrc
    }

    fun isVb(): Boolean {
        return mIsVb
    }

    fun getContentLength(): String? {
        return mContentLength
    }

    fun setContentLength(contentLength: String?) {
        mContentLength = contentLength
    }

    fun getBitrate(): Int {
        return mBitrate
    }

    fun setBitrate(bitrate: Int) {
        mBitrate = bitrate
    }

    fun getProjectionType(): String? {
        return mProjectionType
    }

    fun setProjectionType(projectionType: String?) {
        mProjectionType = projectionType
    }

    fun getXtags(): String? {
        return mXtags
    }

    fun setXtags(xtags: String?) {
        mXtags = xtags
    }

    fun getAudioTrackId(): String? {
        return mAudioTrackId
    }

    fun isAutoDubbed(): Boolean {
        return mIsAutoDubbed
    }

    fun getWidth(): Int {
        return mWidth
    }

    fun setWidth(width: Int) {
        mWidth = width
    }

    fun getHeight(): Int {
        return mHeight
    }

    fun setHeight(height: Int) {
        mHeight = height
    }

    fun getFps(): Int {
        return mFps
    }

    fun setFps(fps: Int) {
        mFps = fps
    }

    fun getLmt(): String? {
        return mLmt
    }

    fun setLmt(lmt: String?) {
        mLmt = lmt
    }

    fun getQualityLabel(): String? {
        return mQualityLabel
    }

    fun setQualityLabel(qualityLabel: String?) {
        mQualityLabel = qualityLabel
    }

    fun getQuality(): String? {
        return mQuality
    }

    fun setQuality(quality: String?) {
        mQuality = quality
    }

    fun belongsToType(type: String?): Boolean {
        return type == null || ITagUtils.belongsToType(type, getITag())
    }

    fun setAudioSamplingRate(audioSamplingRate: String?) {
        mAudioSamplingRate = audioSamplingRate
    }

    fun getAudioSamplingRate(): String? {
        return mAudioSamplingRate
    }

    fun getSourceURL(): String? {
        return mSourceURL
    }

    fun setSourceURL(sourceURL: String?) {
        mSourceURL = sourceURL
    }

    fun getSegmentUrlList(): List<String>? {
        return mSegmentUrlList
    }

    fun setSegmentUrlList(urls: List<String>?) {
        mSegmentUrlList = urls
    }

    fun getGlobalSegmentList(): List<String>? {
        return mGlobalSegmentList
    }

    fun setGlobalSegmentList(segments: List<String>?) {
        mGlobalSegmentList = segments
    }

    fun getFormat(): String? {
        return mFormat
    }

    fun isOTF(): Boolean {
        return mFormat == FORMAT_STREAM_TYPE_OTF
    }

    /**
     * Contains segments list and durations (required for stream switch!!!)
     */
    fun getOtfInitUrl(): String? {
        if (mTemplateMetadataUrl == null && getUrl() != null) {
            mTemplateMetadataUrl = getUrl() + "&sq=0"
        }

        return mTemplateMetadataUrl
    }

    fun getOtfTemplateUrl(): String? {
        if (mTemplateSegmentUrl == null && getUrl() != null) {
            mTemplateSegmentUrl = getUrl() + "&sq=\$Number$"
        }

        return mTemplateSegmentUrl
    }

    fun getLanguage(): String? {
        if (mLanguage != null) {
            return mLanguage
        }

        val urlHolderLang = getUrlHolder().getLanguage()

        return urlHolderLang ?: YouTubeHelper.getSabrLanguage(mAudioTrackId, mIsAutoDubbed, mIsDefaultAudio)
    }

    /**
     * Named as a video's subtitles are (see CaptionTrack#getName): auto-generated ones end with the translate marker
     */
    fun getCaptionName(): String? {
        return CaptionTrack.toName(mCaptionName, mCaptionKind)
    }

    fun getCaptionVssId(): String? {
        return mCaptionVssId
    }

    fun getApproxDurationMs(): String? {
        return mApproxDurationMs
    }

    fun getAverageBitrate(): Int {
        return mAverageBitrate
    }

    fun getLastModified(): String? {
        return mLastModified
    }

    fun getTargetDurationSec(): Int {
        return mTargetDurationSec
    }

    fun getMaxDvrDurationSec(): Int {
        return mMaxDvrDurationSec
    }

    fun getUrlHolder(): VideoUrlHolder {
        if (mUrlHolder == null) {
            mUrlHolder = VideoUrlHolder(mUrl, mCipher, mSignatureCipher)
        }

        return mUrlHolder!!
    }

    override fun toString(): String {
        return String.format(
            "{Url: %s, Source url: %s, Signature: %s, Clen: %s, Width: %s, Height: %s, ITag: %s}",
            getUrl(),
            getSourceURL(),
            getUrlHolder().getSignature(),
            getContentLength(),
            getWidth(),
            getHeight(),
            getITag()
        )
    }

    /**
     * Its URL was refused (see FormatUrlRefusedException): the format is the SABR URL's, as when the answer has no URLs (see isBroken)
     */
    fun clearUrl() {
        mUrl = null
        mCipher = null
        mSignatureCipher = null
        getUrlHolder().clear()
    }

    fun isBroken(): Boolean {
        return listOf(mUrl, mCipher, mSignatureCipher).all { it == null }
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
        override fun deserialize(decoder: Decoder): VideoFormat =
            VideoFormat().also { it.applyWire(JsonWire.serializer().deserialize(decoder)) }
        override fun serialize(encoder: Encoder, value: VideoFormat) {
            error("VideoFormat is decode-only")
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
    }
}
