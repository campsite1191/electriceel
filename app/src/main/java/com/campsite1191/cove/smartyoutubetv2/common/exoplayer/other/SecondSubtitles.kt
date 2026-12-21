package com.campsite1191.cove.smartyoutubetv2.common.exoplayer.other

import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import androidx.media3.common.text.Cue
import androidx.media3.common.util.Util
import androidx.media3.extractor.text.SimpleSubtitleDecoder
import androidx.media3.extractor.text.Subtitle
import androidx.media3.extractor.text.SubtitleDecoder
import androidx.media3.extractor.text.SubtitleDecoderException
import androidx.media3.exoplayer.text.SubtitleDecoderFactory
import androidx.media3.extractor.text.SubtitleInputBuffer
import androidx.media3.extractor.text.SubtitleOutputBuffer
import com.campsite1191.cove.media.googlecommon.common.helpers.DefaultHeaders
import com.campsite1191.cove.media.googlecommon.common.helpers.RetrofitHelper
import com.campsite1191.cove.sharedutils.helpers.Helpers
import com.campsite1191.cove.sharedutils.okhttp.OkHttpManager
import com.campsite1191.cove.smartyoutubetv2.common.utils.ErrorMessages
import java.io.IOException
import java.nio.charset.StandardCharsets
import java.util.Collections
import java.util.WeakHashMap
import okhttp3.Request

/**
 * A second subtitle track shown under the first, e.g. its translation (issue yuliskov/SmartTube#6635): the language learner reads
 * the words as said and what they mean at once.<br></br>
 * ExoPlayer shows one text track: every track group goes to the first text renderer that takes it (see
 * MappingTrackSelector#findRenderer), so a second renderer would get none. The second file is loaded apart from the player (see
 * #load), and the first's subtitle shows both (see Merged, SentenceSubtitles#setSecond). Only whole files: a live stream's
 * subtitles come in segments.
 */
object SecondSubtitles {
    /**
     * Loads and decodes a whole subtitle file, on the caller's thread
     *
     * @param mimeType the file's, e.g. text/vtt (see MediaSubtitle#getMimeType)
     * @param visitorCookie the video's (see MediaItemFormatInfo#getVisitorCookie), null for none
     * @throws IOException its request failed, naming the server, e.g. "HTTP 429 (www.youtube.com)"
     * @throws SubtitleDecoderException the file isn't one
     */
    @JvmStatic
    @Throws(IOException::class, SubtitleDecoderException::class)
    fun load(url: String, mimeType: String, visitorCookie: String?): Subtitle {
        val builder = Request.Builder()
            .url(url)
            .header("User-Agent", DefaultHeaders.APP_USER_AGENT)

        // As the player asks for a subtitle file (see DefaultSabrChunkSource#newMediaChunk): YouTube answered every translation asked
        // for without it with HTTP 429, and the player's request of the same URL, with it, got the file (2026-12-14)
        if (visitorCookie != null) {
            builder.header("Cookie", visitorCookie)
        }

        val request = builder.build()

        var code = 0
        var data = ByteArray(0)

        try {
            OkHttpManager.instance().client.newCall(request).execute().use { response ->
                val body = response.body
                code = response.code
                data = body?.bytes() ?: ByteArray(0)
            }
        } catch (e: IOException) {
            // With the request's URL: what the user is told names the server, e.g. "timed out (www.youtube.com)"
            throw ErrorMessages.withRequest(e, request.url)
        }

        if (code < 200 || code >= 300) {
            // E.g. "HTTP 429 (www.youtube.com)": YouTube's rate limit of translated subtitles
            throw IOException(RetrofitHelper.withHost("HTTP $code", request.url.host))
        }

        if (data.isEmpty()) {
            throw IOException(RetrofitHelper.withHost("empty answer", request.url.host))
        }

        return decode(data, mimeType)
    }

    /**
     * YouTube's WebVTT files declare their styles in a "Style:" header block (ended by a "##" line), which Media3's parser
     * doesn't know: it expects an uppercase "STYLE" block of its own after the header. The block is put in that form, so the
     * colors and italics it defines are applied as they were by ExoPlayer 2's parser (see StyledCaptions). Other files are
     * returned as they are.
     */
    @JvmStatic
    fun normalizeWebVttStyleBlock(data: ByteArray): ByteArray {
        val text = String(data, StandardCharsets.UTF_8)
        val lines = text.split("\n")

        for (i in lines.indices) {
            val rawLine = lines[i]
            val line = if (rawLine.endsWith("\r")) rawLine.substring(0, rawLine.length - 1) else rawLine

            if (line.contains("-->")) {
                break
            }

            if ("Style:" == line.trim()) {
                val result = ArrayList(lines)
                result.removeAt(i)

                var styleIndex = i
                if (i == 0 || result[i - 1].trim().isNotEmpty()) {
                    result.add(i, "")
                    styleIndex = i + 1
                }

                result.add(styleIndex, "STYLE")
                return result.joinToString("\n").toByteArray(StandardCharsets.UTF_8)
            }
        }

        return data
    }

