package com.campsite1191.cove.smartyoutubetv2.common.exoplayer.selector

import android.content.Context
import android.hardware.display.DisplayManager
import android.media.MediaCodecInfo.CodecProfileLevel
import android.os.Build
import android.text.TextUtils
import android.util.Pair as AndroidPair
import android.view.Display
import androidx.annotation.VisibleForTesting
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import androidx.media3.common.Player
import androidx.media3.common.util.CodecSpecificDataUtil
import androidx.media3.exoplayer.mediacodec.MediaCodecInfo
import androidx.media3.exoplayer.mediacodec.MediaCodecSelector
import androidx.media3.exoplayer.mediacodec.MediaCodecUtil
import androidx.media3.exoplayer.mediacodec.MediaCodecUtil.DecoderQueryException
import com.campsite1191.cove.sharedutils.helpers.Helpers
import com.campsite1191.cove.smartyoutubetv2.common.exoplayer.selector.track.SubtitleTrack
import com.campsite1191.cove.smartyoutubetv2.sabr.manifest.VideoColorInfo
import com.campsite1191.cove.smartyoutubetv2.sabr.parser.models.SabrFormatMetadata
import java.util.Locale
import kotlin.math.abs

object TrackSelectorUtil {
    private const val CODEC_PREFIX_AV1 = "av01"
    private const val CODEC_PREFIX_AVC = "avc"
    private const val CODEC_PREFIX_VP9 = "vp9"
    private const val CODEC_PREFIX_VP09 = "vp09"
    private const val CODEC_PREFIX_MP4A = "mp4a"
    private const val CODEC_PREFIX_VORBIS = "vorbis"
    private const val CODEC_SHORT_AV1 = "av1"
    private const val CODEC_PREFIX_HEVC_1 = "hvc1"
    private const val CODEC_PREFIX_HEVC_2 = "hev1"
    private const val CODEC_SHORT_HEVC = "hevc"
    private const val CODEC_SHORT_DV = "dv"

    // Video codec kinds for the policy ranking (see VideoTrack#compareByPolicy)
    const val VIDEO_CODEC_AV1 = 0
    const val VIDEO_CODEC_VP9 = 1
    const val VIDEO_CODEC_HEVC = 2
    const val VIDEO_CODEC_AVC = 3
    const val VIDEO_CODEC_OTHER = 4

    // The profiles YouTube's HDR formats are in (see isHdrFormat), with the HDR flags or without, as CodecProfileLevel has them:
    // VP9Profile2, VP9Profile2HDR, VP9Profile2HDR10Plus and AV1ProfileMain10, AV1ProfileMain10HDR10, AV1ProfileMain10HDR10Plus
    // (the numbers: the constants are Android 7's and 10's)
    private val VP9_HDR_PROFILES = intArrayOf(0x4, 0x1000, 0x4000)
    private val AV1_HDR_PROFILES = intArrayOf(0x2, 0x1000, 0x2000)
    // HEVCProfileMain10, HEVCProfileMain10HDR10, HEVCProfileMain10HDR10Plus
    private val HEVC_HDR_PROFILES = intArrayOf(0x2, 0x1000, 0x2000)
    // HEVCProfileMain, HEVCProfileMain10, HEVCProfileMain10HDR10, HEVCProfileMain10HDR10Plus
    private val HEVC_PROFILES = intArrayOf(0x1, 0x2, 0x1000, 0x2000)
    private var isVP9HdrDecodableCache: Boolean? = null
    private var isAV1HdrDecodableCache: Boolean? = null
    private var isHevcHdrDecodableCache: Boolean? = null
    private const val SEPARATOR = ", "

    // A word, not the diamond emoji: its color can't be changed, and it may not render on TV boxes
    const val HIGH_BITRATE_MARK = "Premium"

    /**
     * AI-upscaled video (see #isSr): the server upscaled a lower resolution
     */
    const val SR_MARK = "AI"
    private var voiceBoostMark = ""

    /**
     * Builds a track name for display.
     *
     * @param format [Format] of the track.
     * @return a generated name specific to the track.
     */
    @JvmStatic
    fun buildTrackNameShort(format: Format): CharSequence {
        val trackName: String = if (MimeTypes.isVideo(format.sampleMimeType)) {
            joinWithSeparator(
                buildResolutionShortString(format), buildFPSString(format), buildBitrateString(format),
                extractCodec(format), buildHDRString(format), buildHighBitrateMark(format), buildSrMark(format)
            )
        } else if (MimeTypes.isAudio(format.sampleMimeType)) {
            joinWithSeparator(
                buildLanguageString(format), buildAudioPropertyString(format), buildBitrateString(format),
                extractCodec(format), buildChannels(format), buildDrcMark(format), buildVbMark(format)
            )
        } else if (MimeTypes.isText(format.sampleMimeType)) {
            buildSubtitleName(format)
        } else {
            joinWithSeparator(buildLanguageString(format), buildBitrateString(format), extractCodec(format))
        }
        return if (trackName.isEmpty()) "unknown" else trackName
    }

