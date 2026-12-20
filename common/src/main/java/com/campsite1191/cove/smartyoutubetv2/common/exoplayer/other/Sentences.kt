package com.campsite1191.cove.smartyoutubetv2.common.exoplayer.other

import android.text.Spanned
import androidx.media3.common.C
import androidx.media3.common.text.Cue
import androidx.media3.common.util.Util
import androidx.media3.extractor.text.Subtitle
import java.util.Collections
import java.util.Locale
import java.util.WeakHashMap
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * Subtitles one sentence at a time (see SentenceSubtitles): the sentences of a whole subtitle file, each shown in full from when
 * it starts to be said until the next one starts, or a little after it's said when a pause follows.<br></br>
 * The text is put back together first: YouTube's automatic captions show each line twice (as the bottom line, then as the top one
 * above the next), and overlapping cues show together. The words of automatic captions carry their own times (see WordTimeSpan).
 * Other subtitles only have the times of their lines, so a sentence that starts within a line starts as far into the line's time
 * as it is into its text.<br></br>
 * Automatic captions without punctuation have no sentences to go by: they're cut at the pauses instead. A sentence too long to
 * read at a glance is cut too, at a pause, a comma or near its middle.
 */
object Sentences {
    // About three lines at the default size (a line holds about 44 characters)
    private const val MAX_CHARS = 120

    // The shortest part of a long sentence cut in two
    private const val MIN_PART_CHARS = 20

    // Between the starts of two words: the speaker paused in between
    private const val PAUSE_US = 1_000_000L

    // A sentence isn't shown through this long a silence within it (e.g. music between its words), punctuated or not
    private const val SILENCE_US = 3_000_000L

    // A word ends where the next one starts. Before a pause that's seconds later.
    private const val MAX_WORD_US = 1_000_000L

    // How long a sentence stays once it's said, unless the next one starts sooner
    private const val LINGER_US = 1_500_000L

    // Of a line still shown at the subtitle's last event, which has no end
    private const val LAST_LINE_US = 3_000_000L

    // Punctuated text has a sentence end at least every so many characters, on average
    private const val PUNCTUATED_CHARS = 300
    private const val ENDS = ".!?\u2026"

    // These need no space after them
    private const val WIDE_ENDS = "\u3002\uFF01\uFF1F"
    private const val CLOSERS = "\"'\u201D\u2019\u00BB)]\u300D\u300F"
    private const val OPENERS = "\"'\u201C\u2018\u00AB([\u300C\u300E"
    private const val CLAUSE_ENDS = ",;:\u2014\u2013\u3001\uFF0C\uFF1B\uFF1A"

    // Followed by a name, so by a capital letter as a new sentence is
    private val ABBREVIATIONS: Set<String> = hashSetOf(
        "mr", "mrs", "ms", "dr", "prof", "sr", "jr", "st", "mt", "vs", "lt", "col", "gen", "sgt", "capt", "rev", "hon"
    )

    // The sentence cues made (see #build): Media3's Cue is final, so they're told apart by identity
    // (see SubtitleManager): a sentence cue is shown as it is.
    private val sentenceCues: MutableSet<Cue> =
        Collections.synchronizedSet(Collections.newSetFromMap(WeakHashMap()))

    /**
     * The sentences as a subtitle: each from its start to its end, none at once
     */
    class Timeline internal constructor(
        private val startsUs: LongArray,
        private val endsUs: LongArray,
        private val cues: Array<Cue>
    ) : Subtitle {
        private val eventTimesUs: LongArray

        init {
            // A sentence's end is the next one's start, unless a pause comes between
            val allEventTimesUs = LongArray(startsUs.size * 2)
            var count = 0

            for (i in startsUs.indices) {
                allEventTimesUs[count++] = startsUs[i]

                if (i + 1 == startsUs.size || endsUs[i] < startsUs[i + 1]) {
                    allEventTimesUs[count++] = endsUs[i]
                }
            }

            eventTimesUs = allEventTimesUs.copyOf(count)
        }

        val sentenceCount: Int get() = cues.size

        override fun getNextEventTimeIndex(timeUs: Long): Int {
            val index = Util.binarySearchCeil(eventTimesUs, timeUs, /* inclusive= */ false, /* stayInBounds= */ false)
            return if (index < eventTimesUs.size) index else C.INDEX_UNSET
        }

        override fun getEventTimeCount(): Int = eventTimesUs.size

        override fun getEventTime(index: Int): Long = eventTimesUs[index]

        override fun getCues(timeUs: Long): List<Cue> {
            val index = Util.binarySearchFloor(startsUs, timeUs, /* inclusive= */ true, /* stayInBounds= */ false)

            if (index < 0 || timeUs >= endsUs[index]) {
                return emptyList()
            }

            return listOf(cues[index])
        }
    }

