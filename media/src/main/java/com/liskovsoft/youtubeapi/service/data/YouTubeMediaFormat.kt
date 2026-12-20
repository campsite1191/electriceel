package com.liskovsoft.youtubeapi.service.data

import com.liskovsoft.mediaserviceinterfaces.data.MediaFormat
import com.liskovsoft.sharedutils.helpers.Helpers
import com.liskovsoft.youtubeapi.formatbuilders.utils.ITagUtils
import com.liskovsoft.youtubeapi.videoinfo.models.formats.AdaptiveVideoFormat
import com.liskovsoft.youtubeapi.videoinfo.models.formats.RegularVideoFormat
import com.liskovsoft.youtubeapi.videoinfo.models.formats.VideoFormat

class YouTubeMediaFormat : MediaFormat {
    private var mIndex: String? = null
    private var mIndexRange: String? = null
    private var mUrl: String? = null
    private var mMimeType: String? = null
    private var mITag: String? = null
    private var mIsDrc: Boolean = false
    private var mIsVb: Boolean = false
    private var mClen: String? = null
    private var mBitrate: String? = null
    private var mProjectionType: String? = null
    private var mXtags: String? = null
    private var mAudioTrackId: String? = null
    private var mWidth: Int = 0
    private var mHeight: Int = 0
    private var mInit: String? = null
    private var mFps: String? = null
    private var mLmt: String? = null
    private var mQualityLabel: String? = null
    private var mFormat: String? = null
    private var mIsOtf: Boolean = false
    private var mOtfInitUrl: String? = null
    private var mOtfTemplateUrl: String? = null
    private var mSourceUrl: String? = null
    private var mSegmentUrlList: List<String>? = null
    private var mGlobalSegmentList: List<String>? = null
    private var mAudioQuality: String? = null
    private var mFormatType: Int = 0
    private var mLanguage: String? = null
    private var mTargetDurationSec: Int = 0
    private var mMaxDvrDurationSec: Int = 0
    private var mApproxDurationMs: Int = 0
    private var mCaptionName: String? = null
    private var mCaptionVssId: String? = null

    override fun getUrl(): String? = mUrl

    fun setUrl(url: String?) {
        mUrl = url
    }

    override fun getMimeType(): String? = mMimeType

    fun setMimeType(mimeType: String?) {
        mMimeType = mimeType
    }

    override fun getITag(): String = mITag ?: ""

    fun setITag(itag: String?) {
        mITag = itag
    }

    override fun isDrc(): Boolean = mIsDrc

    override fun isVb(): Boolean = mIsVb

    override fun getClen(): String? = mClen

    fun setClen(clen: String?) {
        mClen = clen
    }

    override fun getBitrate(): String = mBitrate ?: ""

    fun setBitrate(bitrate: String?) {
        mBitrate = bitrate
    }

    override fun getProjectionType(): String? = mProjectionType

    override fun getXtags(): String? = mXtags

    override fun getAudioTrackId(): String? = mAudioTrackId

    override fun getWidth(): Int = mWidth

    fun setWidth(width: Int) {
        mWidth = width
    }

    override fun getHeight(): Int = mHeight

    fun setHeight(height: Int) {
        mHeight = height
    }

    override fun getIndex(): String? = mIndex

    fun setIndex(index: String?) {
        mIndex = index
    }

    override fun getInit(): String? = mInit

    fun setInit(init: String?) {
        mInit = init
    }

    override fun getFps(): String = mFps ?: ""

    fun setFps(fps: String?) {
        mFps = fps
    }

    override fun getLmt(): String? = mLmt

    override fun getQualityLabel(): String? = mQualityLabel

    override fun getFormat(): String? = mFormat

    override fun isOtf(): Boolean = mIsOtf

    override fun getOtfInitUrl(): String? = mOtfInitUrl

    override fun getOtfTemplateUrl(): String? = mOtfTemplateUrl

    override fun getQuality(): String? = null

    override fun getSignature(): String? = null

    fun setAudioSamplingRate(audioSamplingRate: String?) {
        // Not used: the audio sampling rate comes from the itag (see ITagUtils.getAudioRateByTag)
    }

    override fun getAudioSamplingRate(): String? = null

    fun setSourceUrl(sourceUrl: String?) {
        mSourceUrl = sourceUrl
    }

    override fun getSourceUrl(): String? = mSourceUrl

    override fun getSegmentUrlList(): List<String>? = mSegmentUrlList

