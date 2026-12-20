package com.campsite1191.cove.smartyoutubetv2.common.exoplayer.other

import androidx.annotation.VisibleForTesting
import androidx.media3.common.C
import androidx.media3.common.text.Cue
import androidx.media3.common.util.Util
import androidx.media3.extractor.text.Subtitle
import java.util.Collections
import java.util.regex.Pattern
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/**
 * A translation of the first subtitles, put in step with them (see SecondSubtitles). YouTube's translation of a caption track keeps
 * its times but not its lines: it translates the text as a whole and pours it back over the cues, so a cue holds the end of one
 * line and the start of the next ("et ne te ferai jamais de mal ♪ ♪ Je ne" under "Never gonna tell a lie and hurt you").<br></br>
 * Both are cut into units, the lines between music notes of a song or else sentences, the units paired by their lengths (Gale and
 * Church, 1993: a translation's sentence is about as long as its original, give or take), and each translated unit shown while the
 * first shows its original, spread over the first's cues when it's long.<br></br>
 * Measured on 20 videos (2026-12-14): songs showed a complete matching line 87% of the time as YouTube gave them, 99% aligned
 * (Arabic 63% to 99.5%, Armenian 73% to 94%); talks ended a sentence with the original 85-92% of the time, 99.8% aligned.
 * Unpunctuated automatic captions have no sentences to go by: those are left as YouTube gave them.<br></br>
 * A video's own captions in another language are only shifted, when they're off by one time (see #shift).
 */
object SubtitleAligner {
    private const val NOTE = "\u266a"

    // Sentence ends, also Chinese and Japanese, Armenian's full stop, Arabic's question mark and full stop
    private const val ENDS = ".!?\u2026\u3002\uff01\uff1f\u0589\u061f\u06d4"
    private val SENTENCE_SPLIT: Pattern =
        Pattern.compile("(?<=[" + Pattern.quote(ENDS) + "])[\"\u201d\u00bb')\\]]*\\s+")
    private val WORD: Pattern = Pattern.compile("[\\p{L}\\p{N}]")
    private val LINE_BREAK: Pattern = Pattern.compile("\\s*\n\\s*")

    // The moment of the line before alone between two rolling cues of automatic captions (10 ms)
    private const val ROLL_GAP_US = 20_000L

    // A song: at least so many music notes
    private const val MIN_NOTES = 4

    // Fewer units than a quarter of the cues: unpunctuated, nothing to go by
    private const val MIN_CUES_PER_UNIT = 4

    // A longer group is spread over the first's cues it spans
    @JvmField
    @VisibleForTesting
    val SPREAD_CHARS = 80

    // The pairings the alignment allows, and how unlikely each is (-log of its share in Gale and Church's data)
    private val STEPS = arrayOf(
        intArrayOf(1, 1), intArrayOf(1, 0), intArrayOf(0, 1), intArrayOf(2, 1), intArrayOf(1, 2), intArrayOf(2, 2)
    )
    private val PRIORS = doubleArrayOf(0.0, 4.6, 4.6, 2.3, 2.3, 3.0)

    // The variance of a translation's length per character of the original (Gale and Church)
    private const val VARIANCE = 6.8

    // How far from the diagonal the alignment looks: at least, and at most (a 3 hour talk's 6000 sentences, 3.6 MB of steps)
    private const val MIN_BAND = 40
    private const val MAX_BAND = 300

    // A video's own captions off from the first by one time: one shift starts at least this share of the first's cues with one of
    // theirs, under the other share as they came (measured on 139 pairs: 4 off, TED's 8.5 s, none taken for off wrongly)
    private const val SHIFTED_SHARE = 0.7
    private const val IN_STEP_SHARE = 0.5

    // Two cues start together this close. Shifts are looked for by the step, as far as the most.
    private const val TOGETHER_US = 300_000L
    private const val SHIFT_STEP_US = 100_000L
    private const val MAX_SHIFT_US = 60_000_000L

