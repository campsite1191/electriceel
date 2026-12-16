package com.liskovsoft.smartyoutubetv2.common.exoplayer.other;

import android.content.Context;
import android.os.Looper;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.common.Format;
import androidx.media3.common.text.Cue;
import androidx.media3.extractor.text.SimpleSubtitleDecoder;
import androidx.media3.extractor.text.Subtitle;
import androidx.media3.extractor.text.SubtitleDecoder;
import androidx.media3.exoplayer.text.SubtitleDecoderFactory;
import androidx.media3.exoplayer.text.TextOutput;
import androidx.media3.extractor.text.SubtitleInputBuffer;
import androidx.media3.extractor.text.SubtitleOutputBuffer;
import com.liskovsoft.smartyoutubetv2.common.utils.Utils;
import androidx.media3.exoplayer.text.TextRenderer;
import androidx.media3.common.MimeTypes;
import com.liskovsoft.sharedutils.helpers.Helpers;
import com.liskovsoft.sharedutils.mylogger.Log;
import com.liskovsoft.sharedutils.rx.RxHelper;
import com.liskovsoft.smartyoutubetv2.common.prefs.SentenceSubtitlesData;
import com.liskovsoft.smartyoutubetv2.common.prefs.common.DataChangeBase.OnDataChange;

import java.util.Arrays;
import java.util.List;

/**
 * Subtitles one sentence at a time, if enabled (see SentenceSubtitlesData, Sentences): the decoders of the player's text renderer
 * and the switch between the sentences and the subtitles as they come.<br/>
 * The sentences are made of a whole subtitle file at once: a video's subtitles come as one, a live stream's in segments, which
 * show as they come.<br/>
 * The setting is switched on the playback thread, between two of the renderer's looks at the subtitle (see
 * TextRenderer#MSG_REFRESH), so its change shows at once.<br/>
 * A second track's file is shown under the first's subtitles the same way, if set (see #setSecond, SecondSubtitles).
 */
public final class SentenceSubtitles implements SubtitleDecoderFactory, OnDataChange {
    private static final String TAG = SentenceSubtitles.class.getSimpleName();
    private final SentenceSubtitlesData mData;
    // Written on the playback thread once there's a player (see #onDataChange), and read there. The decoders read it too, to make
    // the sentences ahead.
    private volatile boolean mIsEnabled;
    // What the playback thread was last told, or is about to be (see #onDataChange)
    private boolean mIsEnabledSent;
    // The subtitle file decoded last: its sentences are made off the playback thread when the setting is turned on
    @Nullable
    private volatile Switch mLastSwitch;
    // The second track's file shown under the first's subtitles, null for none (see #setSecond). Written on the playback thread
    // once there's a player, and read there.
    @Nullable
    private volatile Switch mSecond;
    // What the playback thread was last told, or is about to be (see #setSecond)
    @Nullable
    private Switch mSecondSent;
    @Nullable
    private TextRenderer mRenderer;
    @Nullable
    private ExoPlayer mPlayer;

    public SentenceSubtitles(Context context) {
        mData = SentenceSubtitlesData.instance(context);
        mIsEnabled = mData.isEnabled();
        mIsEnabledSent = mIsEnabled;
        mData.setOnChange(this);
    }

    /**
     * The player's text renderer: once, as the player is built
     */
    public TextRenderer createRenderer(TextOutput output, @Nullable Looper outputLooper) {
        mRenderer = new TextRenderer(output, outputLooper, this);
        // Media3's text renderer only takes its own cue samples unless the legacy decoder flow is enabled: without it, a
        // WebVTT or TTML file's format is refused at enable (see TextRenderer#assertLegacyDecodingEnabledIfRequired)
        mRenderer.experimentalSetLegacyDecodingEnabled(true);
        return mRenderer;
    }

    /**
     * The player the renderer was built for: a change of the setting shows on its video at once
     */
    public void setPlayer(@Nullable ExoPlayer player) {
        mPlayer = player;
    }

