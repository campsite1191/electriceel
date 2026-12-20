package com.campsite1191.cove.smartyoutubetv2.common.exoplayer.other;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import androidx.media3.common.C;
import androidx.media3.common.Format;
import androidx.media3.common.MimeTypes;
import androidx.media3.common.text.Cue;
import androidx.media3.extractor.text.SimpleSubtitleDecoder;
import androidx.media3.extractor.text.Subtitle;
import androidx.media3.extractor.text.SubtitleDecoder;
import androidx.media3.extractor.text.SubtitleDecoderException;
import androidx.media3.exoplayer.text.SubtitleDecoderFactory;
import androidx.media3.common.util.Util;
import com.campsite1191.cove.googlecommon.common.helpers.DefaultHeaders;
import com.campsite1191.cove.googlecommon.common.helpers.RetrofitHelper;
import com.campsite1191.cove.sharedutils.okhttp.OkHttpManager;
import com.campsite1191.cove.smartyoutubetv2.common.utils.ErrorMessages;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import okhttp3.Request;
import okhttp3.Response;
import okhttp3.ResponseBody;

/**
 * A second subtitle track shown under the first, e.g. its translation (issue yuliskov/SmartTube#6635): the language learner reads
 * the words as said and what they mean at once.<br/>
 * ExoPlayer shows one text track: every track group goes to the first text renderer that takes it (see
 * MappingTrackSelector#findRenderer), so a second renderer would get none. The second file is loaded apart from the player (see
 * #load), and the first's subtitle shows both (see Merged, SentenceSubtitles#setSecond). Only whole files: a live stream's
 * subtitles come in segments.
 */
public final class SecondSubtitles {
    private SecondSubtitles() {
    }

    /**
     * Loads and decodes a whole subtitle file, on the caller's thread
     *
     * @param mimeType the file's, e.g. text/vtt (see MediaSubtitle#getMimeType)
     * @param visitorCookie the video's (see MediaItemFormatInfo#getVisitorCookie), null for none
     * @throws IOException its request failed, naming the server, e.g. "HTTP 429 (www.youtube.com)"
     * @throws SubtitleDecoderException the file isn't one
     */
    public static Subtitle load(String url, String mimeType, @Nullable String visitorCookie) throws IOException, SubtitleDecoderException {
        Request.Builder builder = new Request.Builder()
                .url(url)
                .header("User-Agent", DefaultHeaders.APP_USER_AGENT);

        // As the player asks for a subtitle file (see DefaultSabrChunkSource#newMediaChunk): YouTube answered every translation asked
        // for without it with HTTP 429, and the player's request of the same URL, with it, got the file (2026-12-14)
        if (visitorCookie != null) {
            builder.header("Cookie", visitorCookie);
        }

        Request request = builder.build();

        int code;
        byte[] data;

        try (Response response = OkHttpManager.instance().getClient().newCall(request).execute()) {
            ResponseBody body = response.body();
            code = response.code();
            data = body != null ? body.bytes() : new byte[0];
        } catch (IOException e) {
            // With the request's URL: what the user is told names the server, e.g. "timed out (www.youtube.com)"
            throw ErrorMessages.withRequest(e, request.url());
        }

        if (code < 200 || code >= 300) {
            // E.g. "HTTP 429 (www.youtube.com)": YouTube's rate limit of translated subtitles
            throw new IOException(RetrofitHelper.withHost("HTTP " + code, request.url().host()));
        }

        if (data.length == 0) {
            throw new IOException(RetrofitHelper.withHost("empty answer", request.url().host()));
        }

        return decode(data, mimeType);
    }

    /**
     * YouTube's WebVTT files declare their styles in a "Style:" header block (ended by a "##" line), which Media3's parser
     * doesn't know: it expects an uppercase "STYLE" block of its own after the header. The block is put in that form, so the
     * colors and italics it defines are applied as they were by ExoPlayer 2's parser (see StyledCaptions). Other files are
     * returned as they are.
     */
    static byte[] normalizeWebVttStyleBlock(byte[] data) {
        String text = new String(data, java.nio.charset.StandardCharsets.UTF_8);
        String[] lines = text.split("\n", -1);

        for (int i = 0; i < lines.length; i++) {
            String line = lines[i].endsWith("\r") ? lines[i].substring(0, lines[i].length() - 1) : lines[i];

            if (line.contains("-->")) {
                break;
            }

            if ("Style:".equals(line.trim())) {
                java.util.List<String> result = new java.util.ArrayList<>(java.util.Arrays.asList(lines));
                result.remove(i);

                if (i == 0 || !result.get(i - 1).trim().isEmpty()) {
                    result.add(i, "");
                    i++;
                }

                result.add(i, "STYLE");
                return String.join("\n", result).getBytes(java.nio.charset.StandardCharsets.UTF_8);
            }
        }

        return data;
    }