    /**
     * Name of an audio format of the settings, e.g. "0.16Mbps, opus, DRC". Like the name of a track, without its language.
     */
    @JvmStatic
    fun buildAudioFormatName(format: Format): CharSequence {
        val name = joinWithSeparator(
            buildBitrateString(format), extractCodec(format), buildChannels(format),
            buildDrcMark(format), buildVbMark(format)
        )
        return if (name.isEmpty()) "unknown" else name
    }

    /**
     * Add high bitrate (Premium) mark
     */
    @JvmStatic
    fun buildHighBitrateMark(format: Format?): String = if (isHighBitrateFormat(format)) HIGH_BITRATE_MARK else ""

    @JvmStatic
    fun isHighBitrateFormat(format: Format?): Boolean {
        if (format == null) {
            return false
        }

        // Native Premium itags over DASH/SABR, and the qualityLabel a SABR format keeps as
        // its label ("1080p Premium")
        val label = format.label

        return isHighBitrateITag(format.id) ||
            (label != null && label.contains("Premium"))
    }

    /**
     * Premium (enhanced bitrate) itags: 356 VP9, 712/721 AV1
     */
    @JvmStatic
    fun isHighBitrateITag(itag: String?): Boolean = Helpers.equalsAny(getITag(itag), "356", "712", "721")

    @JvmStatic
    fun isHlsFormat(format: Format?): Boolean =
        format != null && format.containerMimeType == null && format.height >= 1080

    @JvmStatic
    fun buildHDRString(format: Format?): String {
        if (format == null) {
            return ""
        }

        return if (isHdrFormat(format)) "HDR" else ""
    }

    private fun buildFPSString(format: Format): String =
        if (format.frameRate == Format.NO_VALUE.toFloat()) "" else Helpers.formatFloat(format.frameRate.toDouble()) + "fps"

    /**
     * Build short resolution: e.g. 720p, 1080p etc<br></br>
     * Try to amplify resolution of aspect ratios that differ from 16:9
     */
    private fun buildResolutionShortString(format: Format): String = getResolutionLabel(format) ?: ""

    private fun buildAudioPropertyString(format: Format): String =
        if (format.channelCount == Format.NO_VALUE || format.sampleRate == Format.NO_VALUE) {
            ""
        } else {
            format.channelCount.toString() + "ch, " + format.sampleRate + "Hz"
        }

    /**
     * A subtitle track's name as YouTube gives it, e.g. "German (Germany)", "Russian (auto-generated)": its label (see
     * YouTubeDashManifestFactory, SabrManifestBuilder), as its language is kept in lower case (see Util#normalizeLanguageCode). The language
     * when it has none. Capitalized.
     */
    private fun buildSubtitleName(format: Format): String {
        val label = format.label
        val name =
            if (!TextUtils.isEmpty(label)) SubtitleTrack.trimIfAuto(label) ?: "" else buildLanguageString(format)

        return if (name.isEmpty()) {
            name
        } else {
            name.substring(0, 1).uppercase(Locale.getDefault()) + name.substring(1)
        }
    }

    private fun buildLanguageString(format: Format): String =
        if (TextUtils.isEmpty(format.language) || "und" == format.language) {
            ""
        } else {
            SubtitleTrack.trimIfAuto(format.language) ?: ""
        }

    @JvmStatic
    fun buildBitrateString(format: Format): String {
        val bitrateMB = Helpers.round((format.bitrate / 1_000_000f).toDouble(), 2)
        return if (format.bitrate == Format.NO_VALUE || bitrateMB == 0.0) {
            ""
        } else {
            String.format("%sMbps", Helpers.formatFloat(bitrateMB))
        }
    }

    private fun joinWithSeparator(vararg items: String?): String {
        val result = StringBuilder()

        for (item in items) {
            if (item.isNullOrEmpty()) {
                continue
            }

            if (result.isNotEmpty()) {
                result.append(SEPARATOR)
            }

            result.append(item)
        }

        return result.toString()
    }

    @JvmStatic
    fun isHdrFormat(format: Format?): Boolean {
        if (format == null) {
            return false
        }

        return isHdrFormat(format.id, format.codecs)
    }

    @JvmStatic
    fun isHdrFormat(id: String?, codecs: String?): Boolean = VideoColorInfo.isHdrFormat(id, codecs)

    @JvmStatic
    fun isDolbyVision(format: Format?): Boolean =
        format != null && VideoColorInfo.isDolbyVision(format.codecs, format.sampleMimeType)

    private fun isDvCodec(codecs: String?): Boolean {
        val codec = codecs?.lowercase() ?: return false

        return codec.startsWith("dvh1") || codec.startsWith("dvhe") || codec.startsWith("dvav")
    }

