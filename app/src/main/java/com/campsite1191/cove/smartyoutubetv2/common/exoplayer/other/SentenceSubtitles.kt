package com.campsite1191.cove.smartyoutubetv2.common.exoplayer.other

import android.content.Context
import android.os.Looper
import android.util.Log
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import androidx.media3.common.text.Cue
import androidx.media3.common.text.CueGroup
import androidx.media3.common.util.Util
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.text.SubtitleDecoderFactory
import androidx.media3.exoplayer.text.TextOutput
import androidx.media3.exoplayer.text.TextRenderer
import androidx.media3.extractor.text.SimpleSubtitleDecoder
import androidx.media3.extractor.text.Subtitle
import androidx.media3.extractor.text.SubtitleDecoder
import androidx.media3.extractor.text.SubtitleDecoderException
import androidx.media3.extractor.text.SubtitleInputBuffer
import androidx.media3.extractor.text.SubtitleOutputBuffer
import com.campsite1191.cove.sharedutils.helpers.Helpers
import com.campsite1191.cove.sharedutils.rx.RxHelper
import com.campsite1191.cove.smartyoutubetv2.common.prefs.SentenceSubtitlesData
import com.campsite1191.cove.smartyoutubetv2.common.prefs.common.DataChangeBase.OnDataChange
import com.campsite1191.cove.smartyoutubetv2.common.utils.Utils
import java.util.Arrays

/**
 * Subtitles one sentence at a time, if enabled (see SentenceSubtitlesData, Sentences): the decoders of the player's text renderer
 * and the switch between the sentences and the subtitles as they come.<br></br>
 * The sentences are made of a whole subtitle file at once: a video's subtitles come as one, a live stream's in segments, which
 * show as they come.<br></br>
 * The setting is switched in the text output (see #onCues): Media3's renderer indexes the decoded subtitle's events and
 * has no refresh, so a decoder-side switch would strand its index when the events change. The decoder only captures the
 * file and hands on a subtitle whose events are the original's and the sentences' together, so the renderer looks at cue
 * times of both, and the output picks the one's cues to show as the setting is then.<br></br>
 * A second track's file is shown under the first's subtitles the same way, if set (see #setSecond, SecondSubtitles).
 */
class SentenceSubtitles(context: Context) : SubtitleDecoderFactory, OnDataChange, TextOutput {
    private val data = SentenceSubtitlesData.instance(context)

    // Written on the playback thread once there's a player (see #onDataChange), and read there. The decoders read it too, to make
    // the sentences ahead.
    @Volatile
    private var isEnabled = data.isEnabled()

    // What the playback thread was last told, or is about to be (see #onDataChange)
    private var isEnabledSent = isEnabled

    // The whole subtitle file last decoded, and its sentences (made with it, see Transformer): read in the text output
    // (see #onCues), written on the decoder's thread.
    @Volatile
    private var originalSubtitle: Subtitle? = null

    @Volatile
    private var sentencesSubtitle: Subtitle? = null

    // The first and second as merged last in the text output, made again once either changes
    private var merged: SecondSubtitles.Merged? = null
    private var mergedFirst: Subtitle? = null
    private var mergedSecond: Subtitle? = null

    // The output the renderer was built with, to be told the cues as picked here
    private var delegateOutput: TextOutput? = null

    // The second track's file shown under the first's subtitles, null for none (see #setSecond). Written on the playback thread
    // once there's a player, and read there.
    @Volatile
    private var second: Switch? = null

    // What the playback thread was last told, or is about to be (see #setSecond)
    private var secondSent: Switch? = null
    private var renderer: TextRenderer? = null
    private var player: ExoPlayer? = null

    init {
        data.setOnChange(this)
    }

    /**
     * The player's text renderer: once, as the player is built
     */
    fun createRenderer(output: TextOutput, outputLooper: Looper?): TextRenderer {
        delegateOutput = output
        val renderer = TextRenderer(this, outputLooper, this)
        // Media3's text renderer only takes its own cue samples unless the legacy decoder flow is enabled: without it, a
        // WebVTT or TTML file's format is refused at enable (see TextRenderer#assertLegacyDecodingEnabledIfRequired)
        renderer.experimentalSetLegacyDecodingEnabled(true)
        this.renderer = renderer
        return renderer
    }

