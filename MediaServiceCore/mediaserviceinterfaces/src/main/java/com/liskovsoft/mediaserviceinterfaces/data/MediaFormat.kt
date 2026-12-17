package com.liskovsoft.mediaserviceinterfaces.data

@JvmSuppressWildcards
interface MediaFormat : Comparable<MediaFormat?> {
    // Common
    val formatType: Int
    val url: String?
    val mimeType: String?
    val iTag: String
    val isDrc: Boolean

    /**
     * Voice boost variant (speech enhanced, music/ambience lowered). YouTube serves it as a separate copy of the same itag.
     */
    val isVb: Boolean

    // DASH
    val clen: String?
    val bitrate: String?
    val projectionType: String?
    val xtags: String?
    val audioTrackId: String?
    val width: Int
    val height: Int
    val index: String?
    val init: String?
    val fps: String?
    val lmt: String?
    val qualityLabel: String?
    val format: String?
    val isOtf: Boolean
    val otfInitUrl: String?
    val otfTemplateUrl: String?
    val language: String?

    // DASH LIVE
    val targetDurationSec: Int
    val maxDvrDurationSec: Int
    val approxDurationMs: Int

    /**
     * A live stream's captions come as formats of their own, segmented like the audio and video. The name of the caption track
     * such a format carries (as a video's subtitles name it, auto-generated ones ending with the translate marker), or null
     */
    val captionName: String?

    /**
     * The id of the caption track a live caption format carries (see getCaptionName), or null
     */
    val captionVssId: String?

    // Other/Regular
    val quality: String?
    val signature: String?
    val audioSamplingRate: String?
    val sourceUrl: String?
    val segmentUrlList: List<String>?
    val globalSegmentList: List<String>?

    companion object {
        const val FORMAT_TYPE_DASH = 0
        const val FORMAT_TYPE_REGULAR = 1
        const val FORMAT_TYPE_SABR = 2
    }
}
