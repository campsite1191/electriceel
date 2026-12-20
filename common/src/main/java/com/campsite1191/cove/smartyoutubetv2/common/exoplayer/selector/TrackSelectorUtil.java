package com.campsite1191.cove.smartyoutubetv2.common.exoplayer.selector;

import android.content.Context;
import android.hardware.display.DisplayManager;
import android.media.MediaCodecInfo.CodecProfileLevel;
import android.os.Build;
import android.text.TextUtils;
import android.util.Pair;
import android.view.Display;

import androidx.annotation.Nullable;
import androidx.annotation.VisibleForTesting;

import androidx.media3.common.C;
import androidx.media3.common.Format;
import androidx.media3.common.Player;
import androidx.media3.common.util.CodecSpecificDataUtil;
import androidx.media3.exoplayer.mediacodec.MediaCodecInfo;
import androidx.media3.exoplayer.mediacodec.MediaCodecSelector;
import androidx.media3.exoplayer.mediacodec.MediaCodecUtil;
import androidx.media3.exoplayer.mediacodec.MediaCodecUtil.DecoderQueryException;
import com.campsite1191.cove.smartyoutubetv2.sabr.manifest.VideoColorInfo;
import com.campsite1191.cove.smartyoutubetv2.sabr.parser.models.SabrFormatMetadata;
import androidx.media3.common.MimeTypes;
import com.campsite1191.cove.sharedutils.helpers.Helpers;
import com.campsite1191.cove.smartyoutubetv2.common.exoplayer.selector.track.SubtitleTrack;

import java.util.HashMap;
import java.util.List;
import java.util.Locale;

public class TrackSelectorUtil {
    private static final String CODEC_PREFIX_AV1 = "av01";
    private static final String CODEC_PREFIX_AVC = "avc";
    private static final String CODEC_PREFIX_VP9 = "vp9";
    private static final String CODEC_PREFIX_VP09 = "vp09";
    private static final String CODEC_PREFIX_MP4A = "mp4a";
    private static final String CODEC_PREFIX_VORBIS = "vorbis";
    private static final String CODEC_SHORT_AV1 = "av1";
    private static final String CODEC_PREFIX_HEVC_1 = "hvc1";
    private static final String CODEC_PREFIX_HEVC_2 = "hev1";
    private static final String CODEC_SHORT_HEVC = "hevc";
    private static final String CODEC_SHORT_DV = "dv";
    // Video codec kinds for the policy ranking (see VideoTrack#compareByPolicy)
    public static final int VIDEO_CODEC_AV1 = 0;
    public static final int VIDEO_CODEC_VP9 = 1;
    public static final int VIDEO_CODEC_HEVC = 2;
    public static final int VIDEO_CODEC_AVC = 3;
    public static final int VIDEO_CODEC_OTHER = 4;
    // The profiles YouTube's HDR formats are in (see isHdrFormat), with the HDR flags or without, as CodecProfileLevel has them:
    // VP9Profile2, VP9Profile2HDR, VP9Profile2HDR10Plus and AV1ProfileMain10, AV1ProfileMain10HDR10, AV1ProfileMain10HDR10Plus
    // (the numbers: the constants are Android 7's and 10's)
    private static final int[] VP9_HDR_PROFILES = {0x4, 0x1000, 0x4000};
    private static final int[] AV1_HDR_PROFILES = {0x2, 0x1000, 0x2000};
    // HEVCProfileMain10, HEVCProfileMain10HDR10, HEVCProfileMain10HDR10Plus
    private static final int[] HEVC_HDR_PROFILES = {0x2, 0x1000, 0x2000};
    // HEVCProfileMain, HEVCProfileMain10, HEVCProfileMain10HDR10, HEVCProfileMain10HDR10Plus
    private static final int[] HEVC_PROFILES = {0x1, 0x2, 0x1000, 0x2000};
    private static Boolean sIsVP9HdrDecodable;
    private static Boolean sIsAV1HdrDecodable;
    private static Boolean sIsHevcHdrDecodable;
    private static final String SEPARATOR = ", ";
    private static final HashMap<Integer, Integer> mResolutionMap = new HashMap<>();
    // A word, not the diamond emoji: its color can't be changed, and it may not render on TV boxes
    public static final String HIGH_BITRATE_MARK = "Premium";
    /**
     * AI-upscaled video (see #isSr): the server upscaled a lower resolution
     */
    public static final String SR_MARK = "AI";
    private static String sVoiceBoostMark = "";

    // Try to amplify resolution of aspect ratios that differ from 16:9
    static {
        mResolutionMap.put(256, 144);
        mResolutionMap.put(426, 240);
        mResolutionMap.put(640, 360);
        mResolutionMap.put(854, 480);
        mResolutionMap.put(1280, 720);
        mResolutionMap.put(1920, 1080);
        mResolutionMap.put(2048, 1440); // Tom Zanetti - Didn't Know
        mResolutionMap.put(2560, 1440);
        mResolutionMap.put(3120, 2160); // Мастерская Синдиката - Мы собрали суперкар КУВАЛДОЙ!
        mResolutionMap.put(3840, 2160);
        mResolutionMap.put(7680, 4320);
    }

