package com.campsite1191.cove.media.youtubeapi.videoinfo.models.formats

import com.campsite1191.cove.media.googlecommon.common.converters.jsonpath.JsonPath
import com.campsite1191.cove.media.googlecommon.common.helpers.YouTubeHelper
import com.campsite1191.cove.sharedutils.helpers.Helpers
import com.campsite1191.cove.media.youtubeapi.formatbuilders.utils.ITagUtils
import com.campsite1191.cove.media.youtubeapi.videoinfo.models.CaptionTrack
import com.campsite1191.cove.media.youtubeapi.videoinfo.models.VideoUrlHolder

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

    @JsonPath("$.itag")
    private var mITag = 0

    @JsonPath("$.url")
    private var mUrl: String? = null

    @JsonPath("$.cipher")
    private var mCipher: String? = null

    @JsonPath("$.signatureCipher")
    private var mSignatureCipher: String? = null

    @JsonPath("$.mimeType")
    private var mMimeType: String? = null

    @JsonPath("$.contentLength")
    private var mContentLength: String? = null

    @JsonPath("$.bitrate")
    private var mBitrate = 0

    @JsonPath("$.averageBitrate")
    private var mAverageBitrate = 0

    @JsonPath("$.projectionType")
    private var mProjectionType: String? = null

    @JsonPath("$.xtags")
    private var mXtags: String? = null

    @JsonPath("$.audioTrack.id")
    private var mAudioTrackId: String? = null

    @JsonPath("$.audioTrack.audioIsDefault")
    private var mIsDefaultAudio = false

    @JsonPath("$.audioTrack.isAutoDubbed")
    private var mIsAutoDubbed = false

    @JsonPath("$.width")
    private var mWidth = -1

    @JsonPath("$.height")
    private var mHeight = -1

    @JsonPath("$.fps")
    private var mFps = 0

    private var mLmt: String? = null

    @JsonPath("$.qualityLabel")
    private var mQualityLabel: String? = null

    @JsonPath("$.quality")
    private var mQuality: String? = null

    private var mRealSignature: String? = null

    @JsonPath("$.audioSampleRate")
    private var mAudioSamplingRate: String? = null

    private var mSourceURL: String? = null
    private var mSegmentUrlList: List<String>? = null
    private var mGlobalSegmentList: List<String>? = null

    /**
     * New format type FORMAT_STREAM_TYPE_OTF or null
     */
    @JsonPath("$.type")
    private var mFormat: String? = null

    private var mTemplateMetadataUrl: String? = null
    private var mTemplateSegmentUrl: String? = null

    @JsonPath("$.approxDurationMs")
    private var mApproxDurationMs: String? = null

    @JsonPath("$.lastModified")
    private var mLastModified: String? = null

    private var mLanguage: String? = null

    @JsonPath("$.targetDurationSec")
    private var mTargetDurationSec = 0

    @JsonPath("$.maxDvrDurationSec")
    private var mMaxDvrDurationSec = 0

    @JsonPath("$.isDrc")
    private var mIsDrc = false

    @JsonPath("$.isVb")
    private var mIsVb = false

    // A live stream's caption formats (text/mp4) name the caption track they carry
    @JsonPath("$.captionTrack.displayName")
    private var mCaptionName: String? = null

    @JsonPath("$.captionTrack.vssId")
    private var mCaptionVssId: String? = null

    @JsonPath("$.captionTrack.kind")
    private var mCaptionKind: String? = null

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
        return Helpers.allNulls(mUrl, mCipher, mSignatureCipher)
    }
}
