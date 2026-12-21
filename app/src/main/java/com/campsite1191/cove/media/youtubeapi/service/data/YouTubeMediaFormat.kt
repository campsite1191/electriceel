package com.campsite1191.cove.media.youtubeapi.service.data

import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaFormat
import com.campsite1191.cove.sharedutils.helpers.Helpers
import com.campsite1191.cove.media.youtubeapi.formatbuilders.utils.ITagUtils
import com.campsite1191.cove.media.youtubeapi.videoinfo.models.formats.AdaptiveVideoFormat
import com.campsite1191.cove.media.youtubeapi.videoinfo.models.formats.RegularVideoFormat
import com.campsite1191.cove.media.youtubeapi.videoinfo.models.formats.VideoFormat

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

    override val url: String? get() = mUrl

    fun setUrl(url: String?) {
        mUrl = url
    }

    override val mimeType: String? get() = mMimeType

    fun setMimeType(mimeType: String?) {
        mMimeType = mimeType
    }

    override val iTag: String get() = mITag ?: ""

    fun setITag(itag: String?) {
        mITag = itag
    }

    override val isDrc: Boolean get() = mIsDrc

    override val isVb: Boolean get() = mIsVb

    override val clen: String? get() = mClen

    fun setClen(clen: String?) {
        mClen = clen
    }

    override val bitrate: String get() = mBitrate ?: ""

    fun setBitrate(bitrate: String?) {
        mBitrate = bitrate
    }

    override val projectionType: String? get() = mProjectionType

    override val xtags: String? get() = mXtags

    override val audioTrackId: String? get() = mAudioTrackId

    override val width: Int get() = mWidth

    fun setWidth(width: Int) {
        mWidth = width
    }

    override val height: Int get() = mHeight

    fun setHeight(height: Int) {
        mHeight = height
    }

    override val index: String? get() = mIndex

    fun setIndex(index: String?) {
        mIndex = index
    }

    override val init: String? get() = mInit

    fun setInit(init: String?) {
        mInit = init
    }

    override val fps: String get() = mFps ?: ""

    fun setFps(fps: String?) {
        mFps = fps
    }

    override val lmt: String? get() = mLmt

    override val qualityLabel: String? get() = mQualityLabel

    override val format: String? get() = mFormat

    override val isOtf: Boolean get() = mIsOtf

    override val otfInitUrl: String? get() = mOtfInitUrl

    override val otfTemplateUrl: String? get() = mOtfTemplateUrl

    override val quality: String? get() = null

    override val signature: String? get() = null

    fun setAudioSamplingRate(audioSamplingRate: String?) {
        // Not used: the audio sampling rate comes from the itag (see ITagUtils.getAudioRateByTag)
    }

    override val audioSamplingRate: String? get() = null

    fun setSourceUrl(sourceUrl: String?) {
        mSourceUrl = sourceUrl
    }

    override val sourceUrl: String? get() = mSourceUrl

    override val segmentUrlList: List<String>? get() = mSegmentUrlList

    fun setSegmentUrlList(urls: List<String>?) {
        mSegmentUrlList = urls
    }

    override val globalSegmentList: List<String>? get() = mGlobalSegmentList

    fun setGlobalSegmentList(segments: List<String>?) {
        mGlobalSegmentList = segments
    }

    override val language: String? get() = mLanguage

    override val targetDurationSec: Int get() = mTargetDurationSec

    override val maxDvrDurationSec: Int get() = mMaxDvrDurationSec

    override val approxDurationMs: Int get() = mApproxDurationMs

    override val captionName: String? get() = mCaptionName

    override val captionVssId: String? get() = mCaptionVssId

    fun getIndexRange(): String? = mIndexRange

    fun setIndexRange(indexRange: String?) {
        mIndexRange = indexRange
    }

    override fun compareTo(other: MediaFormat): Int {
        return ITagUtils.compare(iTag, other.iTag)
    }

    override fun toString(): String {
        return String.format(
            "{Url: %s, Source url: %s, Signature: %s, Clen: %s, Width: %s, Height: %s, ITag: %s}",
            url,
            sourceUrl,
            signature,
            clen,
            width,
            height,
            iTag
        )
    }

    fun getAudioQuality(): String? = mAudioQuality

    override val formatType: Int get() = mFormatType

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