    /**
     * Builds a track name for display.
     *
     * @param format {@link Format} of the track.
     * @return a generated name specific to the track.
     */
    public static CharSequence buildTrackNameShort(Format format) {
        String trackName;
        if (MimeTypes.isVideo(format.sampleMimeType)) {
            trackName = joinWithSeparator(buildResolutionShortString(format), buildFPSString(format), buildBitrateString(format),
                    extractCodec(format), buildHDRString(format), buildHighBitrateMark(format), buildSrMark(format));
        } else if (MimeTypes.isAudio(format.sampleMimeType)) {
            trackName = joinWithSeparator(buildLanguageString(format), buildAudioPropertyString(format), buildBitrateString(format),
                    extractCodec(format), buildChannels(format), buildDrcMark(format), buildVbMark(format));
        } else if (MimeTypes.isText(format.sampleMimeType)) {
            trackName = buildSubtitleName(format);
        } else {
            trackName = joinWithSeparator(buildLanguageString(format), buildBitrateString(format), extractCodec(format));
        }
        return trackName.length() == 0 ? "unknown" : trackName;
    }

    /**
     * Name of an audio format of the settings, e.g. "0.16Mbps, opus, DRC". Like the name of a track, without its language.
     */
    public static CharSequence buildAudioFormatName(Format format) {
        String name = joinWithSeparator(buildBitrateString(format), extractCodec(format), buildChannels(format),
                buildDrcMark(format), buildVbMark(format));
        return name.length() == 0 ? "unknown" : name;
    }

    /**
     * Add high bitrate (Premium) mark
     */
    public static String buildHighBitrateMark(Format format) {
        // Unicode chars: https://symbl.cc/en/search/?q=mark
        return isHighBitrateFormat(format) ? HIGH_BITRATE_MARK : "";
    }

    public static boolean isHighBitrateFormat(final Format format) {
        if (format == null) {
            return false;
        }

        // Native Premium itags over DASH/SABR, and the qualityLabel a SABR format keeps as
        // its label ("1080p Premium")
        return isHighBitrateITag(format.id)
                || (format.label != null && format.label.contains("Premium"));
    }

    /**
     * Premium (enhanced bitrate) itags: 356 VP9, 712/721 AV1
     */
    public static boolean isHighBitrateITag(final String itag) {
        return Helpers.equalsAny(getITag(itag), "356", "712", "721");
    }

    public static boolean isHlsFormat(Format format) {
        return format != null && format.containerMimeType == null && format.height >= 1080;
    }

    public static String buildHDRString(Format format) {
        if (format == null) {
            return "";
        }

        return isHdrFormat(format) ? "HDR" : "";
    }

    private static String buildFPSString(Format format) {
        return format.frameRate == Format.NO_VALUE ? "" : Helpers.formatFloat(format.frameRate) + "fps";
    }

    /**
     * Build short resolution: e.g. 720p, 1080p etc<br/>
     * Try to amplify resolution of aspect ratios that differ from 16:9
     */
    private static String buildResolutionShortString(Format format) {
        return getResolutionLabel(format);
    }

    private static String buildAudioPropertyString(Format format) {
        return format.channelCount == Format.NO_VALUE || format.sampleRate == Format.NO_VALUE ? "" :
                format.channelCount + "ch, " + format.sampleRate + "Hz";
    }

    /**
     * A subtitle track's name as YouTube gives it, e.g. "German (Germany)", "Russian (auto-generated)": its label (see
     * YouTubeDashManifestFactory, SabrManifestBuilder), as its language is kept in lower case (see Util#normalizeLanguageCode). The language
     * when it has none. Capitalized.
     */
    private static String buildSubtitleName(Format format) {
        String name = !TextUtils.isEmpty(format.label) ? SubtitleTrack.trimIfAuto(format.label) : buildLanguageString(format);

        return name.isEmpty() ? name : name.substring(0, 1).toUpperCase(Locale.getDefault()) + name.substring(1);
    }

    private static String buildLanguageString(Format format) {
        return TextUtils.isEmpty(format.language) || "und".equals(format.language) ? "" : SubtitleTrack.trimIfAuto(format.language);
    }

    public static String buildBitrateString(Format format) {
        double bitrateMB = Helpers.round(format.bitrate / 1_000_000f, 2);
        return format.bitrate == Format.NO_VALUE || bitrateMB == 0 ? "" : String.format("%sMbps", Helpers.formatFloat(bitrateMB));
    }

    private static String joinWithSeparator(String... items) {
        StringBuilder result = new StringBuilder();

        for (String item : items) {
            if (item == null || item.isEmpty()) {
                continue;
            }

            if (result.length() > 0) {
                result.append(SEPARATOR);
            }

            result.append(item);
        }

        return result.toString();
    }

    /**
     * Add html color tag
     */
    private static String color(String input, String color) {
        return String.format("<font color=\"%s\">%s</font>", color, input);
    }

