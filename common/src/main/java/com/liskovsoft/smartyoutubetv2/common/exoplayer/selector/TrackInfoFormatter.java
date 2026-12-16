package com.liskovsoft.smartyoutubetv2.common.exoplayer.selector;

import androidx.media3.common.Format;
import com.liskovsoft.sharedutils.helpers.Helpers;

/**
 * The quality line of the modern player: the speed, the video quality and the audio quality.
 */
public class TrackInfoFormatter {
    private String mResolutionStr;
    private String mFpsStr;
    private String mBitrateStr;
    private String mHdrStr;
    private String mSpeedStr;
    private String mChannelsStr;
    private String mHighBitrateStr;
    private String mSrStr;
    private String mAudioCodecStr;
    private String mAudioBitrateStr;
    private boolean mEnableBitrate;
    private String mDrcStr;
    private String mVbStr;

    public void setFormat(Format format) {
        if (TrackSelectorUtil.isVideo(format)) {
            setVideoFormat(format);
        } else if (TrackSelectorUtil.isAudio(format)) {
            setAudioFormat(format);
        }
    }

    public void setVideoFormat(Format format) {
        if (format == null) {
            return;
        }

        mResolutionStr = TrackSelectorUtil.getShortResolutionLabel(format);

        int fpsNum = extractFps(format);
        mFpsStr = fpsNum == 0 ? "" : String.valueOf(fpsNum);

        if (mEnableBitrate) {
            String bitrate = TrackSelectorUtil.extractBitrate(format, 0);
            mBitrateStr = bitrate.isEmpty() ? "" : bitrate.toUpperCase() + "Mb";
        } else {
            mBitrateStr = "";
        }

        mHdrStr = TrackSelectorUtil.buildHDRString(format);

        mHighBitrateStr = TrackSelectorUtil.buildHighBitrateMark(format);
        mSrStr = TrackSelectorUtil.buildSrMark(format);
    }

    public void setAudioFormat(Format format) {
        if (format == null) {
            return;
        }

        mAudioCodecStr = buildAudioCodec(format);
        mAudioBitrateStr = buildAudioBitrate(format);
        mChannelsStr = TrackSelectorUtil.buildChannels(format);

        mDrcStr = TrackSelectorUtil.buildDrcMark(format);
        mVbStr = TrackSelectorUtil.buildVbMark(format);
    }

    public void setSpeed(float speed) {
        mSpeedStr = speed != 1.0f ? Helpers.formatFloat(speed) + "x" : "";
    }

    /**
     * A new video's tracks: no label of the previous one, e.g. its audio when this one has none
     */
    public void resetFormats() {
        mResolutionStr = null;
        mFpsStr = null;
        mBitrateStr = null;
        mHdrStr = null;
        mHighBitrateStr = null;
        mSrStr = null;
        mAudioCodecStr = null;
        mAudioBitrateStr = null;
        mChannelsStr = null;
        mDrcStr = null;
        mVbStr = null;
    }

    /**
     * Speed, video quality and audio quality, e.g. {@code 1.25x · 1080p60 HDR · Opus 128kbps}.
     */
    public String getQualityLabel() {
        return join(" · ", mSpeedStr, buildVideoLabel(), buildAudioLabel());
    }

    private String buildVideoLabel() {
        String resolution = mResolutionStr != null ? mResolutionStr : "";
        String fps = mFpsStr != null ? mFpsStr : "";
        // A height label (1080) takes its "p" before the fps, a prefix one (4K) doesn't: 1080p24, 4K60
        boolean isHeight = !resolution.isEmpty() && resolution.chars().allMatch(Character::isDigit);
        String video = isHeight ? resolution + "p" + fps : resolution + fps;

        return join(" ", video, mHdrStr, mBitrateStr, mHighBitrateStr, mSrStr);
    }

    private String buildAudioLabel() {
        return join(" ", mAudioCodecStr, mAudioBitrateStr, mChannelsStr, mDrcStr, mVbStr);
    }

    private static String buildAudioCodec(Format format) {
        String codec = TrackSelectorUtil.extractCodec(format);

        if (codec == null || codec.isEmpty()) {
            return "";
        }

        switch (codec.toLowerCase()) {
            case "mp4a":
                return "AAC";
            case "opus":
                return "Opus";
            case "ec-3":
            case "eac3":
                return "E-AC3";
            case "ac-3":
                return "AC3";
            case "vorbis":
                return "Vorbis";
            default:
                return codec.toUpperCase();
        }
    }

    private static String buildAudioBitrate(Format format) {
        if (format.bitrate == Format.NO_VALUE || format.bitrate <= 0) {
            return "";
        }

        return Math.round(format.bitrate / 1000f) + "kbps";
    }

    private static String join(String separator, String... items) {
        StringBuilder result = new StringBuilder();

        for (String item : items) {
            if (item == null || item.isEmpty()) {
                continue;
            }

            if (result.length() != 0) {
                result.append(separator);
            }

            result.append(item);
        }

        return result.toString();
    }

    private static int extractFps(Format format) {
        return format.frameRate == Format.NO_VALUE ? 0 : Math.round(format.frameRate);
    }

    public void enableBitrate(boolean enable) {
        mEnableBitrate = enable;
    }
}
