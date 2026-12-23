package com.campsite1191.cove.playback.exoplayer

import android.net.Uri
import androidx.media3.common.C
import androidx.media3.common.DataReader
import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import androidx.media3.common.text.Cue
import androidx.media3.common.util.ParsableByteArray
import androidx.media3.datasource.ByteArrayDataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.exoplayer.source.chunk.ChunkExtractor
import androidx.media3.exoplayer.text.SubtitleDecoderFactory
import androidx.media3.extractor.DefaultExtractorInput
import androidx.media3.extractor.Extractor
import androidx.media3.extractor.ExtractorInput
import androidx.media3.extractor.PositionHolder
import androidx.media3.extractor.TrackOutput
import androidx.media3.extractor.mp4.FragmentedMp4Extractor
import androidx.media3.extractor.text.SubtitleDecoder
import androidx.media3.extractor.text.SubtitleInputBuffer
import androidx.media3.extractor.text.SubtitleOutputBuffer
import com.campsite1191.cove.media.sabr.chunk.ChunkExtractorWrapper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayOutputStream
import java.io.EOFException
import java.nio.charset.Charset

/**
 * A live stream's caption segment (itag 387) is an mp4 whose sample entry says tx3g, its one sample a WebVTT document with cue
 * times relative to the segment, said to be a byte longer than it is and not a sync sample (issue yuliskov/SmartTube#5681). Built
 * here as YouTube serves it, minus the emsg.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31])
class LiveCaptionChunkTest {
    @Test
    fun captionSample_isDecodedAsWebVtt_atTheSegmentsTime() {
        val output = extract(textManifestFormat(MimeTypes.TEXT_VTT))

        assertEquals(MimeTypes.TEXT_VTT, output.trackFormat.sampleMimeType)
        assertEquals(Format.OFFSET_SAMPLE_RELATIVE, output.trackFormat.subsampleOffsetUs)
        assertEquals(".en.eEY6OEpapPo", output.trackFormat.id)
        assertEquals("english", output.trackFormat.language)
        assertEquals(SEGMENT_START_US, output.sampleTimeUs)
        // The whole document, cut where the mdat ends though the mp4 says it's a byte longer
        assertEquals(WEBVTT, String(output.sample!!, UTF_8))
        // Kept by a sample queue, which drops everything before the first sync sample
        assertEquals(C.BUFFER_FLAG_KEY_FRAME, output.sampleFlags and C.BUFFER_FLAG_KEY_FRAME)

        val subtitle = decode(output)

        // Cue times are the segment's plus the document's
        assertEquals(SEGMENT_START_US, subtitle.getEventTime(0))
        assertEquals(SEGMENT_START_US + 5_000_000, subtitle.getEventTime(subtitle.getEventTimeCount() - 1))
        assertEquals("REPORTING FROM BANGOR", text(subtitle.getCues(SEGMENT_START_US + 1_000_000)))
        assertEquals("MAINE", text(subtitle.getCues(SEGMENT_START_US + 3_000_000)))
    }

    @Test
    fun tx3gTrack_staysTx3g_unlessTheManifestSaysWebVtt() {
        assertEquals(
            MimeTypes.APPLICATION_TX3G,
            extract(textManifestFormat(MimeTypes.APPLICATION_TX3G)).trackFormat.sampleMimeType
        )
        assertEquals(MimeTypes.APPLICATION_TX3G, extract(null).trackFormat.sampleMimeType)
    }

    private fun textManifestFormat(sampleMimeType: String): Format =
        Format.Builder()
            .setId(".en.eEY6OEpapPo")
            .setContainerMimeType(MimeTypes.APPLICATION_MP4)
            .setSampleMimeType(sampleMimeType)
            .setRoleFlags(C.ROLE_FLAG_SUBTITLE)
            .setLanguage("English")
            .build()

    private fun extract(manifestFormat: Format?): Output {
        val segment = captionSegment()
        val extractor: Extractor = FragmentedMp4Extractor(0)
        val wrapper = ChunkExtractorWrapper(extractor, C.TRACK_TYPE_TEXT, manifestFormat)
        val output = Output()
        wrapper.init(ChunkExtractor.TrackOutputProvider { _, _ -> output }, C.TIME_UNSET, C.TIME_UNSET)

        val dataSource = ByteArrayDataSource(segment)
        dataSource.open(DataSpec(Uri.EMPTY))
        val input: ExtractorInput = DefaultExtractorInput(dataSource, 0L, segment.size.toLong())
        val positionHolder = PositionHolder()

        while (extractor.read(input, positionHolder) == Extractor.RESULT_CONTINUE) {
            // Reads the segment through
        }

        assertNotNull("no sample", output.sample)

        return output
    }

    private fun decode(output: Output): SubtitleOutputBuffer {
        val decoder: SubtitleDecoder = SubtitleDecoderFactory.DEFAULT.createDecoder(output.trackFormat)
        val sample = output.sample!!

        try {
            val input: SubtitleInputBuffer = decoder.dequeueInputBuffer()!!
            input.ensureSpaceForWrite(sample.size)
            input.data!!.put(sample)
            input.timeUs = output.sampleTimeUs
            input.subsampleOffsetUs = output.trackFormat.subsampleOffsetUs // as TextRenderer sets it
            input.flip()
            decoder.queueInputBuffer(input)

            repeat(200) {
                val result = decoder.dequeueOutputBuffer()

                if (result != null) {
                    return result
                }

                Thread.sleep(10)
            }

            throw AssertionError("not decoded")
        } finally {
            decoder.release()
        }
    }

    private fun text(cues: List<Cue>): String {
        assertEquals(1, cues.size)
        return cues[0].text.toString()
    }

    /**
     * ftyp, moov (one text track, tx3g sample entry), moof (one sample at SEGMENT_START_US), mdat (the WebVTT document)
     */
    private fun captionSegment(): ByteArray {
        val sample = WEBVTT.toByteArray(UTF_8)

        val moov = box(
            "moov",
            fullBox("mvhd", 0, 0, ints(0, 0, TIMESCALE, 0, 0x00010000), shorts(0x0100), zeros(10), matrix(), zeros(24), ints(2)),
            box("mvex", fullBox("trex", 0, 0, ints(1, 1, 0, 0, 0))),
            box(
                "trak",
                fullBox("tkhd", 0, 7, ints(0, 0, 1, 0, 0), zeros(8), zeros(8), matrix(), ints(0, 0)),
                box(
                    "mdia",
                    fullBox("mdhd", 0, 0, ints(0, 0, TIMESCALE, 0), shorts(0x15C7, 0)), // "eng"
                    fullBox("hdlr", 0, 0, ints(0), ascii("text"), zeros(12), zeros(1)),
                    box(
                        "minf",
                        fullBox("nmhd", 0, 0),
                        box("dinf", fullBox("dref", 0, 0, ints(1), fullBox("url ", 0, 1))),
                        box(
                            "stbl",
                            fullBox("stsd", 0, 0, ints(1), box("tx3g", zeros(6), shorts(1), zeros(30))),
                            fullBox("stts", 0, 0, ints(0)),
                            fullBox("stsc", 0, 0, ints(0)),
                            fullBox("stco", 0, 0, ints(0)),
                            fullBox("stsz", 0, 0, ints(0, 0))
                        )
                    )
                )
            )
        )

        val baseMediaDecodeTime = SEGMENT_START_US * TIMESCALE / C.MICROS_PER_SECOND
        val moofSize = 8 + 16 + (8 + 32 + 20 + 20)
        val moof = box(
            "moof",
            fullBox("mfhd", 0, 0, ints(1)),
            box(
                "traf",
                // As YouTube's: base is moof, sample description index, default duration, size and flags. The size is a byte
                // more than the mdat holds, the flags say it isn't a sync sample.
                fullBox("tfhd", 0, 0x02003a, ints(1, 1, 5 * TIMESCALE, sample.size + 1, 0x00010000)),
                fullBox("tfdt", 1, 0, longs(baseMediaDecodeTime)),
                fullBox("trun", 0, 0x000001, ints(1, moofSize + 8)) // data offset
            )
        )
        assertEquals(moofSize, moof.size)

        return concat(box("ftyp", ascii("iso6"), ints(0), ascii("iso6"), ascii("dash")), moov, moof, box("mdat", sample))
    }

    private fun box(type: String, vararg payload: ByteArray): ByteArray {
        val body = concat(*payload)
        return concat(ints(8 + body.size), ascii(type), body)
    }

    private fun fullBox(type: String, version: Int, flags: Int, vararg payload: ByteArray): ByteArray =
        box(type, concat(ints((version shl 24) or flags), concat(*payload)))

    private fun matrix(): ByteArray = ints(0x00010000, 0, 0, 0, 0x00010000, 0, 0, 0, 0x40000000)

    private fun ints(vararg values: Int): ByteArray {
        val out = ByteArrayOutputStream()

        for (value in values) {
            out.write(value ushr 24)
            out.write(value ushr 16)
            out.write(value ushr 8)
            out.write(value)
        }

        return out.toByteArray()
    }

    private fun longs(value: Long): ByteArray = concat(ints((value ushr 32).toInt()), ints(value.toInt()))

    private fun shorts(vararg values: Int): ByteArray {
        val out = ByteArrayOutputStream()

        for (value in values) {
            out.write(value ushr 8)
            out.write(value)
        }

        return out.toByteArray()
    }

    private fun zeros(count: Int): ByteArray = ByteArray(count)

    private fun ascii(text: String): ByteArray = text.toByteArray(UTF_8)

    private fun concat(vararg parts: ByteArray): ByteArray {
        val out = ByteArrayOutputStream()

        for (part in parts) {
            out.write(part, 0, part.size)
        }

        return out.toByteArray()
    }

    private class Output : TrackOutput {
        lateinit var trackFormat: Format
        private val pending = ByteArrayOutputStream()
        var sample: ByteArray? = null
        var sampleTimeUs = C.TIME_UNSET
        var sampleFlags = 0

        override fun format(format: Format) {
            trackFormat = format
        }

        override fun sampleData(input: DataReader, length: Int, allowEndOfInput: Boolean, sampleDataPart: Int): Int {
            val buffer = ByteArray(length)
            val read = input.read(buffer, 0, length)

            if (read == C.RESULT_END_OF_INPUT) {
                if (allowEndOfInput) {
                    return read
                }

                throw EOFException() // as a sample queue does
            }

            pending.write(buffer, 0, read)

            return read
        }

        override fun sampleData(data: ParsableByteArray, length: Int, sampleDataPart: Int) {
            if (sampleDataPart != TrackOutput.SAMPLE_DATA_PART_MAIN) {
                data.skipBytes(length)
                return
            }

            val buffer = ByteArray(length)
            data.readBytes(buffer, 0, length)
            pending.write(buffer, 0, length)
        }

        override fun sampleMetadata(timeUs: Long, flags: Int, size: Int, offset: Int, cryptoData: TrackOutput.CryptoData?) {
            val all = pending.toByteArray()
            val sample = ByteArray(size)
            all.copyInto(sample, 0, all.size - size - offset, all.size - offset)
            this.sample = sample
            sampleFlags = flags
            sampleTimeUs = timeUs
            pending.reset()
        }
    }

    private companion object {
        private val UTF_8: Charset = Charsets.UTF_8
        private const val TIMESCALE = 90_000
        private const val SEGMENT_START_US = 45_150_000_000L // 12.5 hours into the stream
        private val WEBVTT =
            "WEBVTT\nX-TIMESTAMP-MAP=LOCAL:00:00.000,MPEGTS:4066374311\nKind: captions\n\n" +
                "00:00:00.000 --> 00:00:02.000 align:start position:0% line:68%\nREPORTING FROM BANGOR\n\n" +
                "00:00:02.000 --> 00:00:05.000 align:start position:0% line:68%\nMAINE\n\n"
    }
}