    public static boolean isHdrFormat(Format format) {
        if (format == null) {
            return false;
        }

        return isHdrFormat(format.id, format.codecs);
    }

    public static boolean isHdrFormat(String id, String codecs) {
        return VideoColorInfo.isHdrFormat(id, codecs);
    }

    public static boolean isDolbyVision(final Format format) {
        return format != null && VideoColorInfo.isDolbyVision(format.codecs, format.sampleMimeType);
    }

    private static boolean isDvCodec(final String codecs) {
        if (codecs == null) {
            return false;
        }

        final var codec = codecs.toLowerCase();

        return codec.startsWith("dvh1") || codec.startsWith("dvhe") || codec.startsWith("dvav");
    }

    /**
     * The HDR tier of the policy ranking (see VideoTrack#compareByPolicy): Dolby Vision over HDR (PQ/HLG) over SDR.
     * Formats carry no HDR10 vs HDR10+ distinction here (both are PQ), so DV is the only sub-tier above HDR.
     */
    public static int getHdrTier(final Format format) {
        if (format == null) {
            return 0;
        }

        if (isDolbyVision(format)) {
            return 3;
        }

        if (isHdrFormat(format)) {
            return 2;
        }

        if (format.colorInfo != null && (format.colorInfo.colorTransfer == C.COLOR_TRANSFER_ST2084
                || format.colorInfo.colorTransfer == C.COLOR_TRANSFER_HLG)) {
            return 2;
        }

        return 0;
    }

    /**
     * The video codec kind for the policy ranking (see VideoTrack#compareByPolicy). Dolby Vision rides on an HEVC
     * base layer (or AV1, for dvav), so it kinds as its base codec.
     */
    public static int getVideoCodecKind(final Format format) {
        if (format == null || format.codecs == null) {
            return VIDEO_CODEC_OTHER;
        }

        final var codec = format.codecs.toLowerCase();

        if (codec.contains(CODEC_PREFIX_AV1) || codec.startsWith("dvav")) {
            return VIDEO_CODEC_AV1;
        }

        if (codec.contains(CODEC_PREFIX_VP9) || codec.contains(CODEC_PREFIX_VP09)) {
            return VIDEO_CODEC_VP9;
        }

        if (codec.contains(CODEC_PREFIX_HEVC_1) || codec.contains(CODEC_PREFIX_HEVC_2)
                || codec.startsWith("dvh1") || codec.startsWith("dvhe")) {
            return VIDEO_CODEC_HEVC;
        }

        if (codec.contains(CODEC_PREFIX_AVC)) {
            return VIDEO_CODEC_AVC;
        }

        return VIDEO_CODEC_OTHER;
    }

    /**
     * The policy ranking's codec groups: AV1/VP9 over HEVC over AVC over anything else.
     */
    public static int getVideoCodecGroupRank(final Format format) {
        switch (getVideoCodecKind(format)) {
            case VIDEO_CODEC_AV1:
            case VIDEO_CODEC_VP9:
                return 2;
            case VIDEO_CODEC_HEVC:
                return 1;
            case VIDEO_CODEC_AVC:
                return 0;
            default:
                return -1;
        }
    }

    public static boolean isAtmosJoc(final Format format) {
        return format != null && (MimeTypes.AUDIO_E_AC3_JOC.equals(format.sampleMimeType)
                || (format.codecs != null && format.codecs.toLowerCase().contains("joc")));
    }

    /**
     * The language code of a track label without its suffix (e.g. "en" of "en (dubbed-auto)"), "" when unknown.
     */
    public static String languageBase(final String language) {
        if (language == null) {
            return "";
        }

        final var end = language.indexOf(' ');

        return end >= 0 ? language.substring(0, end) : language;
    }

    /**
     * The audio policy's channel tier: Atmos/JOC over 8 channels over 6 over stereo (unknown counts as stereo).
     */
    public static int getAudioChannelTier(final Format format) {
        if (format == null) {
            return 0;
        }

        if (isAtmosJoc(format)) {
            return 3;
        }

        final int channels = format.channelCount;

        if (channels >= 8) {
            return 2;
        }

        return channels > 2 ? 1 : 0;
    }

    /**
     * Exact-bitrate tie-break for audio: EC3 over AC3 over Opus over MP4A.
     */
    public static int getAudioCodecTieRank(final Format format) {
        if (format == null || format.codecs == null) {
            return 0;
        }

        final var codec = format.codecs.toLowerCase();

        if (codec.contains("ec-3") || codec.contains("eac3") || codec.contains("ec3")) {
            return 4;
        }

        if (codec.contains("ac-3") || codec.contains("ac3")) {
            return 3;
        }

        if (codec.contains("opus")) {
            return 2;
        }

        return codec.contains("mp4a") ? 1 : 0;
    }