    /**
     * The player the renderer was built for: a change of the setting shows on its video at once
     */
    fun setPlayer(player: ExoPlayer?) {
        this.player = player
    }

    override fun onDataChange() {
        val enabled = data.isEnabled()

        if (enabled == isEnabledSent) {
            return
        }

        isEnabledSent = enabled

        if (player == null || renderer == null) {
            isEnabled = enabled
            return
        }

        val second = secondSent

        if (enabled && second != null) {
            // Made here first: the output thread would hold the video up for them (a long video's file has thousands of cues).
            // The first track's sentences are made when its file is decoded (see Transformer).
            RxHelper.runAsyncUser({ second.prepare() }, { _ -> sendEnabled() }, { sendEnabled() })
        } else {
            sendEnabled()
        }
    }

    /**
     * Tells the playback thread the setting as it is now: it may have changed again while the sentences were made
     */
    private fun sendEnabled() {
        if (player == null || renderer == null) {
            return
        }

        val enabled = isEnabledSent

        // Told on the main thread (the player's looper), where the cues are picked (see #onCues): at the next cue.
        Utils.post { isEnabled = enabled }
    }

    /**
     * Shows a second track's file under the first's subtitles, at once (see SecondSubtitles): one of the video shown, loaded apart
     * from the player. Null for none. The first's subtitles off show neither.<br></br>
     * Called on the main thread.
     */
    fun setSecond(subtitle: Subtitle?) {
        // A sentencer of its own: the translations of a file into two languages have the same times (see Sentencer)
        val result = if (subtitle != null) Switch(subtitle, Sentencer()) else null
        secondSent = result

        if (result != null && isEnabledSent) {
            // Made here first, as the first's are (see #onDataChange)
            RxHelper.runAsyncUser({ result.prepare() }, { _ -> sendSecond(result) }, { sendSecond(result) })
        } else {
            sendSecond(result)
        }
    }

    /**
     * Tells the playback thread the second track's file, unless another was set meanwhile
     */
    private fun sendSecond(secondTrack: Switch?) {
        if (secondTrack !== secondSent) {
            return
        }

        if (player == null || renderer == null) {
            second = secondTrack
            return
        }

        Utils.post { second = secondTrack }
    }

    override fun supportsFormat(format: Format): Boolean = SubtitleDecoderFactory.DEFAULT.supportsFormat(format)

    override fun createDecoder(format: Format): SubtitleDecoder {
        val decoder = SubtitleDecoderFactory.DEFAULT.createDecoder(format)
        StyledCaptions.onTrackChanged()
        // A track of its own: nothing of the last file's is shown for it (a segmented track has no whole file to sentence)
        originalSubtitle = null
        sentencesSubtitle = null
        merged = null
        mergedFirst = null
        mergedSecond = null

        if (decoder is SimpleSubtitleDecoder && isWholeFile(format)) {
            return TransformingDecoder(decoder, MimeTypes.TEXT_VTT == format.sampleMimeType)
        }

        return decoder
    }

    /**
     * A decoder's. The file is decoded again after each seek: its sentences are kept for that. Made here, on the decoder's
     * thread, whether the setting is on or not: the output's timeline is both tracks' events together (see Union), and
     * turning the setting on later shows them at once.
     */
    private inner class Transformer : Sentencer() {
        fun transform(subtitle: Subtitle): Subtitle {
            StyledCaptions.onFileDecoded(subtitle)
            val sentences = getSentences(subtitle)

            originalSubtitle = subtitle
            sentencesSubtitle = sentences
            merged = null
            mergedFirst = null
            mergedSecond = null

            return Union(subtitle, sentences)
        }
    }