    /**
     * What the subtitle shows between two of its events: its cues' text on one line, with the times of its words
     */
    private class Shown(
        val text: String,
        // Where the words that have their own time start in the text, ascending, and those times
        val wordStarts: IntArray,
        val wordTimesUs: LongArray,
        val startUs: Long,
        val endUs: Long
    )

    /**
     * A run of new text, said from startUs to endUs
     */
    private class Piece(
        val text: String,
        val wordStarts: IntArray,
        val wordTimesUs: LongArray,
        val startUs: Long,
        // Moved on while the text is shown without anything new
        var endUs: Long
    ) {
        fun hasWordTimes(): Boolean = wordStarts.isNotEmpty()

        /**
         * As far into the time as the position is into the text
         */
        fun timeAt(position: Int): Long {
            val length = max(1, text.length)
            return startUs + (endUs - startUs) * max(0, min(position, length)) / length
        }
    }

    @JvmStatic
    fun isSentenceCue(cue: Cue): Boolean = sentenceCues.contains(cue)

    private fun sentenceCue(text: CharSequence): Cue {
        val cue = Cue.Builder().setText(text).build()
        sentenceCues.add(cue)
        return cue
    }

    /**
     * @return null when the subtitle has no text
     */
    @JvmStatic
    fun build(subtitle: Subtitle): Timeline? {
        val pieces = toPieces(readShown(subtitle))
        return if (pieces.isEmpty()) null else Builder(pieces).build()
    }

    private fun readShown(subtitle: Subtitle): List<Shown> {
        val count = subtitle.eventTimeCount
        val timesUs = LongArray(count)
        var distinct = 0

        for (i in 0 until count) {
            val timeUs = subtitle.getEventTime(i)

            // A cue's end is often the next one's start
            if (distinct == 0 || timeUs > timesUs[distinct - 1]) {
                timesUs[distinct++] = timeUs
            }
        }

        val result = ArrayList<Shown>(distinct)

        for (i in 0 until distinct) {
            val endUs = if (i + 1 < distinct) timesUs[i + 1] else timesUs[i] + LAST_LINE_US
            result.add(read(subtitle.getCues(timesUs[i]), timesUs[i], endUs))
        }

        return result
    }

    private fun read(cues: List<Cue>, startUs: Long, endUs: Long): Shown {
        val raw = StringBuilder()
        val wordStarts = ArrayList<Int>()
        val wordTimesUs = ArrayList<Long>()

        for (cue in cues) {
            val text = cue.text

            if (text == null || text.isEmpty()) {
                continue
            }

            if (raw.isNotEmpty()) {
                raw.append(' ')
            }

            val base = raw.length
            raw.append(text)

            if (text is Spanned) {
                for (span in text.getSpans(0, text.length, WordTimeSpan::class.java)) {
                    wordStarts.add(base + text.getSpanStart(span))
                    wordTimesUs.add(span.timeUs)
                }
            }
        }

        // One space between words, none at either end. Where each raw position went:
        val text = StringBuilder(raw.length)
        val positions = IntArray(raw.length + 1)

        for (i in 0 until raw.length) {
            positions[i] = text.length
            val c = raw[i]

            // Manual captions pad their lines with no-break spaces, which within a sentence would show as gaps
            if (Character.isWhitespace(c) || Character.isSpaceChar(c)) {
                if (text.isNotEmpty() && text[text.length - 1] != ' ') {
                    text.append(' ')
                }
            } else {
                text.append(c)
            }
        }

        positions[raw.length] = text.length

        if (text.isNotEmpty() && text[text.length - 1] == ' ') {
            text.setLength(text.length - 1)
        }

        // The spans start at the space before their word, in order of the words, but that's not promised
        val words = Array(wordStarts.size) { i -> longArrayOf(positions[wordStarts[i]].toLong(), wordTimesUs[i]) }

        words.sortWith(Comparator { a, b -> a[0].compareTo(b[0]) })
        val starts = IntArray(words.size)
        val times = LongArray(words.size)
        var count = 0

        for (word in words) {
            val start = word[0].toInt()

            if (start < text.length && (count == 0 || start > starts[count - 1])) {
                starts[count] = start
                times[count] = word[1]
                count++
            }
        }

        return Shown(text.toString(), starts.copyOf(count), times.copyOf(count), startUs, endUs)
    }