    /**
     * Compression efficiency, for the policy ranking's exact-bitrate ties only: AV1 over HEVC over VP9 over AVC.
     */
    public static int getVideoCodecEfficiencyRank(final Format format) {
        switch (getVideoCodecKind(format)) {
            case VIDEO_CODEC_AV1:
                return 4;
            case VIDEO_CODEC_HEVC:
                return 3;
            case VIDEO_CODEC_VP9:
                return 2;
            case VIDEO_CODEC_AVC:
                return 1;
            default:
                return 0;
        }
    }

    public static String extractCodec(Format format) {
        if (format.codecs == null) {
            return "";
        }

        return codecNameShort(format.codecs);
    }

    public static String extractBitrate(Format format, int places) {
        double bitrateMB = Helpers.round(format.bitrate / 1_000_000f, places);
        return format.bitrate == Format.NO_VALUE || bitrateMB == 0 ? "" : Helpers.formatFloat(bitrateMB);
    }

    public static String codecNameShort(final String codecNameFull) {
        if (codecNameFull == null) {
            return null;
        }

        final var codec = codecNameFull.toLowerCase();

        if (isDvCodec(codec)) {
            return CODEC_SHORT_DV;
        }

        String[] codecNames = {CODEC_PREFIX_AV1, CODEC_PREFIX_AVC, CODEC_PREFIX_VP9, CODEC_PREFIX_VP09, CODEC_PREFIX_HEVC_1, CODEC_PREFIX_HEVC_2, CODEC_PREFIX_MP4A, CODEC_PREFIX_VORBIS};

        for (String codecName : codecNames) {
            if (codec.contains(codecName)) {
                return fixShortCodecName(codecName);
            }
        }

        return codec;
    }

    private static String fixShortCodecName(String shortCodecName) {
        if (shortCodecName == null) {
            return null;
        }

        switch (shortCodecName) {
            case CODEC_PREFIX_AV1:
                return CODEC_SHORT_AV1;
            case CODEC_PREFIX_VP09:
                return CODEC_PREFIX_VP9;
            case CODEC_PREFIX_HEVC_1:
            case CODEC_PREFIX_HEVC_2:
                return CODEC_SHORT_HEVC;
        }

        return shortCodecName;
    }

    public static String buildChannels(Format format) {
        return is51Audio(format) ? "5.1" : "";
    }

    public static String buildDrcMark(Format format) {
        return isDrc(format) ? "DRC" : "";
    }

    public static boolean isDrc(Format format) {
        SabrFormatMetadata metadata = format != null ? SabrFormatMetadata.from(format) : null;

        return format != null && (Helpers.endsWithAny(format.id, "drc") || (metadata != null && metadata.isDrc));
    }

    /**
     * The voice boost mark is a word, not an acronym, so it comes from the string resources.
     */
    public static void setVoiceBoostMark(String mark) {
        sVoiceBoostMark = mark != null ? mark : "";
    }

    public static String buildVbMark(Format format) {
        return isVb(format) ? sVoiceBoostMark : "";
    }

    /**
     * Voice boost audio variant: speech enhanced, music and ambience lowered.<br/>
     * The parsers set it on the format's SABR metadata (see SabrFormatMetadata). A manifest built by the MPD builder marks it with "-vb" in the id.
     */
    public static boolean isVb(Format format) {
        SabrFormatMetadata metadata = format != null ? SabrFormatMetadata.from(format) : null;

        return format != null && ((metadata != null && metadata.isVb) || (format.id != null && format.id.contains("-vb")));
    }

    /**
     * AI-upscaled video (super resolution): the server's upscale of a lower resolution (see SabrFormatMetadata#isSr).
     */
    public static boolean isSr(final Format format) {
        SabrFormatMetadata metadata = format != null ? SabrFormatMetadata.from(format) : null;

        return metadata != null && metadata.isSr;
    }

    public static String buildSrMark(final Format format) {
        return isSr(format) ? SR_MARK : "";
    }

    /**
     * Voice boost is opt-in. It's only wanted when the origin is voice boost too.
     */
    public static boolean isUnwantedVb(Format origin, Format format) {
        return isVb(format) && !isVb(origin);
    }

    /**
     * Copies of the same itag: original, DRC or voice boost.<br/>
     * SABR copies share the id. The MPD builder adds "-vb" and "-drc" to it.
     */
    public static boolean isSameITag(Format format1, Format format2) {
        if (format1 == null || format2 == null) {
            return false;
        }

        return Helpers.equals(getITag(format1.id), getITag(format2.id));
    }

    private static String getITag(String id) {
        if (id == null) {
            return null;
        }

        String result = id.endsWith("-drc") ? id.substring(0, id.length() - "-drc".length()) : id;

        return result.endsWith("-vb") ? result.substring(0, result.length() - "-vb".length()) : result;
    }

    /**
     * Same audio variant: original, DRC or voice boost.
     */
    public static boolean isSameVariant(Format format1, Format format2) {
        if (format1 == null || format2 == null) {
            return false;
        }

        return isDrc(format1) == isDrc(format2) && isVb(format1) == isVb(format2);
    }

    public static boolean is51Audio(Format format) {
        if (format == null) {
            return false;
        }

        return format.bitrate > 300000;
    }