    /**
     * A whole subtitle file, as the player's text renderer decodes it (see SubtitleDecoderFactory#DEFAULT)
     */
    static Subtitle decode(byte[] data, String mimeType) throws SubtitleDecoderException {
        Format format = new Format.Builder().setSampleMimeType(mimeType).build();
        SubtitleDecoder decoder;

        try {
            decoder = SubtitleDecoderFactory.DEFAULT.createDecoder(format);
        } catch (IllegalArgumentException e) {
            throw new SubtitleDecoderException("Not a subtitle file: " + mimeType, e);
        }

        try {
            if (!(decoder instanceof SimpleSubtitleDecoder)) {
                throw new SubtitleDecoderException("Not a whole subtitle file: " + mimeType);
            }

            // Media3's SimpleSubtitleDecoder has no decodeFile: the file goes through its buffers as a load's would
            androidx.media3.extractor.text.SubtitleInputBuffer inputBuffer = decoder.dequeueInputBuffer();
            byte[] file = MimeTypes.TEXT_VTT.equals(mimeType) ? normalizeWebVttStyleBlock(data) : data;
            inputBuffer.ensureSpaceForWrite(file.length);
            inputBuffer.data.put(file);
            inputBuffer.flip();
            inputBuffer.timeUs = 0;
            decoder.queueInputBuffer(inputBuffer);

            // The decoder works on its own thread: its output may not be there yet
            androidx.media3.extractor.text.SubtitleOutputBuffer outputBuffer = null;

            for (int i = 0; i < 200 && outputBuffer == null; i++) {
                outputBuffer = decoder.dequeueOutputBuffer();

                if (outputBuffer == null) {
                    Thread.sleep(5);
                }
            }

            Subtitle result = outputBuffer != null
                    ? (Subtitle) com.campsite1191.cove.sharedutils.helpers.Helpers.getField(outputBuffer, "subtitle") : null;

            if (result == null) {
                throw new SubtitleDecoderException("Not a subtitle file: " + mimeType);
            }

            return result;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new SubtitleDecoderException("Not a subtitle file: " + mimeType, e);
        } finally {
            // Its own thread, started with it
            decoder.release();
        }
    }

    // The copies of the second track's cues made by Merged, to their originals: Media3's Cue is
    // final, so a second's cue is told apart by identity (see #split).
    private static final java.util.Map<Cue, Cue> sSecondOriginals =
            java.util.Collections.synchronizedMap(new java.util.WeakHashMap<>());

    /** A copy of a second track's cue, registered to its original (see #split). */
    static Cue secondCopy(@NonNull Cue cue) {
        Cue copy = new Cue.Builder().setText(cue.text).build();
        sSecondOriginals.put(copy, cue);
        return copy;
    }

    /**
     * The cues of the first track, and those of the second each in a SecondCue: the second's as they were (see SecondCue#cue)
     */
    public static void split(@NonNull List<Cue> cues, @NonNull List<Cue> first, @NonNull List<Cue> second) {
        for (Cue cue : cues) {
            Cue original = sSecondOriginals.get(cue);

            if (original != null) {
                second.add(original);
            } else {
                first.add(cue);
            }
        }
    }

    /**
     * Two subtitles as one: the events of both, the cues of the first, then the second's (see SecondCue). Their times are the
     * video's, as both are whole files of it.
     */
    static final class Merged implements Subtitle {
        private final Subtitle mFirst;
        private final Subtitle mSecond;
        private final long[] mEventTimesUs;

        Merged(@NonNull Subtitle first, @NonNull Subtitle second) {
            mFirst = first;
            mSecond = second;
            mEventTimesUs = mergeEventTimes(first, second);
        }

        @NonNull
        Subtitle getFirst() {
            return mFirst;
        }

        @NonNull
        Subtitle getSecond() {
            return mSecond;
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
            List<Cue> first = mFirst.getCues(timeUs);
            List<Cue> second = mSecond.getCues(timeUs);

            if (second.isEmpty()) {
                return first;
            }

            List<Cue> result = new ArrayList<>(first.size() + second.size());
            result.addAll(first);

            for (Cue cue : second) {
                result.add(secondCopy(cue));
            }

            return result;
        }

        /**
         * Sorted, each once
         */
        private static long[] mergeEventTimes(Subtitle first, Subtitle second) {
            int firstCount = first.getEventTimeCount();
            int secondCount = second.getEventTimeCount();
            long[] all = new long[firstCount + secondCount];

            for (int i = 0; i < firstCount; i++) {
                all[i] = first.getEventTime(i);
            }

            for (int i = 0; i < secondCount; i++) {
                all[firstCount + i] = second.getEventTime(i);
            }

            Arrays.sort(all);
            int count = 0;

            for (int i = 0; i < all.length; i++) {
                if (count == 0 || all[i] != all[count - 1]) {
                    all[count++] = all[i];
                }
            }

            return count == all.length ? all : Arrays.copyOf(all, count);
        }
    }
}
