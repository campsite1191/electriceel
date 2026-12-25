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

    fun updateUrl(url: String?) {
        urlValue = url
    }

    override val mimeType: String? get() = mimeTypeValue

    fun updateMimeType(mimeType: String?) {
        mimeTypeValue = mimeType
    }

    override val iTag: String get() = iTagValue ?: ""

    fun updateITag(itag: String?) {
        iTagValue = itag
    }

    override val isDrc: Boolean get() = isDrcValue

    override val isVb: Boolean get() = isVbValue

    override val clen: String? get() = clenValue

    fun updateClen(clen: String?) {
        clenValue = clen
    }

    override val bitrate: String get() = bitrateValue ?: ""

    fun updateBitrate(bitrate: String?) {
        bitrateValue = bitrate
    }

    override val projectionType: String? get() = projectionTypeValue

    override val xtags: String? get() = xtagsValue

    override val audioTrackId: String? get() = audioTrackIdValue

    override val width: Int get() = widthValue

    fun updateWidth(width: Int) {
        widthValue = width
    }

    override val height: Int get() = heightValue

    fun updateHeight(height: Int) {
        heightValue = height
    }

    override val index: String? get() = indexValue

    fun updateIndex(index: String?) {
        indexValue = index
    }

    override val init: String? get() = initValue

    fun updateInit(init: String?) {
        initValue = init
    }

    override val fps: String get() = fpsValue ?: ""

    fun updateFps(fps: String?) {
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

    fun updateAudioSamplingRate(audioSamplingRate: String?) {
        // Not used: the audio sampling rate comes from the itag (see ITagUtils.getAudioRateByTag)
    }

    override val audioSamplingRate: String? get() = null

    fun updateSourceUrl(sourceUrl: String?) {
        sourceUrlValue = sourceUrl
    }

    override val sourceUrl: String? get() = sourceUrlValue

    override val segmentUrlList: List<String>? get() = segmentUrlListValue

    fun updateSegmentUrlList(urls: List<String>?) {
        segmentUrlListValue = urls
    }

    override val globalSegmentList: List<String>? get() = globalSegmentListValue

    fun updateGlobalSegmentList(segments: List<String>?) {
        globalSegmentListValue = segments
    }

    override val language: String? get() = languageValue

    override val targetDurationSec: Int get() = targetDurationSecValue

    override val maxDvrDurationSec: Int get() = maxDvrDurationSecValue

    override val approxDurationMs: Int get() = approxDurationMsValue

    override val captionName: String? get() = captionNameValue

    override val captionVssId: String? get() = captionVssIdValue

    val indexRangeProp: String? get() = indexRangeValue

    fun updateIndexRange(indexRange: String?) {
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

    val audioQualityProp: String? get() = audioQualityValue

    override val formatType: Int get() = formatTypeValue

    companion object {
        fun from(format: AdaptiveVideoFormat): MediaFormat {
            val mediaFormat = createBaseFormat(format)

            mediaFormat.formatTypeValue = if (format.isBroken()) MediaFormat.FORMAT_TYPE_SABR else MediaFormat.FORMAT_TYPE_DASH

            mediaFormat.indexValue = format.indexProp

            val indexRange = format.indexRangeProp

            if (indexRange != null) {
                mediaFormat.indexRangeValue = indexRange.toString()
            }

            mediaFormat.initValue = format.init

            return mediaFormat
        }

        fun from(format: RegularVideoFormat): MediaFormat {
            val mediaFormat = createBaseFormat(format)

            mediaFormat.formatTypeValue = MediaFormat.FORMAT_TYPE_REGULAR

            mediaFormat.audioQualityValue = format.audioQualityProp

            return mediaFormat
        }

        private fun createBaseFormat(format: VideoFormat): YouTubeMediaFormat {
            val mediaFormat = YouTubeMediaFormat()

            mediaFormat.urlValue = format.urlProp
            mediaFormat.mimeTypeValue = format.mimeTypeValue
            val iTag = if (format.iTagValue == 0) "" else format.iTagValue.toString()
            mediaFormat.iTagValue = iTag
            mediaFormat.isDrcValue = format.isDrc()
            mediaFormat.isVbValue = format.isVb()
            mediaFormat.clenValue = format.contentLengthValue
            val bitrate = if (format.bitrateValue == 0) "" else format.bitrateValue.toString()
            mediaFormat.bitrateValue = bitrate
            mediaFormat.widthValue = format.widthProp
            mediaFormat.heightValue = format.heightProp
            val fps = if (format.fpsValue == 0) "" else format.fpsValue.toString()
            mediaFormat.fpsValue = fps
            mediaFormat.formatValue = format.formatValue
            mediaFormat.isOtfValue = format.isOTF()
            mediaFormat.otfInitUrlValue = format.otfInitUrl
            mediaFormat.otfTemplateUrlValue = format.otfTemplateUrl
            mediaFormat.sourceUrlValue = format.sourceURL
            mediaFormat.segmentUrlListValue = format.segmentUrlList
            mediaFormat.globalSegmentListValue = format.globalSegmentList
            mediaFormat.languageValue = format.language
            mediaFormat.xtagsValue = format.xtagsValue
            mediaFormat.audioTrackIdValue = format.audioTrackIdValue
            mediaFormat.targetDurationSecValue = format.targetDurationSecValue
            mediaFormat.lmtValue = format.lastModifiedValue
            mediaFormat.qualityLabelValue = format.qualityLabelValue
            mediaFormat.maxDvrDurationSecValue = format.maxDvrDurationSecValue
            mediaFormat.approxDurationMsValue = Helpers.parseInt(format.approxDurationMsValue)
            mediaFormat.captionNameValue = format.captionNameValue
            mediaFormat.captionVssIdValue = format.captionVssIdValue

            return mediaFormat
        }
    }
}