    /**
     * The translation in step with the first subtitles, null when they can't be put in step (then the translation is shown as it
     * came)
     *
     * @param first the first subtitles' file
     * @param translation their translation's file
     * @param firstRolls the first are automatic captions in WebVTT: each cue repeats the line before (see SubtitleManager.Lane)
     */
    @JvmStatic
    fun align(first: Subtitle, translation: Subtitle, firstRolls: Boolean): Subtitle? {
        val a = segments(first, firstRolls)
        val b = segments(translation, false)

        if (a.isEmpty() || b.isEmpty()) {
            return null
        }

        val textA = Text(a)
        val textB = Text(b)
        val byNotes = count(textA.text, NOTE) >= MIN_NOTES && count(textB.text, NOTE) >= MIN_NOTES
        val unitsA = units(textA.text, byNotes)
        val unitsB = units(textB.text, byNotes)

        if (unitsA.size < 2 || unitsB.size < 2 || unitsA.size * MIN_CUES_PER_UNIT < a.size) {
            return null
        }

        val groups = pair(lengths(unitsA), lengths(unitsB)) ?: return null

        val result = ArrayList<Segment>()

        for (group in groups) {
            val ia = group[0]
            val ib = group[1]

            if (ia.isEmpty() || ib.isEmpty()) {
                continue
            }

            val text = StringBuilder()

            for (j in ib) {
                val unit = textB.text.substring(unitsB[j][0], unitsB[j][1])

                if (text.isNotEmpty()) {
                    text.append(' ')
                }

                text.append(if (byNotes) "$NOTE $unit $NOTE" else unit)
            }

            val from = textA.segmentAt(unitsA[ia[0]][0])
            val to = textA.segmentAt(unitsA[ia[ia.size - 1]][1] - 1)
            show(result, a.subList(from, to + 1), text.toString())
        }

        return if (result.isEmpty()) null else Timeline(result)
    }

    /**
     * The video's own captions in another language, shifted into step with the first when they're off from them by one time (the
     * translations of some TED talks start 8.5 s early). Their cues stay as their translators made them: re-paired by length like
     * a translation, a sentence of another length lands under the wrong original, and a language that doesn't end its sentences
     * with stops (Japanese, Chinese) has none to pair. Null when they're in step, or off by no one time.
     *
     * @param first the first subtitles' file
     * @param second the video's own captions in another language
     * @param firstRolls the first are automatic captions in WebVTT (see #align)
     */
    @JvmStatic
    fun shift(first: Subtitle, second: Subtitle, firstRolls: Boolean): Subtitle? {
        val a = starts(segments(first, firstRolls))
        val b = starts(segments(second, false))

        if (a.isEmpty() || b.isEmpty() || together(a, b, 0) >= IN_STEP_SHARE * a.size) {
            return null
        }

        // The differences between their starts, by step: the shift most of them agree on
        val steps = (MAX_SHIFT_US / SHIFT_STEP_US).toInt()
        val counts = IntArray(2 * steps + 1)
        var from = 0

        for (start in a) {
            while (from < b.size && b[from] < start - MAX_SHIFT_US) {
                from++
            }

            var j = from
            while (j < b.size && b[j] <= start + MAX_SHIFT_US) {
                counts[Math.round((b[j] - start).toDouble() / SHIFT_STEP_US).toInt() + steps]++
                j++
            }
        }

        val near = (TOGETHER_US / SHIFT_STEP_US).toInt()
        var bestStep = 0
        var bestCount = -1

        for (k in counts.indices) {
            var count = 0

            for (w in max(0, k - near)..min(counts.size - 1, k + near)) {
                count += counts[w]
            }

            // Of windows as full, the one around the most differences of a step: exact times all differ by the same
            if (count > bestCount || count == bestCount && counts[k] > counts[bestStep]) {
                bestCount = count
                bestStep = k
            }
        }

        // The shift: the middle of the differences in the window, each start's nearest
        val centerUs = (bestStep - steps) * SHIFT_STEP_US
        val reachUs = near * SHIFT_STEP_US + SHIFT_STEP_US / 2
        val differences = LongArray(a.size)
        var found = 0

        for (start in a) {
            val index = Util.binarySearchCeil(b, start + centerUs - reachUs, /* inclusive= */ true, /* stayInBounds= */ false)
            var nearest = Long.MAX_VALUE

            var j = index
            while (j < b.size && b[j] <= start + centerUs + reachUs) {
                val difference = b[j] - start

                if (nearest == Long.MAX_VALUE || abs(difference - centerUs) < abs(nearest - centerUs)) {
                    nearest = difference
                }
                j++
            }

            if (nearest != Long.MAX_VALUE) {
                differences[found++] = nearest
            }
        }

        if (found == 0) {
            return null
        }

        java.util.Arrays.sort(differences, 0, found)
        val shiftUs = differences[found / 2]

        return if (together(a, b, shiftUs) >= SHIFTED_SHARE * a.size) Shifted(second, -shiftUs) else null
    }