    /**
     * The text as said, each part once
     */
    private fun toPieces(shownList: List<Shown>): List<Piece> {
        // Automatic captions: their lines roll on across a long pause too
        var isRolling = false

        for (shown in shownList) {
            if (shown.wordStarts.isNotEmpty()) {
                isRolling = true
                break
            }
        }

        val pieces = ArrayList<Piece>()
        var previous = ""
        var previousNew = ""

        for (shown in shownList) {
            if (shown.text.isEmpty()) {
                if (!isRolling) {
                    // E.g. the same line said again after a while
                    previous = ""
                    previousNew = ""
                }

                continue
            }

            val start = newTextStart(shown.text, previous, previousNew)
            previous = shown.text

            if (start >= shown.text.length) {
                if (pieces.isNotEmpty()) {
                    // Still shown, so still said
                    val last = pieces[pieces.size - 1]
                    last.endUs = max(last.endUs, shown.endUs)
                }

                continue
            }

            val piece = toPiece(shown, start)
            previousNew = piece.text
            pieces.add(piece)
        }

        return pieces
    }

    /**
     * Where the new text starts in what's shown: past the text shown before (automatic captions show the line before above the new
     * one, overlapping cues show the earlier one with the later), or past the part of it that was new. The text's length when
     * nothing in it is new (the earlier of overlapping cues has ended).
     */
    @JvmStatic
    fun newTextStart(text: String, previous: String, previousNew: String): Int {
        if (startsWithWords(text, previous)) {
            return min(text.length, previous.length + 1)
        }

        if (startsWithWords(text, previousNew)) {
            return min(text.length, previousNew.length + 1)
        }

        if (endsWithWords(previous, text)) {
            return text.length
        }

        return 0
    }

    private fun startsWithWords(text: String, prefix: String): Boolean =
        prefix.isNotEmpty() && text.startsWith(prefix) &&
            (text.length == prefix.length || text[prefix.length] == ' ')

    private fun endsWithWords(text: String, suffix: String): Boolean =
        suffix.isNotEmpty() && text.endsWith(suffix) &&
            (text.length == suffix.length || text[text.length - suffix.length - 1] == ' ')

    private fun toPiece(shown: Shown, start: Int): Piece {
        val wordStarts = IntArray(shown.wordStarts.size)
        val wordTimesUs = LongArray(shown.wordTimesUs.size)
        var count = 0

        for (i in shown.wordStarts.indices) {
            // A span starts at the space before its word, which is just before the new text
            if (shown.wordStarts[i] >= start - 1) {
                val wordStart = max(0, shown.wordStarts[i] - start)

                if (count == 0 || wordStart > wordStarts[count - 1]) {
                    wordStarts[count] = wordStart
                    wordTimesUs[count] = shown.wordTimesUs[i]
                    count++
                }
            }
        }

        return Piece(
            shown.text.substring(start), wordStarts.copyOf(count), wordTimesUs.copyOf(count),
            shown.startUs, shown.endUs
        )
    }

    /**
     * The sentences of the pieces put together
     */
    private class Builder(piecesList: List<Piece>) {
        private val pieces = piecesList
        private val offsets = IntArray(pieces.size)
        private val text: String

        init {
            val textBuilder = StringBuilder()

            for (i in piecesList.indices) {
                if (textBuilder.isNotEmpty()) {
                    textBuilder.append(' ')
                }

                offsets[i] = textBuilder.length
                textBuilder.append(piecesList[i].text)
            }

            text = textBuilder.toString()
        }

