package com.campsite1191.cove.media.youtubeapi.innertube.impl

import com.campsite1191.cove.media.googlecommon.common.helpers.YouTubeHelper
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaFormat
import com.campsite1191.cove.media.youtubeapi.formatbuilders.utils.ITagUtils
import com.campsite1191.cove.media.youtubeapi.innertube.models.StreamingFormat
import com.campsite1191.cove.media.youtubeapi.innertube.utils.getIndexRange
import com.campsite1191.cove.media.youtubeapi.innertube.utils.getInitRange
import com.campsite1191.cove.media.youtubeapi.innertube.utils.hasRange
import com.campsite1191.cove.media.youtubeapi.innertube.utils.isBroken
import com.campsite1191.cove.media.youtubeapi.innertube.utils.isOtf
import com.campsite1191.cove.media.youtubeapi.videoinfo.models.CaptionTrack
import com.campsite1191.cove.media.youtubeapi.videoinfo.models.VideoUrlHolder
import com.campsite1191.cove.util.helpers.Helpers

internal data class MediaFormatImpl(private val streamingFormat: StreamingFormat) : MediaFormat {
    val urlHolder by lazy { VideoUrlHolder(streamingFormat.url, streamingFormat.cipher, streamingFormat.signatureCipher) }
    private val _formatType by lazy {
        if (streamingFormat.hasRange() && streamingFormat.isBroken()) MediaFormat.FORMAT_TYPE_SABR
        else if (streamingFormat.hasRange()) MediaFormat.FORMAT_TYPE_DASH
        else MediaFormat.FORMAT_TYPE_REGULAR
    }
    private val _mimeType by lazy { streamingFormat.mimeType }
    private val _iTag by lazy { streamingFormat.itag?.takeIf { it != 0 }?.toString() ?: "" }
    private val _isDrc by lazy { streamingFormat.isDrc ?: false }
    private val _isVb by lazy { streamingFormat.isVb ?: false }
    private val _clen by lazy { streamingFormat.contentLength }
    private val _bitrate by lazy { streamingFormat.bitrate?.takeIf { it != 0 }?.toString() ?: "" }
    private val _projectionType by lazy { streamingFormat.projectionType }
    private val _xtags by lazy { streamingFormat.xtags }
    private val _audioTrackId by lazy { streamingFormat.audioTrack?.id }
    private val _isDefaultAudio by lazy { streamingFormat.audioTrack?.audioIsDefault ?: false }
    private val _isAutoDubbed by lazy { streamingFormat.audioTrack?.isAutoDubbed ?: false }
    private val _width by lazy { streamingFormat.width ?: -1 }
    private val _height by lazy { streamingFormat.height ?: -1 }
    private val _initRange by lazy { streamingFormat.getInitRange() }
    private val _indexRange by lazy { streamingFormat.getIndexRange() }
    private val _fps by lazy { streamingFormat.fps?.takeIf { it != 0 }?.toString() ?: "" }
    private val _lmt by lazy { streamingFormat.lastModified }
    private val _qualityLabel by lazy { streamingFormat.qualityLabel }
    private val _format by lazy { streamingFormat.type }
    private val _isOtf by lazy { streamingFormat.isOtf() }
    private val _targetDurationSec by lazy { streamingFormat.targetDurationSec ?: -1 }
    private val _maxDvrDurationSec by lazy { streamingFormat.maxDvrDurationSec ?: -1 }
    private val _approxDurationMs by lazy { streamingFormat.approxDurationMs?.toInt() ?: -1 }
    private val _captionName by lazy { CaptionTrack.toName(streamingFormat.captionTrack?.displayName, streamingFormat.captionTrack?.kind) }
    private var _sourceUrl: String? = null
    private var _segmentUrlList: List<String>? = null
    private var _globalSegmentList: List<String>? = null

    override val formatType: Int get() = _formatType

    override val url: String? get() = urlHolder.getUrl()

    override val mimeType: String? get() = _mimeType

    override val iTag: String get() = _iTag

    override val isDrc: Boolean get() = _isDrc
    override val isVb: Boolean get() = _isVb

    override val clen: String? get() = _clen

    override val bitrate: String get() = _bitrate

    override val projectionType: String? get() = _projectionType

    override val xtags: String? get() = _xtags

    override val audioTrackId: String? get() = _audioTrackId

    override val width: Int get() = _width

    override val height: Int get() = _height

    override val index: String? get() = _indexRange

    override val init: String? get() = _initRange

    override val fps: String get() = _fps

    override val lmt: String? get() = _lmt

    override val qualityLabel: String? get() = _qualityLabel

    override val format: String? get() = _format

    override val isOtf: Boolean get() = _isOtf

    override val otfInitUrl: String? get() = urlHolder.getOtfInitUrl()

    override val otfTemplateUrl: String? get() = urlHolder.getOtfTemplateUrl()

    override val language: String? get() = urlHolder.getLanguage() ?: YouTubeHelper.getSabrLanguage(_audioTrackId, _isAutoDubbed, _isDefaultAudio)

    override val targetDurationSec: Int get() = _targetDurationSec

    override val maxDvrDurationSec: Int get() = _maxDvrDurationSec

    override val approxDurationMs: Int get() = _approxDurationMs

    override val captionName: String? get() = _captionName

    override val captionVssId: String? get() = streamingFormat.captionTrack?.vssId

    override val quality: String? get() = null

    override val signature: String? get() = null

    override val audioSamplingRate: String? get() = null

    override val sourceUrl: String? get() = _sourceUrl

    fun setSourceUrl(sourceUrl: String) {
        _sourceUrl = sourceUrl
    }

    override val segmentUrlList: List<String>? get() = _segmentUrlList

    fun setSegmentUrlList(segmentUrlList: List<String>) {
        _segmentUrlList = segmentUrlList
    }

    override val globalSegmentList: List<String>? get() = _globalSegmentList

    fun setGlobalSegmentList(globalSegmentList: List<String>) {
        _globalSegmentList = globalSegmentList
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

    fun isBroken(): Boolean {
        return listOf(streamingFormat.url, streamingFormat.cipher, streamingFormat.signatureCipher).all { it == null }
    }
}