    /**
     * The HDR tier of the policy ranking (see VideoTrack#compareByPolicy): Dolby Vision over HDR (PQ/HLG) over SDR.
     * Formats carry no HDR10 vs HDR10+ distinction here (both are PQ), so DV is the only sub-tier above HDR.
     */
    @JvmStatic
    fun getHdrTier(format: Format?): Int {
        if (format == null) {
            return 0
        }

        if (isDolbyVision(format)) {
            return 3
        }

        if (isHdrFormat(format)) {
            return 2
        }

        val colorInfo = format.colorInfo
        if (colorInfo != null &&
            (colorInfo.colorTransfer == C.COLOR_TRANSFER_ST2084 || colorInfo.colorTransfer == C.COLOR_TRANSFER_HLG)
        ) {
            return 2
        }

        return 0
    }

    /**
     * The video codec kind for the policy ranking (see VideoTrack#compareByPolicy). Dolby Vision rides on an HEVC
     * base layer (or AV1, for dvav), so it kinds as its base codec.
     */
    @JvmStatic
    fun getVideoCodecKind(format: Format?): Int {
        val codec = format?.codecs?.lowercase() ?: return VIDEO_CODEC_OTHER

        if (codec.contains(CODEC_PREFIX_AV1) || codec.startsWith("dvav")) {
            return VIDEO_CODEC_AV1
        }

        if (codec.contains(CODEC_PREFIX_VP9) || codec.contains(CODEC_PREFIX_VP09)) {
            return VIDEO_CODEC_VP9
        }

        if (codec.contains(CODEC_PREFIX_HEVC_1) || codec.contains(CODEC_PREFIX_HEVC_2) ||
            codec.startsWith("dvh1") || codec.startsWith("dvhe")
        ) {
            return VIDEO_CODEC_HEVC
        }

        if (codec.contains(CODEC_PREFIX_AVC)) {
            return VIDEO_CODEC_AVC
        }

        return VIDEO_CODEC_OTHER
    }

    /**
     * The policy ranking's codec groups: AV1/VP9 over HEVC over AVC over anything else.
     */
    @JvmStatic
    fun getVideoCodecGroupRank(format: Format?): Int = when (getVideoCodecKind(format)) {
        VIDEO_CODEC_AV1, VIDEO_CODEC_VP9 -> 2
        VIDEO_CODEC_HEVC -> 1
        VIDEO_CODEC_AVC -> 0
        else -> -1
    }

    @JvmStatic
    fun isAtmosJoc(format: Format?): Boolean {
        val codecs = format?.codecs

        return format != null && (MimeTypes.AUDIO_E_AC3_JOC == format.sampleMimeType ||
            (codecs != null && codecs.lowercase().contains("joc")))
    }

    /**
     * The language code of a track label without its suffix (e.g. "en" of "en (dubbed-auto)"), "" when unknown.
     */
    @JvmStatic
    fun languageBase(language: String?): String {
        if (language == null) {
            return ""
        }

        val end = language.indexOf(' ')

        return if (end >= 0) language.substring(0, end) else language
    }

    /**
     * The audio policy's channel tier: Atmos/JOC over 8 channels over 6 over stereo (unknown counts as stereo).
     */
    @JvmStatic
    fun getAudioChannelTier(format: Format?): Int {
        if (format == null) {
            return 0
        }

        if (isAtmosJoc(format)) {
            return 3
        }

        val channels = format.channelCount

        if (channels >= 8) {
            return 2
        }

        return if (channels > 2) 1 else 0
    }

    /**
     * Exact-bitrate tie-break for audio: EC3 over AC3 over Opus over MP4A.
     */
    @JvmStatic
    fun getAudioCodecTieRank(format: Format?): Int {
        val codec = format?.codecs?.lowercase() ?: return 0

        if (codec.contains("ec-3") || codec.contains("eac3") || codec.contains("ec3")) {
            return 4
        }

        if (codec.contains("ac-3") || codec.contains("ac3")) {
            return 3
        }

        if (codec.contains("opus")) {
            return 2
        }

        return if (codec.contains("mp4a")) 1 else 0
    }

    /**
     * Compression efficiency, for the policy ranking's exact-bitrate ties only: AV1 over HEVC over VP9 over AVC.
     */
    @JvmStatic
    fun getVideoCodecEfficiencyRank(format: Format?): Int = when (getVideoCodecKind(format)) {
        VIDEO_CODEC_AV1 -> 4
        VIDEO_CODEC_HEVC -> 3
        VIDEO_CODEC_VP9 -> 2
        VIDEO_CODEC_AVC -> 1
        else -> 0
    }

    @JvmStatic
    fun extractCodec(format: Format): String {
        val codecs = format.codecs ?: return ""

        return codecNameShort(codecs) ?: ""
    }

    @JvmStatic
    fun extractBitrate(format: Format, places: Int): String {
        val bitrateMB = Helpers.round((format.bitrate / 1_000_000f).toDouble(), places)
        return if (format.bitrate == Format.NO_VALUE || bitrateMB == 0.0) "" else Helpers.formatFloat(bitrateMB)
    }