    public static boolean is48KAudio(Format format) {
        if (format == null) {
            return false;
        }

        return format.sampleRate >= 48000;
    }

    public static boolean isVideo(Format format) {
        return MimeTypes.isVideo(format.sampleMimeType);
    }

    public static boolean isAudio(Format format) {
        return MimeTypes.isAudio(format.sampleMimeType);
    }

    public static String stateToString(int playbackState) {
        return playbackState == Player.STATE_BUFFERING ? "STATE_BUFFERING" :
                playbackState == Player.STATE_READY ? "STATE_READY" :
                playbackState == Player.STATE_IDLE ? "STATE_IDLE" :
                "STATE_ENDED";
    }

    /**
     * Check widescreen: 16:9, 16:8, 16:7 etc<br/>
     */
    public static boolean isWideScreenOld(Format format) {
        if (format == null) {
            return false;
        }

        return format.width / (float) format.height >= 1.77;
    }

    /**
     * MOD: Mimic official behavior (handle low res shorts etc)
     */
    public static boolean isWideScreen(Format format) {
        if (format == null) {
            return false;
        }

        return format.width / (float) format.height > 1;
    }

    public static boolean is4to3Screen(Format format) {
        if (format == null) {
            return false;
        }

        float ratio = format.width / (float) format.height;
        float targetRatio = 4 / (float) 3;

        return Math.abs(ratio - targetRatio) < 0.2;
    }

    public static String getResolutionLabel(Format format) {
        Pair<String, String> labels = getResolutionPrefixAndHeight(format);

        if (labels == null) {
            return null;
        }

        String prefix = labels.first != null ? "(" + labels.first + ") " : "";

        return prefix + labels.second + "p";
    }

    public static String getShortResolutionLabel(Format format) {
        Pair<String, String> labels = getResolutionPrefixAndHeight(format);

        if (labels == null) {
            return null;
        }

        return labels.first != null ? labels.first : labels.second;
    }

    private static int getOriginHeight(int height) {
        int originHeight = height;

        // Non-regular examples
        // Мастерская Синдиката - Мы собрали суперкар КУВАЛДОЙ! - 2560x1182
        // [AMATORY] ALL STARS: LIVE IN MOSCOW 2021 - 2560x1088
        // Dream Theater - Night Terror (Official Video) - 2560x1066

        if (height < 160) { // 256x144
            originHeight = 144;
        } else if (height < 260) { // 426x240
            originHeight = 240;
        } else if (height < 380) { // 640x360
            originHeight = 360;
        } else if (height < 500) { // 854x480
            originHeight = 480;
        } else if (height < 750) { // 1280x720
            originHeight = 720;
        } else if (height < 1085) { // 1920x1080
            originHeight = 1080;
        } else if (height < 1500) { // 2560x1440
            originHeight = 1440;
        } else if (height < 2200) { // 3840x2160
            originHeight = 2160;
        } else if (height < 4400) { // 7680x4320
            originHeight = 4320;
        }

        return originHeight;
    }

    private static int getHeightByWidth(int width) {
        int originHeight = -1;

        if (width < 280) { // 256x144
            originHeight = 144;
        } else if (width < 440) { // 426x240
            originHeight = 240;
        } else if (width < 650) { // 640x360
            originHeight = 360;
        } else if (width < 870) { // 854x480
            originHeight = 480;
        } else if (width < 1300) { // 1280x720
            originHeight = 720;
        } else if (width < 2000) { // 1920x1080
            originHeight = 1080;
        } else if (width < 2600) { // 2560x1440
            originHeight = 1440;
        } else if (width < 3900) { // 3840x2160
            originHeight = 2160;
        } else if (width < 7700) { // 7680x4320
            originHeight = 4320;
        }

        return originHeight;
    }

    /**
     * A decoder of the video's type plays its size, and none declares its frame rate there: e.g. a VP9 decoder that declares 2160p30
     * and not 2160p60 (J7VJY9TH, a HiSilicon Hi3798MV200: 4K60 dropped 215 frames and stalled 11.4 s, then 1080p60 played clean).
     * Not when no decoder declares the size: the height checks cover that, and some TVs declare their screen's only (see
     * DeviceHelpers#isVP9ResolutionSupported). The decoders' list is ExoPlayer's, read once (see MediaCodecUtil#getDecoderInfos).
     * Dolby Vision's plays on its HEVC base layer's decoders, checked too: most devices list no video/dolby-vision decoder of their
     * own (see #hasNoDecoder).
     */
    public static boolean isFrameRateBeyondDecoder(@Nullable Format format) {
        if (format == null || !MimeTypes.isVideo(format.sampleMimeType) || format.width <= 0 || format.height <= 0
                || format.frameRate <= 0) {
            return false;
        }

        try {
            final List<MediaCodecInfo> decoders = MediaCodecUtil.getDecoderInfos(format.sampleMimeType, false, false);
            final List<MediaCodecInfo> baseLayerDecoders = MimeTypes.VIDEO_DOLBY_VISION.equals(format.sampleMimeType)
                    ? MediaCodecUtil.getDecoderInfos(MimeTypes.VIDEO_H265, false, false)
                    : null;

            if (hasSizeAndRate(format, decoders) || hasSizeAndRate(format, baseLayerDecoders)) {
                return false;
            }

            return hasSize(format, decoders) || hasSize(format, baseLayerDecoders);
        } catch (DecoderQueryException e) {
            return false;
        }
    }