    @Override
    public void onDataChange() {
        boolean enabled = mData.isEnabled();

        if (enabled == mIsEnabledSent) {
            return;
        }

        mIsEnabledSent = enabled;

        if (mPlayer == null || mRenderer == null) {
            mIsEnabled = enabled;
            return;
        }

        Switch last = mLastSwitch;
        Switch second = mSecondSent;

        if (enabled && (last != null || second != null)) {
            // Made here first: the playback thread would hold the video up for them (a long video's file has thousands of cues)
            RxHelper.runAsyncUser(() -> {
                if (last != null) {
                    last.prepare();
                }

                if (second != null) {
                    second.prepare();
                }
            }, error -> sendEnabled(), this::sendEnabled);
        } else {
            sendEnabled();
        }
    }

    /**
     * Tells the playback thread the setting as it is now: it may have changed again while the sentences were made
     */
    private void sendEnabled() {
        if (mPlayer == null || mRenderer == null) {
            return;
        }

        boolean enabled = mIsEnabledSent;

        // Told on the main thread (the player's looper): between two of the renderer's looks at the subtitle.
        Utils.post(() -> {
            mIsEnabled = enabled;
            refreshRenderer();
        });
    }

    /**
     * Shows a second track's file under the first's subtitles, at once (see SecondSubtitles): one of the video shown, loaded apart
     * from the player. Null for none. The first's subtitles off show neither.<br/>
     * Called on the main thread.
     */
    public void setSecond(@Nullable Subtitle second) {
        // A sentencer of its own: the translations of a file into two languages have the same times (see Sentencer)
        Switch result = second != null ? new Switch(second, new Sentencer()) : null;
        mSecondSent = result;

        if (result != null && mIsEnabledSent) {
            // Made here first, as the first's are (see #onDataChange)
            RxHelper.runAsyncUser(result::prepare, error -> sendSecond(result), () -> sendSecond(result));
        } else {
            sendSecond(result);
        }
    }

    /**
     * Tells the playback thread the second track's file, unless another was set meanwhile
     */
    private void sendSecond(@Nullable Switch second) {
        if (second != mSecondSent) {
            return;
        }

        if (mPlayer == null || mRenderer == null) {
            mSecond = second;
            return;
        }

        Utils.post(() -> {
            mSecond = second;
            refreshRenderer();
        });
    }

    /**
     * Media3's text renderer indexes the decoded subtitle's events and has no refresh message (ExoPlayer 2's did): a changed
     * setting (sentences on/off, a second track) changes the events under that index, so the current subtitle standing is
     * wrong until the file is decoded again. Seeking to the position is what makes it decode it again.
     */
    private void refreshRenderer() {
        if (mPlayer != null && mPlayer.getCurrentPosition() >= 0) {
            mPlayer.seekTo(mPlayer.getCurrentPosition());
        }
    }

    @Override
    public boolean supportsFormat(Format format) {
        return SubtitleDecoderFactory.DEFAULT.supportsFormat(format);
    }

    @Override
    public SubtitleDecoder createDecoder(Format format) {
        SubtitleDecoder decoder = SubtitleDecoderFactory.DEFAULT.createDecoder(format);
        StyledCaptions.onTrackChanged();

        if (decoder instanceof SimpleSubtitleDecoder && isWholeFile(format)) {
            return new TransformingDecoder(decoder, MimeTypes.TEXT_VTT.equals(format.sampleMimeType));
        }

        return decoder;
    }

    /**
     * A video's subtitles, a WebVTT or TTML file (see YouTubeMPDBuilder, DashManifestParser2). A live stream's are mp4 segments.
     */
    private static boolean isWholeFile(Format format) {
        return MimeTypes.TEXT_VTT.equals(format.containerMimeType) || MimeTypes.APPLICATION_TTML.equals(format.containerMimeType);
    }

