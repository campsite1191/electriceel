package com.liskovsoft.mediaserviceinterfaces.data

interface MediaFormat : Comparable<MediaFormat> {
    // Common
    fun getFormatType(): Int
    fun getUrl(): String?
    fun getMimeType(): String?
    fun getITag(): String
    fun isDrc(): Boolean

    /**
     * Voice boost variant (speech enhanced, music/ambience lowered). YouTube serves it as a separate copy of the same itag.
     */
    fun isVb(): Boolean

    // DASH
    fun getClen(): String?
    fun getBitrate(): String
    fun getProjectionType(): String?
    fun getXtags(): String?
    fun getAudioTrackId(): String?
    fun getWidth(): Int
    fun getHeight(): Int
    fun getIndex(): String?
    fun getInit(): String?
    fun getFps(): String
    fun getLmt(): String?
    fun getQualityLabel(): String?
    fun getFormat(): String?
    fun isOtf(): Boolean
    fun getOtfInitUrl(): String?
    fun getOtfTemplateUrl(): String?
    fun getLanguage(): String?

    // DASH LIVE
    fun getTargetDurationSec(): Int
    fun getMaxDvrDurationSec(): Int
    fun getApproxDurationMs(): Int

    /**
     * A live stream's captions come as formats of their own, segmented like the audio and video. The name of the caption track
     * such a format carries (as a video's subtitles name it, auto-generated ones ending with the translate marker), or null
     */
    fun getCaptionName(): String?

    /**
     * The id of the caption track a live caption format carries (see getCaptionName), or null
     */
    fun getCaptionVssId(): String?

    // Other/Regular
    fun getQuality(): String?
    fun getSignature(): String?
    fun getAudioSamplingRate(): String?
    fun getSourceUrl(): String?
    fun getSegmentUrlList(): List<String>?
    fun getGlobalSegmentList(): List<String>?

    companion object {
        const val FORMAT_TYPE_DASH = 0
        const val FORMAT_TYPE_REGULAR = 1
        const val FORMAT_TYPE_SABR = 2
    }
}