    private static boolean hasSizeAndRate(final Format format, @Nullable final List<MediaCodecInfo> decoders) {
        if (decoders == null) {
            return false;
        }

        for (final var decoder : decoders) {
            if (decoder.isVideoSizeAndRateSupported(format.width, format.height, format.frameRate)) {
                return true;
            }
        }

        return false;
    }

    private static boolean hasSize(final Format format, @Nullable final List<MediaCodecInfo> decoders) {
        if (decoders == null) {
            return false;
        }

        for (final var decoder : decoders) {
            if (decoder.isVideoSizeAndRateSupported(format.width, format.height, Format.NO_VALUE)) {
                return true;
            }
        }

        return false;
    }

    /**
     * The device has no decoder at all for the video's type, e.g. AV1 on a box that has none: the player fails it at decoder init
     * ("Decoder init failed: [-49999]", no decoder). HYWXH932 #1-#3 and S8QDF2PJ #1-#3: an AV1 720p30 preset on a Proeletronic box
     * (Allwinner, no video/av01), chosen over the VP9 and AVC of its size, failed 9 times till the user picked another by hand.
     * No setting makes it play, so it's left out even with every format unlocked (see PlayerTweaksData#isAllFormatsUnlocked). Not
     * Dolby Vision's, which plays on HEVC and AVC decoders. A list that can't be read, or lists no AVC decoder either (it says
     * nothing, e.g. a test's): shown, as before.
     */
    public static boolean hasNoDecoder(@Nullable Format format) {
        if (format == null || !MimeTypes.isVideo(format.sampleMimeType) || MimeTypes.VIDEO_DOLBY_VISION.equals(format.sampleMimeType)) {
            return false;
        }

        return hasNoDecoder(getDecoderInfos(format.sampleMimeType), getDecoderInfos(MimeTypes.VIDEO_H264));
    }

    @VisibleForTesting
    static boolean hasNoDecoder(@Nullable List<MediaCodecInfo> decoders, @Nullable List<MediaCodecInfo> avcDecoders) {
        return decoders != null && decoders.isEmpty() && avcDecoders != null && !avcDecoders.isEmpty();
    }

    /**
     * A hardware VP9 decoder takes profile 2, the one of YouTube's HDR in VP9 (itags 330-337, see isHdrFormat). A Shield's take
     * profile 0 only (shield2, a darcy on Android 11: OMX.Nvidia.vp9.decode and its .secure list 1/512, profile 0 at level 5.1),
     * and the player gave them the HDR anyway, as ExoPlayer 2.10 can't read a VP9 or AV1 profile (see
     * MediaCodecUtil#getCodecProfileAndLevel): it failed, "Unexpected playback error null" (yuliskov/SmartTube#5751). The software
     * decoders don't count, as for the sizes (see DeviceHelpers#isVP9ResolutionSupported): the Shield's lists profile 2, at
     * 2048x2048 at most, in 8-bit colours.
     */
    public static boolean isVP9HdrDecodable() {
        if (sIsVP9HdrDecodable == null) {
            sIsVP9HdrDecodable = isVP9HdrDecodable(getDecoderInfos(MimeTypes.VIDEO_VP9));
        }

        return sIsVP9HdrDecodable;
    }

    @VisibleForTesting
    static boolean isVP9HdrDecodable(@Nullable List<MediaCodecInfo> decoders) {
        return hasHardwareDecoder(decoders, VP9_HDR_PROFILES);
    }

    /**
     * A hardware AV1 decoder takes Main 10, the profile of YouTube's HDR in AV1 (itags 694-701), as for VP9 (see
     * isVP9HdrDecodable)
     */
    public static boolean isAV1HdrDecodable() {
        if (sIsAV1HdrDecodable == null) {
            sIsAV1HdrDecodable = isAV1HdrDecodable(getDecoderInfos(MimeTypes.VIDEO_AV1));
        }

        return sIsAV1HdrDecodable;
    }

    @VisibleForTesting
    static boolean isAV1HdrDecodable(@Nullable List<MediaCodecInfo> decoders) {
        return hasHardwareDecoder(decoders, AV1_HDR_PROFILES);
    }

    /**
     * A hardware HEVC decoder takes Main10, the profile of YouTube's HDR in HEVC (see isVP9HdrDecodable)
     */
    public static boolean isHevcHdrDecodable() {
        if (sIsHevcHdrDecodable == null) {
            sIsHevcHdrDecodable = isHevcHdrDecodable(getDecoderInfos(MimeTypes.VIDEO_H265));
        }

        return sIsHevcHdrDecodable;
    }

