package com.campsite1191.cove.media.youtubeapi.service.data

import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaFormat
import com.campsite1191.cove.media.youtubeapi.formatbuilders.utils.ITagUtils
import com.campsite1191.cove.media.youtubeapi.videoinfo.models.formats.AdaptiveVideoFormat
import com.campsite1191.cove.media.youtubeapi.videoinfo.models.formats.RegularVideoFormat
import com.campsite1191.cove.media.youtubeapi.videoinfo.models.formats.VideoFormat
import com.campsite1191.cove.util.helpers.Helpers

class YouTubeMediaFormat : MediaFormat {
    private var indexValue: String? = null
    private var indexRangeValue: String? = null
    private var urlValue: String? = null
    private var mimeTypeValue: String? = null
    private var iTagValue: String? = null
    private var isDrcValue: Boolean = false
    private var isVbValue: Boolean = false
    private var clenValue: String? = null
    private var bitrateValue: String? = null
    private var projectionTypeValue: String? = null
    private var xtagsValue: String? = null
    private var audioTrackIdValue: String? = null
    private var widthValue: Int = 0
    private var heightValue: Int = 0
    private var initValue: String? = null
    private var fpsValue: String? = null
    private var lmtValue: String? = null
    private var qualityLabelValue: String? = null
    private var formatValue: String? = null
    private var isOtfValue: Boolean = false
    private var otfInitUrlValue: String? = null
    private var otfTemplateUrlValue: String? = null
    private var sourceUrlValue: String? = null
    private var segmentUrlListValue: List<String>? = null
    private var globalSegmentListValue: List<String>? = null
    private var audioQualityValue: String? = null
    private var formatTypeValue: Int = 0
    private var languageValue: String? = null
    private var targetDurationSecValue: Int = 0
    private var maxDvrDurationSecValue: Int = 0
    private var approxDurationMsValue: Int = 0
    private var captionNameValue: String? = null
    private var captionVssIdValue: String? = null

    override val url: String? get() = urlValue

    fun setUrl(url: String?) {
        urlValue = url
    }

    override val mimeType: String? get() = mimeTypeValue

    fun setMimeType(mimeType: String?) {
        mimeTypeValue = mimeType
    }

    override val iTag: String get() = iTagValue ?: ""

    fun setITag(itag: String?) {
        iTagValue = itag
    }

    override val isDrc: Boolean get() = isDrcValue

    override val isVb: Boolean get() = isVbValue

    override val clen: String? get() = clenValue

    fun setClen(clen: String?) {
        clenValue = clen
    }

    override val bitrate: String get() = bitrateValue ?: ""

    fun setBitrate(bitrate: String?) {
        bitrateValue = bitrate
    }

    override val projectionType: String? get() = projectionTypeValue

    override val xtags: String? get() = xtagsValue

    override val audioTrackId: String? get() = audioTrackIdValue

    override val width: Int get() = widthValue

    fun setWidth(width: Int) {
        widthValue = width
    }

    override val height: Int get() = heightValue

    fun setHeight(height: Int) {
        heightValue = height
    }

    override val index: String? get() = indexValue

    fun setIndex(index: String?) {
        indexValue = index
    }

    override val init: String? get() = initValue

    fun setInit(init: String?) {
        initValue = init
    }

    override val fps: String get() = fpsValue ?: ""

    fun setFps(fps: String?) {
        fpsValue = fps
    }

    override val lmt: String? get() = lmtValue

    override val qualityLabel: String? get() = qualityLabelValue

    override val format: String? get() = formatValue

    override val isOtf: Boolean get() = isOtfValue

    override val otfInitUrl: String? get() = otfInitUrlValue

    override val otfTemplateUrl: String? get() = otfTemplateUrlValue

    override val quality: String? get() = null

    override val signature: String? get() = null

    fun setAudioSamplingRate(audioSamplingRate: String?) {
        // Not used: the audio sampling rate comes from the itag (see ITagUtils.getAudioRateByTag)
    }

    override val audioSamplingRate: String? get() = null

    fun setSourceUrl(sourceUrl: String?) {
        sourceUrlValue = sourceUrl
    }

    override val sourceUrl: String? get() = sourceUrlValue

    override val segmentUrlList: List<String>? get() = segmentUrlListValue