    @JvmStatic
    fun codecNameShort(codecNameFull: String?): String? {
        val codec = codecNameFull?.lowercase() ?: return null

        if (isDvCodec(codec)) {
            return CODEC_SHORT_DV
        }

        val codecNames = arrayOf(
            CODEC_PREFIX_AV1, CODEC_PREFIX_AVC, CODEC_PREFIX_VP9, CODEC_PREFIX_VP09, CODEC_PREFIX_HEVC_1,
            CODEC_PREFIX_HEVC_2, CODEC_PREFIX_MP4A, CODEC_PREFIX_VORBIS
        )

        for (codecName in codecNames) {
            if (codec.contains(codecName)) {
                return fixShortCodecName(codecName)
            }
        }

        return codec
    }

    private fun fixShortCodecName(shortCodecName: String?): String? {
        when (shortCodecName) {
            CODEC_PREFIX_AV1 -> return CODEC_SHORT_AV1
            CODEC_PREFIX_VP09 -> return CODEC_PREFIX_VP9
            CODEC_PREFIX_HEVC_1, CODEC_PREFIX_HEVC_2 -> return CODEC_SHORT_HEVC
        }

        return shortCodecName
    }

    @JvmStatic
    fun buildChannels(format: Format): String = if (is51Audio(format)) "5.1" else ""

    @JvmStatic
    fun buildDrcMark(format: Format): String = if (isDrc(format)) "DRC" else ""

    @JvmStatic
    fun isDrc(format: Format?): Boolean {
        val metadata = format?.let { SabrFormatMetadata.from(it) }

        return format != null && (Helpers.endsWithAny(format.id, "drc") || (metadata != null && metadata.isDrc))
    }

    /**
     * The voice boost mark is a word, not an acronym, so it comes from the string resources.
     */
    @JvmStatic
    fun setVoiceBoostMark(mark: String?) {
        voiceBoostMark = mark ?: ""
    }

    @JvmStatic
    fun buildVbMark(format: Format): String = if (isVb(format)) voiceBoostMark else ""

    /**
     * Voice boost audio variant: speech enhanced, music and ambience lowered.<br></br>
     * The parsers set it on the format's SABR metadata (see SabrFormatMetadata). A manifest built by the MPD builder marks it with "-vb" in the id.
     */
    @JvmStatic
    fun isVb(format: Format?): Boolean {
        val metadata = format?.let { SabrFormatMetadata.from(it) }
        val id = format?.id

        return format != null && ((metadata != null && metadata.isVb) || (id != null && id.contains("-vb")))
    }

    /**
     * AI-upscaled video (super resolution): the server's upscale of a lower resolution (see SabrFormatMetadata#isSr).
     */
    @JvmStatic
    fun isSr(format: Format?): Boolean {
        val metadata = format?.let { SabrFormatMetadata.from(it) }

        return metadata != null && metadata.isSr
    }

    @JvmStatic
    fun buildSrMark(format: Format?): String = if (isSr(format)) SR_MARK else ""

    /**
     * Voice boost is opt-in. It's only wanted when the origin is voice boost too.
     */
    @JvmStatic
    fun isUnwantedVb(origin: Format?, format: Format?): Boolean = isVb(format) && !isVb(origin)

    /**
     * Copies of the same itag: original, DRC or voice boost.<br></br>
     * SABR copies share the id. The MPD builder adds "-vb" and "-drc" to it.
     */
    @JvmStatic
    fun isSameITag(format1: Format?, format2: Format?): Boolean {
        if (format1 == null || format2 == null) {
            return false
        }

        return Helpers.equals(getITag(format1.id), getITag(format2.id))
    }

    private fun getITag(id: String?): String? {
        if (id == null) {
            return null
        }

        val result = if (id.endsWith("-drc")) id.substring(0, id.length - "-drc".length) else id

        return if (result.endsWith("-vb")) result.substring(0, result.length - "-vb".length) else result
    }

    /**
     * Same audio variant: original, DRC or voice boost.
     */
    @JvmStatic
    fun isSameVariant(format1: Format?, format2: Format?): Boolean {
        if (format1 == null || format2 == null) {
            return false
        }

        return isDrc(format1) == isDrc(format2) && isVb(format1) == isVb(format2)
    }

    @JvmStatic
    fun is51Audio(format: Format?): Boolean {
        if (format == null) {
            return false
        }

        return format.bitrate > 300000
    }

    @JvmStatic
    fun is48KAudio(format: Format?): Boolean {
        if (format == null) {
            return false
        }

        return format.sampleRate >= 48000
    }

    @JvmStatic
    fun isVideo(format: Format): Boolean = MimeTypes.isVideo(format.sampleMimeType)

    @JvmStatic
    fun isAudio(format: Format): Boolean = MimeTypes.isAudio(format.sampleMimeType)