    fun setSegmentUrlList(urls: List<String>?) {
        mSegmentUrlList = urls
    }

    override fun getGlobalSegmentList(): List<String>? = mGlobalSegmentList

    fun setGlobalSegmentList(segments: List<String>?) {
        mGlobalSegmentList = segments
    }

    override fun getLanguage(): String? = mLanguage

    override fun getTargetDurationSec(): Int = mTargetDurationSec

    override fun getMaxDvrDurationSec(): Int = mMaxDvrDurationSec

    override fun getApproxDurationMs(): Int = mApproxDurationMs

    override fun getCaptionName(): String? = mCaptionName

    override fun getCaptionVssId(): String? = mCaptionVssId

    fun getIndexRange(): String? = mIndexRange

    fun setIndexRange(indexRange: String?) {
        mIndexRange = indexRange
    }

    override fun compareTo(other: MediaFormat): Int {
        return ITagUtils.compare(getITag(), other.getITag())
    }

    override fun toString(): String {
        return String.format(
            "{Url: %s, Source url: %s, Signature: %s, Clen: %s, Width: %s, Height: %s, ITag: %s}",
            getUrl(),
            getSourceUrl(),
            getSignature(),
            getClen(),
            getWidth(),
            getHeight(),
            getITag()
        )
    }

    fun getAudioQuality(): String? = mAudioQuality

    override fun getFormatType(): Int = mFormatType

    companion object {
        @JvmStatic
        fun from(format: AdaptiveVideoFormat): MediaFormat {
            val mediaFormat = createBaseFormat(format)

            mediaFormat.mFormatType = if (format.isBroken()) MediaFormat.FORMAT_TYPE_SABR else MediaFormat.FORMAT_TYPE_DASH

            mediaFormat.mIndex = format.getIndex()

            val indexRange = format.getIndexRange()

            if (indexRange != null) {
                mediaFormat.mIndexRange = indexRange.toString()
            }

            mediaFormat.mInit = format.getInit()

            return mediaFormat
        }

        @JvmStatic
        fun from(format: RegularVideoFormat): MediaFormat {
            val mediaFormat = createBaseFormat(format)

            mediaFormat.mFormatType = MediaFormat.FORMAT_TYPE_REGULAR

            mediaFormat.mAudioQuality = format.getAudioQuality()

            return mediaFormat
        }

        private fun createBaseFormat(format: VideoFormat): YouTubeMediaFormat {
            val mediaFormat = YouTubeMediaFormat()

            mediaFormat.mUrl = format.getUrl()
            mediaFormat.mMimeType = format.getMimeType()
            val iTag = if (format.getITag() == 0) "" else format.getITag().toString()
            mediaFormat.mITag = iTag
            mediaFormat.mIsDrc = format.isDrc()
            mediaFormat.mIsVb = format.isVb()
            mediaFormat.mClen = format.getContentLength()
            val bitrate = if (format.getBitrate() == 0) "" else format.getBitrate().toString()
            mediaFormat.mBitrate = bitrate
            mediaFormat.mWidth = format.getWidth()
            mediaFormat.mHeight = format.getHeight()
            val fps = if (format.getFps() == 0) "" else format.getFps().toString()
            mediaFormat.mFps = fps
            mediaFormat.mFormat = format.getFormat()
            mediaFormat.mIsOtf = format.isOTF()
            mediaFormat.mOtfInitUrl = format.getOtfInitUrl()
            mediaFormat.mOtfTemplateUrl = format.getOtfTemplateUrl()
            mediaFormat.mSourceUrl = format.getSourceURL()
            mediaFormat.mSegmentUrlList = format.getSegmentUrlList()
            mediaFormat.mGlobalSegmentList = format.getGlobalSegmentList()
            mediaFormat.mLanguage = format.getLanguage()
            mediaFormat.mXtags = format.getXtags()
            mediaFormat.mAudioTrackId = format.getAudioTrackId()
            mediaFormat.mTargetDurationSec = format.getTargetDurationSec()
            mediaFormat.mLmt = format.getLastModified()
            mediaFormat.mQualityLabel = format.getQualityLabel()
            mediaFormat.mMaxDvrDurationSec = format.getMaxDvrDurationSec()
            mediaFormat.mApproxDurationMs = Helpers.parseInt(format.getApproxDurationMs())
            mediaFormat.mCaptionName = format.getCaptionName()
            mediaFormat.mCaptionVssId = format.getCaptionVssId()

            return mediaFormat
        }
    }
}