    /**
     * A whole subtitle file, as the player's text renderer decodes it (see SubtitleDecoderFactory#DEFAULT)
     */
    @JvmStatic
    @Throws(SubtitleDecoderException::class)
    fun decode(data: ByteArray, mimeType: String): Subtitle {
        val format = Format.Builder().setSampleMimeType(mimeType).build()
        val decoder: SubtitleDecoder

        try {
            decoder = SubtitleDecoderFactory.DEFAULT.createDecoder(format)
        } catch (e: IllegalArgumentException) {
            throw SubtitleDecoderException("Not a subtitle file: $mimeType", e)
        }

        try {
            if (decoder !is SimpleSubtitleDecoder) {
                throw SubtitleDecoderException("Not a whole subtitle file: $mimeType")
            }

            // Media3's SimpleSubtitleDecoder has no decodeFile: the file goes through its buffers as a load's would
            val inputBuffer: SubtitleInputBuffer = checkNotNull(decoder.dequeueInputBuffer())
            val file = if (MimeTypes.TEXT_VTT == mimeType) normalizeWebVttStyleBlock(data) else data
            inputBuffer.ensureSpaceForWrite(file.size)
            checkNotNull(inputBuffer.data).put(file)
            inputBuffer.flip()
            inputBuffer.timeUs = 0
            decoder.queueInputBuffer(inputBuffer)

            // The decoder works on its own thread: its output may not be there yet
            var outputBuffer: SubtitleOutputBuffer? = null

            var i = 0
            while (i < 200 && outputBuffer == null) {
                outputBuffer = decoder.dequeueOutputBuffer()

                if (outputBuffer == null) {
                    Thread.sleep(5)
                }
                i++
            }

            val result = outputBuffer?.let { Helpers.getField(it, "subtitle") as Subtitle? }

            if (result == null) {
                throw SubtitleDecoderException("Not a subtitle file: $mimeType")
            }

            return result
        } catch (e: InterruptedException) {
            Thread.currentThread().interrupt()
            throw SubtitleDecoderException("Not a subtitle file: $mimeType", e)
        } finally {
            // Its own thread, started with it
            decoder.release()
        }
    }

    // The copies of the second track's cues made by Merged, to their originals: Media3's Cue is
    // final, so a second's cue is told apart by identity (see #split).
    private val secondOriginals: MutableMap<Cue, Cue> =
        Collections.synchronizedMap(WeakHashMap())

    /**
     * A copy of a second track's cue, registered to its original (see #split).
     */
    @JvmStatic
    fun secondCopy(cue: Cue): Cue {
        val copy = Cue.Builder().setText(castNullable(cue.text)).build()
        secondOriginals[copy] = cue
        return copy
    }

    /**
     * The cues of the first track, and those of the second each in a SecondCue: the second's as they were (see SecondCue#cue)
     */
    @JvmStatic
    fun split(cues: List<Cue>, first: MutableList<Cue>, second: MutableList<Cue>) {
        for (cue in cues) {
            val original = secondOriginals[cue]

            if (original != null) {
                second.add(original)
            } else {
                first.add(cue)
            }
        }
    }

    /**
     * Media3 marks Cue.Builder#setText non-null, but a cue's text is null for an image cue, which the copy keeps.
     */
    @Suppress("UNCHECKED_CAST")
    private fun <T> castNullable(value: Any?): T = value as T

    /**
     * Two subtitles as one: the events of both, the cues of the first, then the second's (see SecondCue). Their times are the
     * video's, as both are whole files of it.
     */
    class Merged(val first: Subtitle, val second: Subtitle) : Subtitle {
        private val eventTimesUs: LongArray = mergeEventTimes(first, second)

        override fun getNextEventTimeIndex(timeUs: Long): Int {
            val index = Util.binarySearchCeil(eventTimesUs, timeUs, /* inclusive= */ false, /* stayInBounds= */ false)
            return if (index < eventTimesUs.size) index else C.INDEX_UNSET
        }

        override fun getEventTimeCount(): Int = eventTimesUs.size

        override fun getEventTime(index: Int): Long = eventTimesUs[index]

        override fun getCues(timeUs: Long): List<Cue> {
            val firstCues = first.getCues(timeUs)
            val secondCues = second.getCues(timeUs)

            if (secondCues.isEmpty()) {
                return firstCues
            }

            val result = ArrayList<Cue>(firstCues.size + secondCues.size)
            result.addAll(firstCues)

            for (cue in secondCues) {
                result.add(secondCopy(cue))
            }

            return result
        }

        private companion object {
            /**
             * Sorted, each once
             */
            fun mergeEventTimes(first: Subtitle, second: Subtitle): LongArray {
                val firstCount = first.eventTimeCount
                val secondCount = second.eventTimeCount
                val all = LongArray(firstCount + secondCount)

                for (i in 0 until firstCount) {
                    all[i] = first.getEventTime(i)
                }

                for (i in 0 until secondCount) {
                    all[firstCount + i] = second.getEventTime(i)
                }

                all.sort()
                var count = 0

                for (i in all.indices) {
                    if (count == 0 || all[i] != all[count - 1]) {
                        all[count++] = all[i]
                    }
                }

                return if (count == all.size) all else all.copyOf(count)
            }
        }
    }
}