    @JvmStatic
    fun stateToString(playbackState: Int): String = when (playbackState) {
        Player.STATE_BUFFERING -> "STATE_BUFFERING"
        Player.STATE_READY -> "STATE_READY"
        Player.STATE_IDLE -> "STATE_IDLE"
        else -> "STATE_ENDED"
    }

    /**
     * Check widescreen: 16:9, 16:8, 16:7 etc<br></br>
     */
    @JvmStatic
    fun isWideScreenOld(format: Format?): Boolean {
        if (format == null) {
            return false
        }

        return format.width / format.height.toFloat() >= 1.77f
    }

    /**
     * MOD: Mimic official behavior (handle low res shorts etc)
     */
    @JvmStatic
    fun isWideScreen(format: Format?): Boolean {
        if (format == null) {
            return false
        }

        return format.width / format.height.toFloat() > 1
    }

    @JvmStatic
    fun is4to3Screen(format: Format?): Boolean {
        if (format == null) {
            return false
        }

        val ratio = format.width / format.height.toFloat()
        val targetRatio = 4 / 3f

        return abs(ratio - targetRatio) < 0.2
    }

    @JvmStatic
    fun getResolutionLabel(format: Format?): String? {
        val labels = getResolutionPrefixAndHeight(format) ?: return null

        val prefix = if (labels.first != null) "(${labels.first}) " else ""

        return prefix + labels.second + "p"
    }

    @JvmStatic
    fun getShortResolutionLabel(format: Format?): String? {
        val labels = getResolutionPrefixAndHeight(format) ?: return null

        return labels.first ?: labels.second
    }

    private fun getOriginHeight(height: Int): Int {
        var originHeight = height

        // Non-regular examples
        // Мастерская Синдиката - Мы собрали суперкар КУВАЛДОЙ! - 2560x1182
        // [AMATORY] ALL STARS: LIVE IN MOSCOW 2021 - 2560x1088
        // Dream Theater - Night Terror (Official Video) - 2560x1066

        when {
            height < 160 -> originHeight = 144 // 256x144
            height < 260 -> originHeight = 240 // 426x240
            height < 380 -> originHeight = 360 // 640x360
            height < 500 -> originHeight = 480 // 854x480
            height < 750 -> originHeight = 720 // 1280x720
            height < 1085 -> originHeight = 1080 // 1920x1080
            height < 1500 -> originHeight = 1440 // 2560x1440
            height < 2200 -> originHeight = 2160 // 3840x2160
            height < 4400 -> originHeight = 4320 // 7680x4320
        }

        return originHeight
    }

    private fun getHeightByWidth(width: Int): Int {
        var originHeight = -1

        when {
            width < 280 -> originHeight = 144 // 256x144
            width < 440 -> originHeight = 240 // 426x240
            width < 650 -> originHeight = 360 // 640x360
            width < 870 -> originHeight = 480 // 854x480
            width < 1300 -> originHeight = 720 // 1280x720
            width < 2000 -> originHeight = 1080 // 1920x1080
            width < 2600 -> originHeight = 1440 // 2560x1440
            width < 3900 -> originHeight = 2160 // 3840x2160
            width < 7700 -> originHeight = 4320 // 7680x4320
        }

        return originHeight
    }

    /**
     * A decoder of the video's type plays its size, and none declares its frame rate there: e.g. a VP9 decoder that declares 2160p30
     * and not 2160p60 (J7VJY9TH, a HiSilicon Hi3798MV200: 4K60 dropped 215 frames and stalled 11.4 s, then 1080p60 played clean).
     * Not when no decoder declares the size: the height checks cover that, and some TVs declare their screen's only (see
     * DeviceHelpers#isVP9ResolutionSupported). The decoders' list is ExoPlayer's, read once (see MediaCodecUtil#getDecoderInfos).
     * Dolby Vision's plays on its HEVC base layer's decoders, checked too: most devices list no video/dolby-vision decoder of their
     * own (see #hasNoDecoder).
     */
    @JvmStatic
    fun isFrameRateBeyondDecoder(format: Format?): Boolean {
        val sampleMimeType = format?.sampleMimeType
        if (format == null || !MimeTypes.isVideo(sampleMimeType) || format.width <= 0 || format.height <= 0 ||
            format.frameRate <= 0 || sampleMimeType == null
        ) {
            return false
        }

        try {
            val decoders = MediaCodecUtil.getDecoderInfos(sampleMimeType, false, false)
            val baseLayerDecoders = if (MimeTypes.VIDEO_DOLBY_VISION == sampleMimeType) {
                MediaCodecUtil.getDecoderInfos(MimeTypes.VIDEO_H265, false, false)
            } else {
                null
            }

            if (hasSizeAndRate(format, decoders) || hasSizeAndRate(format, baseLayerDecoders)) {
                return false
            }

            return hasSize(format, decoders) || hasSize(format, baseLayerDecoders)
        } catch (_: DecoderQueryException) {
            return false
        }
    }