    private fun starts(segments: List<Segment>): LongArray {
        val result = LongArray(segments.size)

        for (i in result.indices) {
            result[i] = segments[i].startUs
        }

        return result
    }

    /**
     * How many of the starts a have one of b with them, b shifted back by shiftUs
     */
    private fun together(a: LongArray, b: LongArray, shiftUs: Long): Int {
        var result = 0

        for (start in a) {
            val index = Util.binarySearchCeil(b, start + shiftUs - TOGETHER_US, /* inclusive= */ true, /* stayInBounds= */ false)

            if (index < b.size && b[index] <= start + shiftUs + TOGETHER_US) {
                result++
            }
        }

        return result
    }

    /**
     * The text over the cues: the whole of it over all of them, or a long one spread over them by their share of the first's text
     */
    private fun show(out: MutableList<Segment>, span: List<Segment>, text: String) {
        if (text.length <= SPREAD_CHARS || span.size < 2) {
            out.add(Segment(span[0].startUs, span[span.size - 1].endUs, text))
            return
        }

        val words = text.split(" ")
        var total = 0

        for (segment in span) {
            total += max(1, segment.text.length)
        }

        var done = 0
        var share = 0

        for (i in span.indices) {
            val segment = span[i]
            share += max(1, segment.text.length)
            val upTo = if (i == span.size - 1) {
                words.size
            } else {
                max(done, Math.round(share.toFloat() / total * words.size))
            }

            if (upTo > done) {
                out.add(Segment(segment.startUs, segment.endUs, join(words, done, upTo)))
                done = upTo
            }
        }
    }

    /**
     * What the subtitle shows between each two of its events, in order. Automatic captions that roll show each line once: a cue
     * is the line before (its lines are joined, see WebvttCueParser) then the new one, and a moment of the line before alone
     * comes between them.
     */
    @JvmStatic
    @VisibleForTesting
    fun segments(subtitle: Subtitle, rolls: Boolean): List<Segment> {
        val result = ArrayList<Segment>()
        var previousNew: String? = null
        val count = subtitle.eventTimeCount

        for (i in 0 until count - 1) {
            val startUs = subtitle.getEventTime(i)
            val endUs = subtitle.getEventTime(i + 1)

            // A time is there once for each cue that starts or ends at it
            if (endUs <= startUs) {
                continue
            }

            val builder = StringBuilder()

            for (cue in subtitle.getCues(startUs)) {
                val cueText = cue.text

                if (cueText != null) {
                    for (line in LINE_BREAK.split(cueText.toString().trim())) {
                        if (line.isNotEmpty()) {
                            builder.append(if (builder.isNotEmpty()) " " else "").append(line)
                        }
                    }
                }
            }

            var text = builder.toString()

            if (text.isEmpty()) {
                continue
            }

            if (rolls) {
                if (endUs - startUs <= ROLL_GAP_US) {
                    continue
                }

                val previous = previousNew
                if (previous != null && text.startsWith(previous)) {
                    text = text.substring(previous.length).trim()
                }

                if (text.isEmpty()) {
                    continue
                }

                previousNew = text
            }

            val previous = if (result.isEmpty()) null else result[result.size - 1]

            // A cue's text shown on, while another starts or ends beside it
            if (previous != null && previous.endUs == startUs && previous.text == text) {
                result[result.size - 1] = Segment(previous.startUs, endUs, text)
            } else {
                result.add(Segment(startUs, endUs, text))
            }
        }

        return result
    }

    /**
     * The units' character ranges: the lines between music notes, or the sentences
     */
    @JvmStatic
    @VisibleForTesting
    fun units(text: String, byNotes: Boolean): List<IntArray> {
        val result = ArrayList<IntArray>()

        if (byNotes) {
            var start = 0

            while (start <= text.length) {
                var end = text.indexOf(NOTE, start)
                end = if (end < 0) text.length else end
                addUnit(result, text, start, end)
                start = end + NOTE.length
            }
        } else {
            val matcher = SENTENCE_SPLIT.matcher(text)
            var start = 0

            while (matcher.find()) {
                addUnit(result, text, start, matcher.start())
                start = matcher.end()
            }

            addUnit(result, text, start, text.length)
        }

        return result
    }