    fun setSegmentUrlList(urls: List<String>?) {
        segmentUrlListValue = urls
    }

    override val globalSegmentList: List<String>? get() = globalSegmentListValue

    fun setGlobalSegmentList(segments: List<String>?) {
        globalSegmentListValue = segments
    }

    override val language: String? get() = languageValue

    override val targetDurationSec: Int get() = targetDurationSecValue

    override val maxDvrDurationSec: Int get() = maxDvrDurationSecValue

    override val approxDurationMs: Int get() = approxDurationMsValue

    override val captionName: String? get() = captionNameValue

    override val captionVssId: String? get() = captionVssIdValue

    fun getIndexRange(): String? = indexRangeValue

    fun setIndexRange(indexRange: String?) {
        indexRangeValue = indexRange
    }

    override fun compareTo(other: MediaFormat): Int = ITagUtils.compare(iTag, other.iTag)

    override fun toString(): String = String.format(
        "{Url: %s, Source url: %s, Signature: %s, Clen: %s, Width: %s, Height: %s, ITag: %s}",
        url,
        sourceUrl,
        signature,
        clen,
        width,
        height,
        iTag
    )

    fun getAudioQuality(): String? = audioQualityValue

    override val formatType: Int get() = formatTypeValue

    companion object {
        fun from(format: AdaptiveVideoFormat): MediaFormat {
            val mediaFormat = createBaseFormat(format)

            mediaFormat.formatTypeValue = if (format.isBroken()) MediaFormat.FORMAT_TYPE_SABR else MediaFormat.FORMAT_TYPE_DASH

            mediaFormat.indexValue = format.getIndex()

            val indexRange = format.getIndexRange()

            if (indexRange != null) {
                mediaFormat.indexRangeValue = indexRange.toString()
            }

            mediaFormat.initValue = format.getInit()

            return mediaFormat
        }

        fun from(format: RegularVideoFormat): MediaFormat {
            val mediaFormat = createBaseFormat(format)

            mediaFormat.formatTypeValue = MediaFormat.FORMAT_TYPE_REGULAR

            mediaFormat.audioQualityValue = format.getAudioQuality()

            return mediaFormat
        }

        private fun createBaseFormat(format: VideoFormat): YouTubeMediaFormat {
            val mediaFormat = YouTubeMediaFormat()

            mediaFormat.urlValue = format.getUrl()
            mediaFormat.mimeTypeValue = format.getMimeType()
            val iTag = if (format.getITag() == 0) "" else format.getITag().toString()
            mediaFormat.iTagValue = iTag
            mediaFormat.isDrcValue = format.isDrc()
            mediaFormat.isVbValue = format.isVb()
            mediaFormat.clenValue = format.getContentLength()
            val bitrate = if (format.getBitrate() == 0) "" else format.getBitrate().toString()
            mediaFormat.bitrateValue = bitrate
            mediaFormat.widthValue = format.getWidth()
            mediaFormat.heightValue = format.getHeight()
            val fps = if (format.getFps() == 0) "" else format.getFps().toString()
            mediaFormat.fpsValue = fps
            mediaFormat.formatValue = format.getFormat()
            mediaFormat.isOtfValue = format.isOTF()
            mediaFormat.otfInitUrlValue = format.getOtfInitUrl()
            mediaFormat.otfTemplateUrlValue = format.getOtfTemplateUrl()
            mediaFormat.sourceUrlValue = format.getSourceURL()
            mediaFormat.segmentUrlListValue = format.getSegmentUrlList()
            mediaFormat.globalSegmentListValue = format.getGlobalSegmentList()
            mediaFormat.languageValue = format.getLanguage()
            mediaFormat.xtagsValue = format.getXtags()
            mediaFormat.audioTrackIdValue = format.getAudioTrackId()
            mediaFormat.targetDurationSecValue = format.getTargetDurationSec()
            mediaFormat.lmtValue = format.getLastModified()
            mediaFormat.qualityLabelValue = format.getQualityLabel()
            mediaFormat.maxDvrDurationSecValue = format.getMaxDvrDurationSec()
            mediaFormat.approxDurationMsValue = Helpers.parseInt(format.getApproxDurationMs())
            mediaFormat.captionNameValue = format.getCaptionName()
            mediaFormat.captionVssIdValue = format.getCaptionVssId()

            return mediaFormat
        }
    }
}