    private fun hasSizeAndRate(format: Format, decoders: List<MediaCodecInfo>?): Boolean {
        if (decoders == null) {
            return false
        }

        for (decoder in decoders) {
            if (decoder.isVideoSizeAndRateSupported(format.width, format.height, format.frameRate.toDouble())) {
                return true
            }
        }

        return false
    }

    private fun hasSize(format: Format, decoders: List<MediaCodecInfo>?): Boolean {
        if (decoders == null) {
            return false
        }

        for (decoder in decoders) {
            if (decoder.isVideoSizeAndRateSupported(format.width, format.height, Format.NO_VALUE.toDouble())) {
                return true
            }
        }

        return false
    }

    /**
     * The device has no decoder at all for the video's type, e.g. AV1 on a box that has none: the player fails it at decoder init
     * ("Decoder init failed: [-49999]", no decoder). HYWXH932 #1-#3 and S8QDF2PJ #1-#3: an AV1 720p30 preset on a Proeletronic box
     * (Allwinner, no video/av01), chosen over the VP9 and AVC of its size, failed 9 times till the user picked another by hand.
     * No setting makes it play, so it's left out even with every format unlocked (see PlayerTweaksData#isAllFormatsUnlocked). Not
     * Dolby Vision's, which plays on HEVC and AVC decoders. A list that can't be read, or lists no AVC decoder either (it says
     * nothing, e.g. a test's): shown, as before.
     */
    @JvmStatic
    fun hasNoDecoder(format: Format?): Boolean {
        if (format == null || !MimeTypes.isVideo(format.sampleMimeType) || MimeTypes.VIDEO_DOLBY_VISION == format.sampleMimeType) {
            return false
        }

        return hasNoDecoder(getDecoderInfos(format.sampleMimeType), getDecoderInfos(MimeTypes.VIDEO_H264))
    }

    @VisibleForTesting
    @JvmStatic
    fun hasNoDecoder(decoders: List<MediaCodecInfo>?, avcDecoders: List<MediaCodecInfo>?): Boolean =
        decoders != null && decoders.isEmpty() && avcDecoders != null && !avcDecoders.isEmpty()

    /**
     * A hardware VP9 decoder takes profile 2, the one of YouTube's HDR in VP9 (itags 330-337, see isHdrFormat). A Shield's take
     * profile 0 only (shield2, a darcy on Android 11: OMX.Nvidia.vp9.decode and its .secure list 1/512, profile 0 at level 5.1),
     * and the player gave them the HDR anyway, as ExoPlayer 2.10 can't read a VP9 or AV1 profile (see
     * MediaCodecUtil#getCodecProfileAndLevel): it failed, "Unexpected playback error null" (yuliskov/SmartTube#5751). The software
     * decoders don't count, as for the sizes (see DeviceHelpers#isVP9ResolutionSupported): the Shield's lists profile 2, at
     * 2048x2048 at most, in 8-bit colours.
     */
    @JvmStatic
    fun isVP9HdrDecodable(): Boolean {
        isVP9HdrDecodableCache?.let { return it }

        val decodable = isVP9HdrDecodable(getDecoderInfos(MimeTypes.VIDEO_VP9))
        isVP9HdrDecodableCache = decodable
        return decodable
    }

    @VisibleForTesting
    @JvmStatic
    fun isVP9HdrDecodable(decoders: List<MediaCodecInfo>?): Boolean = hasHardwareDecoder(decoders, VP9_HDR_PROFILES)

    /**
     * A hardware AV1 decoder takes Main 10, the profile of YouTube's HDR in AV1 (itags 694-701), as for VP9 (see
     * isVP9HdrDecodable)
     */
    @JvmStatic
    fun isAV1HdrDecodable(): Boolean {
        isAV1HdrDecodableCache?.let { return it }

        val decodable = isAV1HdrDecodable(getDecoderInfos(MimeTypes.VIDEO_AV1))
        isAV1HdrDecodableCache = decodable
        return decodable
    }

    @VisibleForTesting
    @JvmStatic
    fun isAV1HdrDecodable(decoders: List<MediaCodecInfo>?): Boolean = hasHardwareDecoder(decoders, AV1_HDR_PROFILES)

    /**
     * A hardware HEVC decoder takes Main10, the profile of YouTube's HDR in HEVC (see isVP9HdrDecodable)
     */
    @JvmStatic
    fun isHevcHdrDecodable(): Boolean {
        isHevcHdrDecodableCache?.let { return it }

        val decodable = isHevcHdrDecodable(getDecoderInfos(MimeTypes.VIDEO_H265))
        isHevcHdrDecodableCache = decodable
        return decodable
    }

    @VisibleForTesting
    @JvmStatic
    fun isHevcHdrDecodable(decoders: List<MediaCodecInfo>?): Boolean = hasHardwareDecoder(decoders, HEVC_HDR_PROFILES)