    @VisibleForTesting
    static boolean isHevcHdrDecodable(@Nullable List<MediaCodecInfo> decoders) {
        return hasHardwareDecoder(decoders, HEVC_HDR_PROFILES);
    }

    /**
     * A hardware HEVC decoder at all (Main or Main10): what a Dolby Vision format plays through (see hasNoDecoder)
     */
    public static boolean isHevcDecodable() {
        return hasHardwareDecoder(getDecoderInfos(MimeTypes.VIDEO_H265), HEVC_PROFILES);
    }

    /**
     * ExoPlayer's list, read once (see MediaCodecUtil#getDecoderInfos), null when it can't be read
     */
    @Nullable
    private static List<MediaCodecInfo> getDecoderInfos(String mimeType) {
        try {
            return MediaCodecUtil.getDecoderInfos(mimeType, false, false);
        } catch (DecoderQueryException e) {
            return null;
        }
    }

    /**
     * A hardware decoder lists one of the profiles, or lists none at all: it says nothing, so it's given the benefit of the doubt,
     * as ExoPlayer gives it for a codec it can't read (see MediaCodecInfo#isFormatSupported). The decoders that can't be read: the
     * formats are shown, as before. Hardware acceleration is MediaCodecInfo's own flag (see MediaCodecUtil's Android 29+ handling),
     * not a name-prefix guess.
     */
    private static boolean hasHardwareDecoder(@Nullable List<MediaCodecInfo> decoders, int[] profiles) {
        if (decoders == null) {
            return true;
        }

        for (MediaCodecInfo decoder : decoders) {
            if (decoder.hardwareAccelerated && hasHardwareProfile(decoder, profiles)) {
                return true;
            }
        }

        return false;
    }

    private static boolean hasHardwareProfile(MediaCodecInfo decoder, int[] profiles) {
        CodecProfileLevel[] profileLevels = decoder.getProfileLevels();

        if (profileLevels.length == 0) {
            return true;
        }

        for (CodecProfileLevel profileLevel : profileLevels) {
            for (int profile : profiles) {
                if (profileLevel.profile == profile) {
                    return true;
                }
            }
        }

        return false;
    }

    /**
     * Whether a hardware decoder supports the format, using Media3's decoder list (alternative MIME decoders included, e.g. Dolby
     * Vision's base layers) and MediaCodecInfo#isFormatSupported: it parses the codec string's profile and level (AV1, VP9, HEVC,
     * Dolby Vision) and checks the size and frame rate against the decoder's capabilities. A decoder that lists no profile levels is
     * given the benefit of the doubt when it supports the size and frame rate, as above. Decoder lists that can't be read keep the
     * format (true).
     */
    public static boolean isFormatSupportedByHardwareDecoder(@Nullable Context context, @Nullable Format format) {
        if (format == null) {
            return true;
        }

        if (format.sampleMimeType == null) {
            return false;
        }

        List<MediaCodecInfo> decoders = getFormatDecoderInfos(format);

        if (decoders == null) {
            return true;
        }

        return isFormatSupportedByHardwareDecoder(context, format, decoders);
    }

    @VisibleForTesting
    static boolean isFormatSupportedByHardwareDecoder(@Nullable Context context, Format format,
                                                     @Nullable List<MediaCodecInfo> decoders) {
        if (decoders == null) {
            return true;
        }

        for (MediaCodecInfo decoder : decoders) {
            if (!decoder.hardwareAccelerated) {
                continue;
            }

            if (decoder.isFormatSupported(context, format)
                    || (decoder.getProfileLevels().length == 0 && supportsSizeAndRate(decoder, format))) {
                return true;
            }
        }

        return false;
    }

    /**
     * Whether a hardware decoder plays the format in HDR: its codec's HDR profile (see the arrays above), or, for the codecs whose
     * strings Media3 parses, MediaCodecInfo#isFormatSupported (with the size and frame rate supported by the same decoder). The
     * size/frame-rate limits themselves stay in isFrameRateBeyondDecoder (and the VP9/AV1 hardware check), so TV boxes whose
     * firmware misreports their video capabilities keep the behavior they had. Dolby Vision is gated separately (see
     * Utils#isHdrUndecodable). A format that isn't HDR is always decodable here.
     */
    public static boolean isHdrFormatDecodable(@Nullable Context context, @Nullable Format format) {
        if (format == null) {
            return true;
        }

        if (!isHdrFormat(format) && getHdrTier(format) == 0) {
            return true;
        }

        return isHdrFormatDecodable(context, format, getFormatDecoderInfos(format));
    }

    @VisibleForTesting
    static boolean isHdrFormatDecodable(@Nullable Context context, Format format,
                                        @Nullable List<MediaCodecInfo> decoders) {
        if (decoders == null) {
            return true;
        }

        int[] profiles = getHdrProfiles(format);

        if (profiles == null) {
            return true;
        }

        boolean isProfileKnown = isProfileKnown(format);

        for (MediaCodecInfo decoder : decoders) {
            if (!decoder.hardwareAccelerated) {
                continue;
            }

            if (hasHardwareProfile(decoder, profiles)
                    || (isProfileKnown && supportsSizeAndRate(decoder, format)
                        && decoder.isFormatSupported(context, format))) {
                return true;
            }
        }

        return false;
    }