    /**
     * The text output: the cues to show at a time, as the setting is then. The sentences if the setting is on (made with
     * the file, see Transformer), the subtitles as they come otherwise, either with the second track's under them if set.
     */
    override fun onCues(cueGroup: CueGroup) {
        val delegate = delegateOutput ?: return

        val timeUs = cueGroup.presentationTimeUs
        val first = firstSubtitle()
        var cues: List<Cue>

        if (first == null) {
            // No whole file captured (a segmented track): the cues as the renderer decoded them, the second's under them
            cues = cueGroup.cues
            val second = second

            if (second != null) {
                val withSecond = ArrayList(cues)

                for (cue in second.getCurrent().getCues(timeUs)) {
                    withSecond.add(SecondSubtitles.secondCopy(cue))
                }

                cues = withSecond
            }
        } else {
            val second = second

            if (second == null) {
                cues = first.getCues(timeUs)
            } else {
                val secondSubtitle = second.getCurrent()

                val merged = merged
                if (merged == null || mergedFirst !== first || mergedSecond !== secondSubtitle) {
                    this.merged = SecondSubtitles.Merged(first, secondSubtitle)
                    mergedFirst = first
                    mergedSecond = secondSubtitle
                }

                cues = checkNotNull(this.merged).getCues(timeUs)
            }
        }

        delegate.onCues(CueGroup(cues, timeUs))
    }

    private fun firstSubtitle(): Subtitle? {
        val sentences = sentencesSubtitle
        return if (isEnabled && sentences != null) sentences else originalSubtitle
    }

    /**
     * The decoded file as the renderer sees it: the events of the subtitles and of their sentences together (each shown
     * in full from when it starts, see Sentences), so a turn of the setting changes no index it holds. Its cues are the
     * subtitles' as they come; the output picks the ones to show (see #onCues).
     */
    private class Union(original: Subtitle, sentences: Subtitle?) : Subtitle {
        private val original = original
        private val eventTimesUs: LongArray =
            if (sentences != null) mergeEventTimes(original, sentences) else eventTimesOf(original)

        override fun getNextEventTimeIndex(timeUs: Long): Int {
            val index = Util.binarySearchCeil(eventTimesUs, timeUs, /* inclusive= */ false, /* stayInBounds= */ false)
            return if (index < eventTimesUs.size) index else C.INDEX_UNSET
        }

        override fun getEventTimeCount(): Int = eventTimesUs.size

        override fun getEventTime(index: Int): Long = eventTimesUs[index]

        override fun getCues(timeUs: Long): List<Cue> = original.getCues(timeUs)

        private companion object {
            fun eventTimesOf(subtitle: Subtitle): LongArray {
                val times = LongArray(subtitle.eventTimeCount)

                for (i in times.indices) {
                    times[i] = subtitle.getEventTime(i)
                }

                return times
            }

            fun mergeEventTimes(first: Subtitle, second: Subtitle): LongArray {
                val firstTimes = eventTimesOf(first)
                val secondTimes = eventTimesOf(second)
                val merged = LongArray(firstTimes.size + secondTimes.size)
                var i = 0
                var j = 0
                var count = 0

                while (i < firstTimes.size || j < secondTimes.size) {
                    val next: Long

                    if (j >= secondTimes.size || (i < firstTimes.size && firstTimes[i] <= secondTimes[j])) {
                        next = firstTimes[i++]
                    } else {
                        next = secondTimes[j++]
                    }

                    if (count == 0 || merged[count - 1] != next) {
                        merged[count++] = next
                    }
                }

                return if (count == merged.size) merged else merged.copyOf(count)
            }
        }
    }

    /**
     * A decoder that transforms whole decoded files (see Transformer): Media3's SimpleSubtitleDecoder
     * has no transformer hook, so the transform happens on its output here.
     */
    private inner class TransformingDecoder(
        private val delegate: SubtitleDecoder,
        private val isWebVtt: Boolean
    ) : SubtitleDecoder {
        private val transformer = Transformer()

        override fun getName(): String = delegate.getName()

        override fun setOutputStartTimeUs(outputStartTimeUs: Long) {
            delegate.setOutputStartTimeUs(outputStartTimeUs)
        }

        @Throws(SubtitleDecoderException::class)
        override fun dequeueInputBuffer(): SubtitleInputBuffer = checkNotNull(delegate.dequeueInputBuffer())

        @Throws(SubtitleDecoderException::class)
        override fun queueInputBuffer(inputBuffer: SubtitleInputBuffer) {
            val data = inputBuffer.data

            if (isWebVtt && data != null) {
                // YouTube's "Style:" block, in the form Media3's parser reads (see SecondSubtitles)
                val duplicate = data.duplicate()
                val bytes = ByteArray(duplicate.remaining())
                duplicate.get(bytes)
                val normalized = SecondSubtitles.normalizeWebVttStyleBlock(bytes)

                if (normalized !== bytes) {
                    inputBuffer.ensureSpaceForWrite(normalized.size)
                    checkNotNull(inputBuffer.data).clear()
                    inputBuffer.data?.put(normalized)
                    inputBuffer.flip()
                }
            }

            delegate.queueInputBuffer(inputBuffer)
        }

        @Throws(SubtitleDecoderException::class)
        override fun dequeueOutputBuffer(): SubtitleOutputBuffer? {
            val outputBuffer = delegate.dequeueOutputBuffer()

            if (outputBuffer != null) {
                // The decoded subtitle itself, not the buffer: the buffer's content becomes the transform of it, which
                // may hand the original back (see Switch) - itself as its own content would loop.
                val decoded = Helpers.getField(outputBuffer, "subtitle") as Subtitle?

                if (decoded != null) {
                    outputBuffer.setContent(outputBuffer.timeUs, transformer.transform(decoded), 0)
                }
            }

            return outputBuffer
        }

        override fun flush() {
            delegate.flush()
        }

        override fun release() {
            delegate.release()
        }

        override fun setPositionUs(positionUs: Long) {
            delegate.setPositionUs(positionUs)
        }
    }