        fun build(): Timeline {
            val ranges = ArrayList<IntArray>()
            val ends = splitAtEnds(ranges)
            val isPunctuated = ends * PUNCTUATED_CHARS >= text.length
            val parts = ArrayList<IntArray>()

            for (range in ranges) {
                cutAtPauses(range[0], range[1], if (isPunctuated) SILENCE_US else PAUSE_US, parts)
            }

            // Said at once with the one before (the same word's time): shown with it
            val sentences = ArrayList<IntArray>()
            val startsUs = ArrayList<Long>()

            for (part in parts) {
                val startUs = startUsAt(part[0])

                if (sentences.isNotEmpty() && startUs <= startsUs[startsUs.size - 1]) {
                    sentences[sentences.size - 1][1] = part[1]
                    continue
                }

                sentences.add(part)
                startsUs.add(startUs)
            }

            val count = sentences.size
            val starts = LongArray(count)
            val endsUs = LongArray(count)
            val cues = arrayOfNulls<Cue>(count)

            for (i in 0 until count) {
                val sentence = sentences[i]
                starts[i] = startsUs[i]
                var endUs = saidUsAt(sentence[1] - 1) + LINGER_US

                if (i + 1 < count) {
                    endUs = min(endUs, startsUs[i + 1])
                }

                // The next one starts later, so there's room
                endsUs[i] = max(endUs, starts[i] + 1)
                cues[i] = sentenceCue(text.substring(sentence[0], sentence[1]))
            }

            @Suppress("UNCHECKED_CAST")
            return Timeline(starts, endsUs, cues as Array<Cue>)
        }

        /**
         * Cuts the text after each sentence's end: a full stop, a question or exclamation mark, an ellipsis (with any closing quotes
         * or brackets after them) and a space. Not after an abbreviation or an initial, nor before a word in lower case.
         *
         * @return how many ends there were
         */
        private fun splitAtEnds(out: MutableList<IntArray>): Int {
            val length = text.length
            var start = 0
            var ends = 0

            var i = 0
            while (i < length) {
                val c = text[i]
                var isWide = WIDE_ENDS.indexOf(c) >= 0

                if (!isWide && ENDS.indexOf(c) < 0) {
                    i++
                    continue
                }

                val markStart = i
                var isDotsOnly = c == '.' || c == '\u2026'
                var end = i + 1

                // E.g. ?! or ... or a closing quote
                while (end < length) {
                    val next = text[end]

                    if (ENDS.indexOf(next) >= 0 || WIDE_ENDS.indexOf(next) >= 0) {
                        isWide = isWide or (WIDE_ENDS.indexOf(next) >= 0)
                        isDotsOnly = isDotsOnly and (next == '.' || next == '\u2026')
                    } else if (CLOSERS.indexOf(next) < 0) {
                        break
                    }

                    end++
                }

                i = end

                // E.g. 3.5 or youtube.com
                if (!isWide && end < length && text[end] != ' ') {
                    continue
                }

                if (isDotsOnly && (isAbbreviation(markStart) || isLowerCaseNext(end))) {
                    continue
                }

                addTrimmed(start, end, out)
                start = end
                ends++
            }

            addTrimmed(start, length, out)

            return ends
        }

        private fun isAbbreviation(dotPosition: Int): Boolean {
            var start = text.lastIndexOf(' ', dotPosition - 1) + 1

            while (start < dotPosition && OPENERS.indexOf(text[start]) >= 0) {
                start++
            }

            val word = text.substring(start, dotPosition)

            if (word.isEmpty()) {
                return false
            }

            // An initial, or e.g. U.S.
            if ((word.length == 1 && Character.isLetter(word[0])) || word.indexOf('.') >= 0) {
                return true
            }

            return ABBREVIATIONS.contains(word.lowercase(Locale.ROOT))
        }

        private fun isLowerCaseNext(position: Int): Boolean {
            var pos = position
            while (pos < text.length && (text[pos] == ' ' || OPENERS.indexOf(text[pos]) >= 0)) {
                pos++
            }

            return pos < text.length && Character.isLowerCase(text[pos])
        }

        private fun addTrimmed(start: Int, end: Int, out: MutableList<IntArray>) {
            var from = start
            var to = end

            while (from < to && text[from] == ' ') {
                from++
            }

            while (to > from && text[to - 1] == ' ') {
                to--
            }

            if (to > from) {
                out.add(intArrayOf(from, to))
            }
        }