    private fun addUnit(units: MutableList<IntArray>, text: String, startParam: Int, endParam: Int) {
        var start = startParam
        var end = endParam

        while (start < end && Character.isWhitespace(text[start])) {
            start++
        }

        while (end > start && Character.isWhitespace(text[end - 1])) {
            end--
        }

        // Only words: not a note, a space or a dash alone
        if (end > start && WORD.matcher(text.substring(start, end)).find()) {
            units.add(intArrayOf(start, end))
        }
    }

    private fun lengths(units: List<IntArray>): IntArray {
        val result = IntArray(units.size)

        for (i in result.indices) {
            result[i] = units[i][1] - units[i][0]
        }

        return result
    }

    /**
     * The units paired by their lengths (Gale and Church): groups of the original's units and the translation's, in order. Looked
     * for near the diagonal only, and with three rows of costs, so a long video's thousands of sentences take little time and
     * memory. Null when the alignment leaves the band (counts too far apart).
     */
    @JvmStatic
    @VisibleForTesting
    fun pair(a: IntArray, b: IntArray): List<Array<IntArray>>? {
        val n = a.size
        val m = b.size
        var totalA = 0L
        var totalB = 0L

        for (x in a) {
            totalA += x
        }

        for (x in b) {
            totalB += x
        }

        val ratio = max(1, totalB).toDouble() / max(1, totalA)
        val band = min(MAX_BAND, max(MIN_BAND, abs(n - m) + max(n, m) / 10))
        val width = 2 * band + 1
        // Of rows i, i - 1 and i - 2, by i % 3: a step goes back two rows at most
        val costs = Array(3) { DoubleArray(width) }
        val steps = Array(n + 1) { ByteArray(width) }

        for (i in 0..n) {
            val row = costs[i % 3]
            row.fill(Double.POSITIVE_INFINITY)
            val center = diagonal(i, n, m)

            for (j in max(0, center - band)..min(m, center + band)) {
                val col = j - center + band

                if (i == 0 && j == 0) {
                    row[col] = 0.0
                    continue
                }

                var best = Double.POSITIVE_INFINITY
                var bestStep = -1

                for (s in STEPS.indices) {
                    val pi = i - STEPS[s][0]
                    val pj = j - STEPS[s][1]

                    if (pi < 0 || pj < 0) {
                        continue
                    }

                    val pc = column(pi, pj, n, m, band)

                    if (pc < 0) {
                        continue
                    }

                    val previous = costs[pi % 3][pc]

                    if (previous == Double.POSITIVE_INFINITY) {
                        continue
                    }

                    val cost = previous + PRIORS[s] + match(sum(a, pi, STEPS[s][0]), sum(b, pj, STEPS[s][1]), ratio)

                    if (cost < best) {
                        best = cost
                        bestStep = s
                    }
                }

                row[col] = best
                steps[i][col] = bestStep.toByte()
            }
        }

        val end = column(n, m, n, m, band)

        if (end < 0 || costs[n % 3][end] == Double.POSITIVE_INFINITY) {
            return null
        }

        val groups = ArrayList<Array<IntArray>>()
        var i = n
        var j = m

        while (i > 0 || j > 0) {
            val s = steps[i][column(i, j, n, m, band)].toInt()
            val di = STEPS[s][0]
            val dj = STEPS[s][1]
            groups.add(arrayOf(range(i - di, i), range(j - dj, j)))
            i -= di
            j -= dj
        }

        groups.reverse()

        return groups
    }

    /**
     * How unlikely a translation of length lengthB is for an original of length lengthA (Gale and Church)
     */
    private fun match(lengthA: Int, lengthB: Int, ratio: Double): Double {
        if (lengthA == 0 && lengthB == 0) {
            return 0.0
        }

        val mean = max(1.0, (lengthA + lengthB / ratio) / 2)
        val delta = (lengthB - lengthA * ratio) / sqrt(mean * VARIANCE)

        return delta * delta / 2
    }

    private fun diagonal(i: Int, n: Int, m: Int): Int = if (n == 0) 0 else (i.toLong() * m / n).toInt()