    /**
     * A hardware HEVC decoder at all (Main or Main10): what a Dolby Vision format plays through (see hasNoDecoder)
     */
    @JvmStatic
    fun isHevcDecodable(): Boolean = hasHardwareDecoder(getDecoderInfos(MimeTypes.VIDEO_H265), HEVC_PROFILES)

    /**
     * ExoPlayer's list, read once (see MediaCodecUtil#getDecoderInfos), null when it can't be read
     */
    private fun getDecoderInfos(mimeType: String?): List<MediaCodecInfo>? {
        if (mimeType == null) {
            return null
        }

        return try {
            MediaCodecUtil.getDecoderInfos(mimeType, false, false)
        } catch (_: DecoderQueryException) {
            null
        }
    }

    /**
     * A hardware decoder lists one of the profiles, or lists none at all: it says nothing, so it's given the benefit of the doubt,
     * as ExoPlayer gives it for a codec it can't read (see MediaCodecInfo#isFormatSupported). The decoders that can't be read: the
     * formats are shown, as before. Hardware acceleration is MediaCodecInfo's own flag (see MediaCodecUtil's Android 29+ handling),
     * not a name-prefix guess.
     */
    private fun hasHardwareDecoder(decoders: List<MediaCodecInfo>?, profiles: IntArray): Boolean {
        if (decoders == null) {
            return true
        }

        for (decoder in decoders) {
            if (decoder.hardwareAccelerated && hasHardwareProfile(decoder, profiles)) {
                return true
            }
        }

        return false
    }

    private fun hasHardwareProfile(decoder: MediaCodecInfo, profiles: IntArray): Boolean {
        val profileLevels = decoder.profileLevels

        if (profileLevels.isEmpty()) {
            return true
        }

        for (profileLevel in profileLevels) {
            for (profile in profiles) {
                if (profileLevel.profile == profile) {
                    return true
                }
            }
        }

        return false
    }

    /**
     * Whether a hardware decoder supports the format, using Media3's decoder list (alternative MIME decoders included, e.g. Dolby
     * Vision's base layers) and MediaCodecInfo#isFormatSupported: it parses the codec string's profile and level (AV1, VP9, HEVC,
     * Dolby Vision) and checks the size and frame rate against the decoder's capabilities. A decoder that lists no profile levels is
     * given the benefit of the doubt when it supports the size and frame rate, as above. Decoder lists that can't be read keep the
     * format (true).
     */
    @JvmStatic
    fun isFormatSupportedByHardwareDecoder(context: Context?, format: Format?): Boolean {
        if (format == null) {
            return true
        }

        if (format.sampleMimeType == null) {
            return false
        }

        val decoders = getFormatDecoderInfos(format)

        if (decoders == null) {
            return true
        }

        return isFormatSupportedByHardwareDecoder(context, format, decoders)
    }

    @VisibleForTesting
    @JvmStatic
    fun isFormatSupportedByHardwareDecoder(
        context: Context?,
        format: Format,
        decoders: List<MediaCodecInfo>?
    ): Boolean {
        if (decoders == null) {
            return true
        }

        for (decoder in decoders) {
            if (!decoder.hardwareAccelerated) {
                continue
            }

            if (decoder.isFormatSupported(castNullable(context), format) ||
                (decoder.profileLevels.isEmpty() && supportsSizeAndRate(decoder, format))
            ) {
                return true
            }
        }

        return false
    }

    /**
     * Whether a hardware decoder plays the format in HDR: its codec's HDR profile (see the arrays above), or, for the codecs whose
     * strings Media3 parses, MediaCodecInfo#isFormatSupported (with the size and frame rate supported by the same decoder). The
     * size/frame-rate limits themselves stay in isFrameRateBeyondDecoder (and the VP9/AV1 hardware check), so TV boxes whose
     * firmware misreports their video capabilities keep the behavior they had. Dolby Vision is gated separately (see
     * Utils#isHdrUndecodable). A format that isn't HDR is always decodable here.
     */
    @JvmStatic
    fun isHdrFormatDecodable(context: Context?, format: Format?): Boolean {
        if (format == null) {
            return true
        }

        if (!isHdrFormat(format) && getHdrTier(format) == 0) {
            return true
        }

        return isHdrFormatDecodable(context, format, getFormatDecoderInfos(format))
    }

    @VisibleForTesting
    @JvmStatic
    fun isHdrFormatDecodable(context: Context?, format: Format, decoders: List<MediaCodecInfo>?): Boolean {
        if (decoders == null) {
            return true
        }

        val profiles = getHdrProfiles(format) ?: return true

        val isProfileKnown = isProfileKnown(format)

        for (decoder in decoders) {
            if (!decoder.hardwareAccelerated) {
                continue
            }

            if (hasHardwareProfile(decoder, profiles) ||
                (isProfileKnown && supportsSizeAndRate(decoder, format) && decoder.isFormatSupported(castNullable(context), format))
            ) {
                return true
            }
        }

        return false
    }