        /**
         * Cuts at each pause at least that long (any pause, in text without punctuation), then as long sentences are
         */
        private fun cutAtPauses(start: Int, end: Int, minPauseUs: Long, out: MutableList<IntArray>) {
            var partStart = start

            for (i in start + 1 until end - 1) {
                if (text[i] == ' ' && pauseUsAt(i) >= minPauseUs) {
                    cutLong(partStart, i, out)
                    partStart = i + 1
                }
            }

            cutLong(partStart, end, out)
        }

        /**
         * Cuts a sentence too long to read at a glance, at the space after the longest pause, else after the comma nearest its
         * middle, else nearest its middle
         */
        private fun cutLong(start: Int, end: Int, out: MutableList<IntArray>) {
            if (end - start <= MAX_CHARS) {
                addTrimmed(start, end, out)
                return
            }

            val middle = (start + end) / 2
            var pauseAt = -1
            var longestPauseUs = PAUSE_US - 1
            var clauseAt = -1
            var anyAt = -1

            for (i in start + MIN_PART_CHARS until end - MIN_PART_CHARS) {
                if (text[i] != ' ') {
                    continue
                }

                val pauseUs = pauseUsAt(i)

                if (pauseUs > longestPauseUs) {
                    longestPauseUs = pauseUs
                    pauseAt = i
                }

                val before = text[i - 1]
                val after = text[i + 1]

                if ((CLAUSE_ENDS.indexOf(before) >= 0 || CLAUSE_ENDS.indexOf(after) >= 0) &&
                    (clauseAt == -1 || abs(i - middle) < abs(clauseAt - middle))
                ) {
                    clauseAt = i
                }

                if (anyAt == -1 || abs(i - middle) < abs(anyAt - middle)) {
                    anyAt = i
                }
            }

            val at = if (pauseAt != -1) pauseAt else if (clauseAt != -1) clauseAt else anyAt

            if (at == -1) {
                // One long word, or text without spaces
                addTrimmed(start, end, out)
                return
            }

            cutLong(start, at, out)
            cutLong(at + 1, end, out)
        }

        /**
         * From the start of the word before the space to the start of the word after it. None within a line whose words have no
         * times of their own: those are only guessed from where in the line they are.
         */
        private fun pauseUsAt(space: Int): Long {
            val piece = pieceAt(space - 1)

            if (piece == pieceAt(space + 1) && !pieces[piece].hasWordTimes()) {
                return 0
            }

            return startUsAt(space + 1) - startUsAt(space - 1)
        }

        /**
         * The piece the position is in: on the space between two, the next one
         */
        private fun pieceAt(position: Int): Int {
            var index = Util.binarySearchFloor(offsets, position, /* inclusive= */ true, /* stayInBounds= */ true)

            if (index + 1 < pieces.size && position >= offsets[index] + pieces[index].text.length) {
                index++
            }

            return index
        }

        /**
         * When the word at the position starts to be said
         */
        private fun startUsAt(position: Int): Long {
            val index = pieceAt(position)
            val piece = pieces[index]
            val inPiece = max(0, position - offsets[index])

            if (piece.hasWordTimes()) {
                val word = Util.binarySearchFloor(piece.wordStarts, inPiece, /* inclusive= */ true, /* stayInBounds= */ false)
                return if (word >= 0) piece.wordTimesUs[word] else piece.startUs
            }

            return piece.timeAt(inPiece)
        }

        /**
         * When the text up to the position (inclusive) has been said
         */
        private fun saidUsAt(position: Int): Long {
            val index = pieceAt(position)
            val piece = pieces[index]
            val inPiece = max(0, position - offsets[index])

            if (piece.hasWordTimes()) {
                val word = Util.binarySearchFloor(piece.wordStarts, inPiece, /* inclusive= */ true, /* stayInBounds= */ false)
                val wordStartUs = if (word >= 0) piece.wordTimesUs[word] else piece.startUs
                val nextWordStartUs = if (word + 1 < piece.wordStarts.size) piece.wordTimesUs[word + 1] else piece.endUs
                return max(wordStartUs, min(nextWordStartUs, wordStartUs + MAX_WORD_US))
            }

            return piece.timeAt(inPiece + 1)
        }
    }
}