    /**
     * A decoder's. The file is decoded again after each seek: its sentences are kept for that.
     */
    private final class Transformer extends Sentencer {
        public Subtitle transform(Subtitle subtitle) {
            StyledCaptions.onFileDecoded(subtitle);
            Switch result = new Switch(subtitle, this);

            if (mIsEnabled) {
                // Here, not on the playback thread
                result.prepare();
            }

            mLastSwitch = result;

            return new Dual(result, () -> mSecond);
        }
    }

    /**
     * A decoder that transforms whole decoded files (see Transformer): Media3's SimpleSubtitleDecoder
     * has no transformer hook, so the transform happens on its output here.
     */
    private final class TransformingDecoder implements SubtitleDecoder {
        private final SubtitleDecoder mDelegate;
        private final Transformer mTransformer = new Transformer();
        private final boolean mIsWebVtt;

        TransformingDecoder(SubtitleDecoder delegate, boolean isWebVtt) {
            mDelegate = delegate;
            mIsWebVtt = isWebVtt;
        }

        @Override
        public String getName() {
            return mDelegate.getName();
        }

        @Override
        public void setOutputStartTimeUs(long outputStartTimeUs) {
            mDelegate.setOutputStartTimeUs(outputStartTimeUs);
        }

        @Override
        public SubtitleInputBuffer dequeueInputBuffer() throws androidx.media3.extractor.text.SubtitleDecoderException {
            return mDelegate.dequeueInputBuffer();
        }

        @Override
        public void queueInputBuffer(SubtitleInputBuffer inputBuffer) throws androidx.media3.extractor.text.SubtitleDecoderException {
            if (mIsWebVtt && inputBuffer.data != null) {
                // YouTube's "Style:" block, in the form Media3's parser reads (see SecondSubtitles)
                java.nio.ByteBuffer data = inputBuffer.data.duplicate();
                byte[] bytes = new byte[data.remaining()];
                data.get(bytes);
                byte[] normalized = SecondSubtitles.normalizeWebVttStyleBlock(bytes);

                if (normalized != bytes) {
                    inputBuffer.ensureSpaceForWrite(normalized.length);
                    inputBuffer.data.clear();
                    inputBuffer.data.put(normalized);
                    inputBuffer.flip();
                }
            }

            mDelegate.queueInputBuffer(inputBuffer);
        }

        @Override
        public SubtitleOutputBuffer dequeueOutputBuffer() throws androidx.media3.extractor.text.SubtitleDecoderException {
            SubtitleOutputBuffer outputBuffer = mDelegate.dequeueOutputBuffer();

            if (outputBuffer != null) {
                // The decoded subtitle itself, not the buffer: the buffer's content becomes the transform of it, which
                // may hand the original back (see Switch) - itself as its own content would loop.
                Subtitle decoded = (Subtitle) Helpers.getField(outputBuffer, "subtitle");

                if (decoded != null) {
                    outputBuffer.setContent(outputBuffer.timeUs, mTransformer.transform(decoded), 0);
                }
            }

            return outputBuffer;
        }

        @Override
        public void flush() {
            mDelegate.flush();
        }

        @Override
        public void release() {
            mDelegate.release();
        }

        @Override
        public void setPositionUs(long positionUs) {
            mDelegate.setPositionUs(positionUs);
        }
    }

    /**
     * The sentences of a file, as the setting is. Those made last are kept, for the same file decoded again: told by its times, so
     * one sentencer is for one track's file.
     */
    private class Sentencer implements Switch.Source {
        // Of the subtitle the sentences are of
        @Nullable
        private long[] mEventTimesUs;
        @Nullable
        private Subtitle mSentences;

        @Override
        public boolean isEnabled() {
            return mIsEnabled;
        }