    /**
     * The sentences of a file, as the setting is. Those made last are kept, for the same file decoded again: told by its times, so
     * one sentencer is for one track's file.
     */
    private open inner class Sentencer : Switch.Source {
        // Of the subtitle the sentences are of
        private var eventTimesUs: LongArray? = null
        private var sentences: Subtitle? = null

        override fun isEnabled(): Boolean = isEnabled

        @Synchronized
        override fun getSentences(subtitle: Subtitle): Subtitle? {
            val eventTimesUs = LongArray(subtitle.eventTimeCount)

            for (i in eventTimesUs.indices) {
                eventTimesUs[i] = subtitle.getEventTime(i)
            }

            if (eventTimesUs.contentEquals(this.eventTimesUs)) {
                return sentences
            }

            var sentences: Sentences.Timeline? = null

            try {
                sentences = Sentences.build(subtitle)
                Log.d(
                    TAG,
                    String.format(
                        "%s sentences of %s subtitle events",
                        if (sentences != null) sentences.sentenceCount else 0, eventTimesUs.size
                    )
                )
            } catch (e: RuntimeException) {
                // Shown as they come instead
                Log.e(TAG, "Can't make the sentences", e)
            }

            this.eventTimesUs = eventTimesUs
            this.sentences = sentences

            return sentences
        }
    }

    /**
     * A decoded subtitle file, shown as it is or one sentence at a time, as the setting is when the player looks at it. Used on the
     * playback thread but for #prepare: the decoder calls it before it hands the file on, and a turn of the setting on calls it
     * ahead (see #onDataChange).
     */
    class Switch(subtitle: Subtitle, private val source: Source) : Subtitle {
        interface Source {
            fun isEnabled(): Boolean

            /**
             * @return null when there are none
             */
            fun getSentences(subtitle: Subtitle): Subtitle?
        }

        private val original = subtitle
        private var sentences: Subtitle? = null
        private var isPrepared = false

        @Synchronized
        fun prepare() {
            if (!isPrepared) {
                sentences = source.getSentences(original)
                isPrepared = true
            }
        }

        fun getCurrent(): Subtitle {
            if (!source.isEnabled()) {
                return original
            }

            // Made the first time the setting is on for this file, unless already. Read after it, so whichever thread made them.
            prepare()
            val sentences = sentences

            return sentences ?: original
        }

        override fun getNextEventTimeIndex(timeUs: Long): Int = getCurrent().getNextEventTimeIndex(timeUs)

        override fun getEventTimeCount(): Int = getCurrent().eventTimeCount

        override fun getEventTime(index: Int): Long = getCurrent().getEventTime(index)

        override fun getCues(timeUs: Long): List<Cue> = getCurrent().getCues(timeUs)
    }

    private companion object {
        const val TAG = "SentenceSubtitles"

        /**
         * A video's subtitles, a WebVTT or TTML file (see YouTubeMPDBuilder, YouTubeDashManifestFactory). A live stream's are mp4 segments.
         */
        fun isWholeFile(format: Format): Boolean =
            MimeTypes.TEXT_VTT == format.containerMimeType || MimeTypes.APPLICATION_TTML == format.containerMimeType
    }
}