    private fun supportsSizeAndRate(decoder: MediaCodecInfo, format: Format): Boolean {
        if (format.width <= 0 || format.height <= 0) {
            return true
        }

        return decoder.isVideoSizeAndRateSupported(format.width, format.height, format.frameRate.toDouble())
    }

    /**
     * Whether Media3 parses a profile and level from the format's codec string that it can compare with the decoder's profiles.
     * E.g. YouTube's VP9 HDR codec string is "vp9.2", which it can't parse, so the VP9 HDR profiles above decide.
     */
    private fun isProfileKnown(format: Format): Boolean {
        val profileLevel = CodecSpecificDataUtil.getMediaCodecProfileAndLevel(format)

        return profileLevel != null && profileLevel.isSupportableByMediaCodec()
    }

    private fun getHdrProfiles(format: Format): IntArray? = when (getVideoCodecKind(format)) {
        VIDEO_CODEC_VP9 -> VP9_HDR_PROFILES
        VIDEO_CODEC_AV1 -> AV1_HDR_PROFILES
        VIDEO_CODEC_HEVC -> HEVC_HDR_PROFILES
        else -> null
    }

    /**
     * Media3's decoder list for the format, including the alternative MIME decoders of formats such as Dolby Vision's base layers
     * (see MediaCodecUtil#getDecoderInfosSoftMatch). Null when it can't be read: the format is kept, as before.
     */
    private fun getFormatDecoderInfos(format: Format?): List<MediaCodecInfo>? {
        val sampleMimeType = format?.sampleMimeType ?: return null

        return try {
            MediaCodecUtil.getDecoderInfosSoftMatch(MediaCodecSelector.DEFAULT, format, false, false)
        } catch (_: DecoderQueryException) {
            null
        }
    }

    /**
     * Whether the display the player renders to supports Dolby Vision (see MediaCodecVideoRenderer#supportsFormat and
     * Display#getHdrCapabilities). Unknown (no context, no display, older than Android 8) keeps the format: true.
     */
    @JvmStatic
    fun isDolbyVisionDisplaySupported(context: Context?): Boolean {
        if (context == null || Build.VERSION.SDK_INT < 26) {
            return true
        }

        val displayManager = context.getSystemService(Context.DISPLAY_SERVICE) as DisplayManager?
        val display = displayManager?.getDisplay(Display.DEFAULT_DISPLAY)

        if (display == null) {
            return true
        }

        if (!display.isHdr) {
            return false
        }

        val hdrCapabilities = display.hdrCapabilities ?: return false

        for (hdrType in hdrCapabilities.supportedHdrTypes) {
            if (hdrType == Display.HdrCapabilities.HDR_TYPE_DOLBY_VISION) {
                return true
            }
        }

        return false
    }

    /**
     * Get the height in terms like it's understandable by the codec.
     */
    @JvmStatic
    fun getRealHeight(format: Format?): Int {
        if (format == null) {
            return -1
        }

        val height = format.height
        val width = format.width

        if (width == Format.NO_VALUE || height == Format.NO_VALUE) {
            return -1
        }

        // Make resolution calculation of the vertical videos more closer to the official app.
        //boolean isUltraWide = (float) width/height >= 2.1; // maybe 2.3???
        //int originHeight = isUltraWide ? getHeightByWidth(width) : getOriginHeight(Math.min(height, width));
        val isUltraWide = width / height.toFloat() >= 2 // maybe 2.1
        return if (isUltraWide) getHeightByWidth(width) else getOriginHeight(height)
    }

    /**
     * The size's quality as YouTube names it, whatever its shape: 720 for 1280x720, 720x1280 (a Short), 960x720 (4:3) and 1280x536
     * (ultrawide). The higher of what its short side and its long side say. -1 when not known.
     */
    @JvmStatic
    fun getQualityHeight(width: Int, height: Int): Int {
        if (width <= 0 || height <= 0) {
            return -1
        }

        return maxOf(getOriginHeight(minOf(width, height)), getHeightByWidth(maxOf(width, height)))
    }

    /**
     * Media3's @NonNullApi marks a parameter non-null that the Java callers pass null to (a null context: the format is then
     * checked without the display). Kotlin's type system has no other way to pass it.
     */
    @Suppress("UNCHECKED_CAST")
    private fun <T> castNullable(value: Any?): T = value as T

    private fun getResolutionPrefix(originHeight: Int): String? = when (originHeight) {
        1440 -> "2K"
        2160 -> "4K"
        4320 -> "8K"
        else -> null
    }

    private fun getResolutionPrefixAndHeight(format: Format?): AndroidPair<String, String>? {
        val originHeight = getRealHeight(format)

        if (originHeight == -1) {
            return null
        }

        val prefix = getResolutionPrefix(originHeight)

        return AndroidPair(prefix, originHeight.toString())
    }
}