        @Nullable
        @Override
        public synchronized Subtitle getSentences(Subtitle subtitle) {
            long[] eventTimesUs = new long[subtitle.getEventTimeCount()];

            for (int i = 0; i < eventTimesUs.length; i++) {
                eventTimesUs[i] = subtitle.getEventTime(i);
            }

            if (Arrays.equals(eventTimesUs, mEventTimesUs)) {
                return mSentences;
            }

            Sentences.Timeline sentences = null;

            try {
                sentences = Sentences.build(subtitle);
                Log.d(TAG, "%s sentences of %s subtitle events", sentences != null ? sentences.getSentenceCount() : 0, eventTimesUs.length);
            } catch (RuntimeException e) {
                // Shown as they come instead
                Log.e(TAG, "Can't make the sentences", e);
            }

            mEventTimesUs = eventTimesUs;
            mSentences = sentences;

            return sentences;
        }
    }

    /**
     * A decoded subtitle file, shown as it is or one sentence at a time, as the setting is when the player looks at it. Used on the
     * playback thread but for #prepare: the decoder calls it before it hands the file on, and a turn of the setting on calls it
     * ahead (see #onDataChange).
     */
    static final class Switch implements Subtitle {
        interface Source {
            boolean isEnabled();

            /**
             * @return null when there are none
             */
            @Nullable
            Subtitle getSentences(Subtitle subtitle);
        }

        private final Subtitle mOriginal;
        private final Source mSource;
        @Nullable
        private Subtitle mSentences;
        private boolean mIsPrepared;

        Switch(@NonNull Subtitle original, @NonNull Source source) {
            mOriginal = original;
            mSource = source;
        }

        synchronized void prepare() {
            if (!mIsPrepared) {
                mSentences = mSource.getSentences(mOriginal);
                mIsPrepared = true;
            }
        }

        private Subtitle getCurrent() {
            if (!mSource.isEnabled()) {
                return mOriginal;
            }

            // Made the first time the setting is on for this file, unless already. Read after it, so whichever thread made them.
            prepare();
            Subtitle sentences = mSentences;

            return sentences != null ? sentences : mOriginal;
        }

        @Override
        public int getNextEventTimeIndex(long timeUs) {
            return getCurrent().getNextEventTimeIndex(timeUs);
        }

        @Override
        public int getEventTimeCount() {
            return getCurrent().getEventTimeCount();
        }

        @Override
        public long getEventTime(int index) {
            return getCurrent().getEventTime(index);
        }

        @Override
        public List<Cue> getCues(long timeUs) {
            return getCurrent().getCues(timeUs);
        }
    }

    /**
     * The first track's file with the second's under it, if one is set (see #setSecond), each as the setting is (see Switch) when
     * the player looks at them. Used on the playback thread.
     */
    static final class Dual implements Subtitle {
        interface Source {
            /**
             * @return null for none
             */
            @Nullable
            Switch getSecond();
        }

        private final Switch mFirst;
        private final Source mSource;
        // Made again once either changes
        @Nullable
        private SecondSubtitles.Merged mMerged;

        Dual(@NonNull Switch first, @NonNull Source source) {
            mFirst = first;
            mSource = source;
        }

        private Subtitle getCurrent() {
            Subtitle first = mFirst.getCurrent();
            Switch secondSwitch = mSource.getSecond();

            if (secondSwitch == null) {
                return first;
            }

            Subtitle second = secondSwitch.getCurrent();
            SecondSubtitles.Merged merged = mMerged;

            if (merged == null || merged.getFirst() != first || merged.getSecond() != second) {
                merged = new SecondSubtitles.Merged(first, second);
                mMerged = merged;
            }

            return merged;
        }

        @Override
        public int getNextEventTimeIndex(long timeUs) {
            return getCurrent().getNextEventTimeIndex(timeUs);
        }

        @Override
        public int getEventTimeCount() {
            return getCurrent().getEventTimeCount();
        }

        @Override
        public long getEventTime(int index) {
            return getCurrent().getEventTime(index);
        }

        @Override
        public List<Cue> getCues(long timeUs) {
            return getCurrent().getCues(timeUs);
        }
    }
}
