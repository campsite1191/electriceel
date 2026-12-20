package com.campsite1191.cove.smartyoutubetv2.common.exoplayer.other;

import android.content.Context;
import android.os.Looper;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.common.C;
import androidx.media3.common.Format;
import androidx.media3.common.text.Cue;
import androidx.media3.common.text.CueGroup;
import androidx.media3.common.util.Util;
import androidx.media3.extractor.text.SimpleSubtitleDecoder;
import androidx.media3.extractor.text.Subtitle;
import androidx.media3.extractor.text.SubtitleDecoder;
import androidx.media3.exoplayer.text.SubtitleDecoderFactory;
import androidx.media3.exoplayer.text.TextOutput;
import androidx.media3.extractor.text.SubtitleInputBuffer;
import androidx.media3.extractor.text.SubtitleOutputBuffer;
import com.campsite1191.cove.smartyoutubetv2.common.utils.Utils;
import androidx.media3.exoplayer.text.TextRenderer;
import androidx.media3.common.MimeTypes;
import com.campsite1191.cove.sharedutils.helpers.Helpers;
import android.util.Log;
import com.campsite1191.cove.sharedutils.rx.RxHelper;
import com.campsite1191.cove.smartyoutubetv2.common.prefs.SentenceSubtitlesData;
import com.campsite1191.cove.smartyoutubetv2.common.prefs.common.DataChangeBase.OnDataChange;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Subtitles one sentence at a time, if enabled (see SentenceSubtitlesData, Sentences): the decoders of the player's text renderer
 * and the switch between the sentences and the subtitles as they come.<br/>
 * The sentences are made of a whole subtitle file at once: a video's subtitles come as one, a live stream's in segments, which
 * show as they come.<br/>
 * The setting is switched in the text output (see #onCues): Media3's renderer indexes the decoded subtitle's events and
 * has no refresh, so a decoder-side switch would strand its index when the events change. The decoder only captures the
 * file and hands on a subtitle whose events are the original's and the sentences' together, so the renderer looks at cue
 * times of both, and the output picks the one's cues to show as the setting is then.<br/>
 * A second track's file is shown under the first's subtitles the same way, if set (see #setSecond, SecondSubtitles).
 */
public final class SentenceSubtitles implements SubtitleDecoderFactory, OnDataChange, TextOutput {
    private static final String TAG = SentenceSubtitles.class.getSimpleName();
    private final SentenceSubtitlesData mData;
    // Written on the playback thread once there's a player (see #onDataChange), and read there. The decoders read it too, to make
    // the sentences ahead.
    private volatile boolean mIsEnabled;
    // What the playback thread was last told, or is about to be (see #onDataChange)
    private boolean mIsEnabledSent;
    // The whole subtitle file last decoded, and its sentences (made with it, see Transformer): read in the text output
    // (see #onCues), written on the decoder's thread.
    @Nullable
    private volatile Subtitle mOriginalSubtitle;
    @Nullable
    private volatile Subtitle mSentencesSubtitle;
    // The first and second as merged last in the text output, made again once either changes
    @Nullable
    private SecondSubtitles.Merged mMerged;
    @Nullable
    private Subtitle mMergedFirst;
    @Nullable
    private Subtitle mMergedSecond;
    // The output the renderer was built with, to be told the cues as picked here
    @Nullable
    private TextOutput mDelegateOutput;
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
        mDelegateOutput = output;
        mRenderer = new TextRenderer(this, outputLooper, this);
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

        Switch second = mSecondSent;

        if (enabled && second != null) {
            // Made here first: the output thread would hold the video up for them (a long video's file has thousands of cues).
            // The first track's sentences are made when its file is decoded (see Transformer).
            RxHelper.runAsyncUser(second::prepare, error -> sendEnabled(), this::sendEnabled);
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

        // Told on the main thread (the player's looper), where the cues are picked (see #onCues): at the next cue.
        Utils.post(() -> mIsEnabled = enabled);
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

        Utils.post(() -> mSecond = second);
    }

    @Override
    public boolean supportsFormat(Format format) {
        return SubtitleDecoderFactory.DEFAULT.supportsFormat(format);
    }

    @Override
    public SubtitleDecoder createDecoder(Format format) {
        SubtitleDecoder decoder = SubtitleDecoderFactory.DEFAULT.createDecoder(format);
        StyledCaptions.onTrackChanged();
        // A track of its own: nothing of the last file's is shown for it (a segmented track has no whole file to sentence)
        mOriginalSubtitle = null;
        mSentencesSubtitle = null;
        mMerged = null;
        mMergedFirst = null;
        mMergedSecond = null;

        if (decoder instanceof SimpleSubtitleDecoder && isWholeFile(format)) {
            return new TransformingDecoder(decoder, MimeTypes.TEXT_VTT.equals(format.sampleMimeType));
        }

        return decoder;
    }

    /**
     * A video's subtitles, a WebVTT or TTML file (see YouTubeMPDBuilder, YouTubeDashManifestFactory). A live stream's are mp4 segments.
     */
    private static boolean isWholeFile(Format format) {
        return MimeTypes.TEXT_VTT.equals(format.containerMimeType) || MimeTypes.APPLICATION_TTML.equals(format.containerMimeType);
    }

    /**
     * A decoder's. The file is decoded again after each seek: its sentences are kept for that. Made here, on the decoder's
     * thread, whether the setting is on or not: the output's timeline is both tracks' events together (see Union), and
     * turning the setting on later shows them at once.
     */
    private final class Transformer extends Sentencer {
        public Subtitle transform(Subtitle subtitle) {
            StyledCaptions.onFileDecoded(subtitle);
            Subtitle sentences = getSentences(subtitle);

            mOriginalSubtitle = subtitle;
            mSentencesSubtitle = sentences;
            mMerged = null;
            mMergedFirst = null;
            mMergedSecond = null;

            return new Union(subtitle, sentences);
        }
    }

    /**
     * The text output: the cues to show at a time, as the setting is then. The sentences if the setting is on (made with
     * the file, see Transformer), the subtitles as they come otherwise, either with the second track's under them if set.
     */
    @Override
    public void onCues(CueGroup cueGroup) {
        TextOutput delegate = mDelegateOutput;

        if (delegate == null) {
            return;
        }

        long timeUs = cueGroup.presentationTimeUs;
        Subtitle first = firstSubtitle();
        List<Cue> cues;

        if (first == null) {
            // No whole file captured (a segmented track): the cues as the renderer decoded them, the second's under them
            cues = cueGroup.cues;

            if (mSecond != null) {
                cues = new ArrayList<>(cues);

                for (Cue cue : mSecond.getCurrent().getCues(timeUs)) {
                    cues.add(SecondSubtitles.secondCopy(cue));
                }
            }
        } else if (mSecond == null) {
            cues = first.getCues(timeUs);
        } else {
            Subtitle second = mSecond.getCurrent();

            if (mMerged == null || mMergedFirst != first || mMergedSecond != second) {
                mMerged = new SecondSubtitles.Merged(first, second);
                mMergedFirst = first;
                mMergedSecond = second;
            }

            cues = mMerged.getCues(timeUs);
        }

        delegate.onCues(new CueGroup(cues, timeUs));
    }

    @Nullable
    private Subtitle firstSubtitle() {
        return mIsEnabled && mSentencesSubtitle != null ? mSentencesSubtitle : mOriginalSubtitle;
    }

    /**
     * The decoded file as the renderer sees it: the events of the subtitles and of their sentences together (each shown
     * in full from when it starts, see Sentences), so a turn of the setting changes no index it holds. Its cues are the
     * subtitles' as they come; the output picks the ones to show (see #onCues).
     */
    private static final class Union implements Subtitle {
        private final Subtitle mOriginal;
        private final long[] mEventTimesUs;

        Union(@NonNull Subtitle original, @Nullable Subtitle sentences) {
            mOriginal = original;
            mEventTimesUs = sentences != null ? mergeEventTimes(original, sentences) : eventTimesOf(original);
        }

        @Override
        public int getNextEventTimeIndex(long timeUs) {
            int index = Util.binarySearchCeil(mEventTimesUs, timeUs, /* inclusive= */ false, /* stayInBounds= */ false);
            return index < mEventTimesUs.length ? index : C.INDEX_UNSET;
        }

        @Override
        public int getEventTimeCount() {
            return mEventTimesUs.length;
        }

        @Override
        public long getEventTime(int index) {
            return mEventTimesUs[index];
        }

        @Override
        public List<Cue> getCues(long timeUs) {
            return mOriginal.getCues(timeUs);
        }

        private static long[] eventTimesOf(Subtitle subtitle) {
            long[] times = new long[subtitle.getEventTimeCount()];

            for (int i = 0; i < times.length; i++) {
                times[i] = subtitle.getEventTime(i);
            }

            return times;
        }

        private static long[] mergeEventTimes(Subtitle first, Subtitle second) {
            long[] firstTimes = eventTimesOf(first);
            long[] secondTimes = eventTimesOf(second);
            long[] merged = new long[firstTimes.length + secondTimes.length];
            int i = 0;
            int j = 0;
            int count = 0;

            while (i < firstTimes.length || j < secondTimes.length) {
                long next;

                if (j >= secondTimes.length || (i < firstTimes.length && firstTimes[i] <= secondTimes[j])) {
                    next = firstTimes[i++];
                } else {
                    next = secondTimes[j++];
                }

                if (count == 0 || merged[count - 1] != next) {
                    merged[count++] = next;
                }
            }

            return count == merged.length ? merged : Arrays.copyOf(merged, count);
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
                Log.d(TAG, String.format("%s sentences of %s subtitle events", sentences != null ? sentences.getSentenceCount() : 0, eventTimesUs.length));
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
}