    /**
     * The column of (i, j) in its row of the band, -1 outside it
     */
    private fun column(i: Int, j: Int, n: Int, m: Int, band: Int): Int {
        val col = j - diagonal(i, n, m) + band
        return if (col >= 0 && col <= 2 * band) col else -1
    }

    private fun sum(values: IntArray, from: Int, count: Int): Int {
        var result = 0

        for (k in from until from + count) {
            result += values[k]
        }

        return result
    }

    private fun range(from: Int, to: Int): IntArray {
        val result = IntArray(to - from)

        for (k in result.indices) {
            result[k] = from + k
        }

        return result
    }

    private fun count(text: String, part: String): Int {
        var result = 0

        var i = text.indexOf(part)
        while (i >= 0) {
            result++
            i = text.indexOf(part, i + part.length)
        }

        return result
    }

    private fun join(parts: List<String>, from: Int, to: Int): String {
        val result = StringBuilder()

        for (k in from until to) {
            if (result.isNotEmpty()) {
                result.append(' ')
            }

            result.append(parts[k])
        }

        return result.toString()
    }

    /**
     * A text shown from one time to another
     */
    @VisibleForTesting
    class Segment(
        @JvmField val startUs: Long,
        @JvmField val endUs: Long,
        @JvmField val text: String
    )

    /**
     * The segments' text in one, with where each one's text starts
     */
    private class Text(segments: List<Segment>) {
        val text: String
        val starts = IntArray(segments.size)

        init {
            val builder = StringBuilder()

            for (i in segments.indices) {
                if (builder.isNotEmpty()) {
                    builder.append(' ')
                }

                starts[i] = builder.length
                builder.append(segments[i].text)
            }

            text = builder.toString()
        }

        /**
         * The segment the character is in
         */
        fun segmentAt(index: Int): Int {
            val found = java.util.Arrays.binarySearch(starts, index)
            return if (found >= 0) found else max(0, -found - 2)
        }
    }

    /**
     * Segments as a subtitle: those at a time shown together, in order
     */
    @VisibleForTesting
    class Timeline(segmentsList: List<Segment>) : Subtitle {
        private val segments = segmentsList
        private val eventTimesUs: LongArray

        init {
            val times = LongArray(segmentsList.size * 2)

            for (i in segmentsList.indices) {
                times[2 * i] = segmentsList[i].startUs
                times[2 * i + 1] = segmentsList[i].endUs
            }

            times.sort()
            var count = 0

            for (i in times.indices) {
                if (count == 0 || times[i] != times[count - 1]) {
                    times[count++] = times[i]
                }
            }

            eventTimesUs = times.copyOf(count)
        }

        override fun getNextEventTimeIndex(timeUs: Long): Int {
            val index = Util.binarySearchCeil(eventTimesUs, timeUs, /* inclusive= */ false, /* stayInBounds= */ false)
            return if (index < eventTimesUs.size) index else C.INDEX_UNSET
        }

        override fun getEventTimeCount(): Int = eventTimesUs.size

        override fun getEventTime(index: Int): Long = eventTimesUs[index]

        override fun getCues(timeUs: Long): List<Cue> {
            var text: StringBuilder? = null

            for (segment in segments) {
                if (segment.startUs <= timeUs && timeUs < segment.endUs) {
                    val current = text
                    text = if (current == null) {
                        StringBuilder(segment.text)
                    } else {
                        current.append('\n').append(segment.text)
                    }
                }
            }

            return if (text == null) {
                Collections.emptyList()
            } else {
                Collections.singletonList(Cue.Builder().setText(text.toString()).build())
            }
        }
    }

    /**
     * A subtitle shown so much later, earlier when it's negative
     */
    private class Shifted(subtitle: Subtitle, private val byUs: Long) : Subtitle {
        private val subtitle = subtitle

        override fun getNextEventTimeIndex(timeUs: Long): Int = subtitle.getNextEventTimeIndex(timeUs - byUs)

        override fun getEventTimeCount(): Int = subtitle.eventTimeCount

        override fun getEventTime(index: Int): Long = subtitle.getEventTime(index) + byUs

        override fun getCues(timeUs: Long): List<Cue> = subtitle.getCues(timeUs - byUs)
    }
}