    private static boolean supportsSizeAndRate(MediaCodecInfo decoder, Format format) {
        if (format.width <= 0 || format.height <= 0) {
            return true;
        }

        return decoder.isVideoSizeAndRateSupported(format.width, format.height, format.frameRate);
    }

    /**
     * Whether Media3 parses a profile and level from the format's codec string that it can compare with the decoder's profiles.
     * E.g. YouTube's VP9 HDR codec string is "vp9.2", which it can't parse, so the VP9 HDR profiles above decide.
     */
    private static boolean isProfileKnown(Format format) {
        CodecSpecificDataUtil.MediaCodecProfileAndLevel profileLevel =
                CodecSpecificDataUtil.getMediaCodecProfileAndLevel(format);

        return profileLevel != null && profileLevel.isSupportableByMediaCodec();
    }

    @Nullable
    private static int[] getHdrProfiles(Format format) {
        switch (getVideoCodecKind(format)) {
            case VIDEO_CODEC_VP9:
                return VP9_HDR_PROFILES;
            case VIDEO_CODEC_AV1:
                return AV1_HDR_PROFILES;
            case VIDEO_CODEC_HEVC:
                return HEVC_HDR_PROFILES;
            default:
                return null;
        }
    }

    /**
     * Media3's decoder list for the format, including the alternative MIME decoders of formats such as Dolby Vision's base layers
     * (see MediaCodecUtil#getDecoderInfosSoftMatch). Null when it can't be read: the format is kept, as before.
     */
    @Nullable
    private static List<MediaCodecInfo> getFormatDecoderInfos(@Nullable Format format) {
        if (format == null || format.sampleMimeType == null) {
            return null;
        }

        try {
            return MediaCodecUtil.getDecoderInfosSoftMatch(MediaCodecSelector.DEFAULT, format, false, false);
        } catch (DecoderQueryException e) {
            return null;
        }
    }

    /**
     * Whether the display the player renders to supports Dolby Vision (see MediaCodecVideoRenderer#supportsFormat and
     * Display#getHdrCapabilities). Unknown (no context, no display, older than Android 8) keeps the format: true.
     */
    public static boolean isDolbyVisionDisplaySupported(@Nullable Context context) {
        if (context == null || Build.VERSION.SDK_INT < 26) {
            return true;
        }

        DisplayManager displayManager = (DisplayManager) context.getSystemService(Context.DISPLAY_SERVICE);
        Display display = displayManager != null ? displayManager.getDisplay(Display.DEFAULT_DISPLAY) : null;

        if (display == null) {
            return true;
        }

        if (!display.isHdr()) {
            return false;
        }

        Display.HdrCapabilities hdrCapabilities = display.getHdrCapabilities();

        if (hdrCapabilities == null) {
            return false;
        }

        for (int hdrType : hdrCapabilities.getSupportedHdrTypes()) {
            if (hdrType == Display.HdrCapabilities.HDR_TYPE_DOLBY_VISION) {
                return true;
            }
        }

        return false;
    }

    /**
     * Get the height in terms like it's understandable by the codec.
     */
    public static int getRealHeight(Format format) {
        if (format == null) {
            return -1;
        }

        int height = format.height;
        int width = format.width;

        if (width == Format.NO_VALUE || height == Format.NO_VALUE) {
            return -1;
        }

        // Make resolution calculation of the vertical videos more closer to the official app.
        //boolean isUltraWide = (float) width/height >= 2.1; // maybe 2.3???
        //int originHeight = isUltraWide ? getHeightByWidth(width) : getOriginHeight(Math.min(height, width));
        boolean isUltraWide = (float) width/height >= 2; // maybe 2.1
        int originHeight = isUltraWide ? getHeightByWidth(width) : getOriginHeight(height);

        return originHeight;
    }

    /**
     * The size's quality as YouTube names it, whatever its shape: 720 for 1280x720, 720x1280 (a Short), 960x720 (4:3) and 1280x536
     * (ultrawide). The higher of what its short side and its long side say. -1 when not known.
     */
    public static int getQualityHeight(int width, int height) {
        if (width <= 0 || height <= 0) {
            return -1;
        }

        return Math.max(getOriginHeight(Math.min(width, height)), getHeightByWidth(Math.max(width, height)));
    }

    private static String getResolutionPrefix(int originHeight) {
        String prefix = null;

        if (originHeight == 1440) {
            prefix = "2K";
        } else if (originHeight == 2160) {
            prefix = "4K";
        } else if (originHeight == 4320) {
            prefix = "8K";
        }

        return prefix;
    }

    private static Pair<String, String> getResolutionPrefixAndHeight(Format format) {
        int originHeight = getRealHeight(format);

        if (originHeight == -1) {
            return null;
        }

        String prefix = getResolutionPrefix(originHeight);

        return new Pair<>(prefix, String.valueOf(originHeight));
    }
}
