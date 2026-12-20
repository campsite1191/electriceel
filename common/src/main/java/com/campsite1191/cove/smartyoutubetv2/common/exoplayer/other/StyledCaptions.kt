package com.campsite1191.cove.smartyoutubetv2.common.exoplayer.other

import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.TextUtils
import android.text.style.BackgroundColorSpan
import android.text.style.ForegroundColorSpan
import android.text.style.StrikethroughSpan
import android.text.style.StyleSpan
import android.text.style.UnderlineSpan
import androidx.media3.common.text.Cue
import androidx.media3.extractor.text.Subtitle
import java.util.regex.Pattern

/**
 * Captions in the colors, italics and places their author gave them (see CaptionStylesData, issue #95). YouTube's WebVTT has them:
 * a color per speaker (e.g. Tom Scott's videos), italics for a narrator, lines at the top of the screen while something's shown at
 * its bottom.<br></br>
 * Of a cue's place only its line at the top is kept. YouTube's WebVTT also puts most cues off the middle, by what it says of their
 * position and size, while its own player shows them in the middle: all at the bottom stay where the subtitle position setting
 * puts them.
 */
object StyledCaptions {
    private val LINE_BREAK: Pattern = Pattern.compile("\\s*\n\\s*")

    // The decoded file of the text track shown, or the last one: written on the decoder's thread (see SentenceSubtitles)
    @Volatile
    private var trackStyled = false

    /**
     * A new text track is about to be decoded
     */
    @JvmStatic
    fun onTrackChanged() {
        trackStyled = false
    }

    /**
     * A whole subtitle file was decoded (see SentenceSubtitles): it's decoded again after each seek
     */
    @JvmStatic
    fun onFileDecoded(subtitle: Subtitle) {
        trackStyled = isStyled(subtitle)
    }

    /**
     * Whether the text track decoded last has them. Read with the subtitles shown or not.
     */
    @JvmStatic
    fun isTrackStyled(): Boolean = trackStyled

    @JvmStatic
    fun isStyled(subtitle: Subtitle): Boolean {
        for (i in 0 until subtitle.eventTimeCount) {
            for (cue in subtitle.getCues(subtitle.getEventTime(i))) {
                if (isStyled(cue)) {
                    return true
                }
            }
        }

        return false
    }

    /**
     * Only WebVTT's: YouTube's TTML gives every cue its own default, white on black. One without text (e.g. an mp4 cue box without
     * its payload) has nothing to show.
     */
    @JvmStatic
    fun isStyled(cue: Cue): Boolean {
        // Media3's WebVTT cues are plain Cues: a TTML cue carries no author styles, so plain text
        // with a style or a top place is a WebVTT cue's all the same.
        val text = cue.text
        return text != null && (isAtTop(cue) || hasStyle(text))
    }

    @JvmStatic
    fun containsStyled(cues: List<Cue>): Boolean {
        for (cue in cues) {
            if (isStyled(cue)) {
                return true
            }
        }

        return false
    }

    /**
     * The cues as their author placed them: those at the top together at the top, the others together at the bottom, each in the
     * middle. The cues of a time show at once, so they're put together not to be drawn over each other.
     */
    @JvmStatic
    fun place(cues: List<Cue>): List<Cue> {
        var top: SpannableStringBuilder? = null
        var topCue: Cue? = null
        var bottom: SpannableStringBuilder? = null
        val shownTop = HashSet<String>()
        val shownBottom = HashSet<String>()

        for (cue in cues) {
            val cueText = cue.text
            if (cueText == null || cueText.isEmpty()) {
                continue
            }

            // The same cue twice in one place (e.g. a karaoke file's edge-effect copies, see #together): drawn once
            val textKey = cueText.toString()

            if (isAtTop(cue)) {
                val currentTop = topCue
                if (currentTop == null || cue.line < currentTop.line) {
                    topCue = cue
                }

                if (shownTop.add(textKey)) {
                    top = append(top, joinedText(cue))
                }
            } else if (shownBottom.add(textKey)) {
                bottom = append(bottom, joinedText(cue))
            }
        }

        val result = ArrayList<Cue>(2)
        val placedTopCue = topCue

        if (placedTopCue != null) {
            result.add(
                Cue.Builder()
                    // The text of the top cue is there whenever the cue is
                    .setText(top ?: "")
                    .setLine(placedTopCue.line, placedTopCue.lineType)
                    .setLineAnchor(placedTopCue.lineAnchor)
                    .build()
            )
        }

        if (bottom != null) {
            result.add(Cue.Builder().setText(bottom).build())
        }

        return result
    }

    /**
     * Whether the cues placed (see #place) are apart: the one at the top starts at its line, those at the bottom end the subtitle
     * position setting's fraction of the screen above its bottom (see SubtitleView#setBottomPaddingFraction). Each takes a few lines,
     * so with their line and that fraction under half the screen together, neither is drawn over the other. A top one placed by
     * lines below the first isn't told apart.
     *
     * @param bottomPosition the subtitle position setting, a fraction of the screen's height
     */
    @JvmStatic
    fun areApart(placed: List<Cue>, bottomPosition: Float): Boolean {
        if (placed.size < 2) {
            return true
        }

        val top = placed[0]
        val topLine = if (top.lineType == Cue.LINE_TYPE_FRACTION) {
            top.line
        } else if (top.line == 0f) {
            0f
        } else {
            0.5f
        }

        return topLine + bottomPosition < 0.5f
    }

    /**
     * The cues as one, their lines one under the other in their order, where a cue without a place of its own is shown: for cues that
     * would be drawn over each other there, e.g. all in the middle at the bottom (see SubtitleManager.Lane#align), as
     * WebvttSubtitle#getCues puts those of a WebVTT file without a place together. A cue without text has nothing to show.
     */
    @JvmStatic
    fun together(cues: List<Cue>): List<Cue> {
        var text: SpannableStringBuilder? = null
        var first: Cue? = null
        val shown = HashSet<String>()

        for (cue in cues) {
            val cueText = cue.text
            if (cueText == null || cueText.isEmpty() || !shown.add(cueText.toString())) {
                continue
            }

            val currentFirst = first
            if (currentFirst == null) {
                first = cue
            } else {
                text = append(text ?: SpannableStringBuilder(joinedText(currentFirst)), joinedText(cue))
            }
        }

        if (text != null) {
            return listOf(Cue.Builder().setText(text).build())
        }

        val firstCue = first
        return if (firstCue != null) listOf(firstCue) else emptyList()
    }

    /**
     * The cues placed (see #place) with others under those at the bottom: a second track's (see SecondSubtitles), in the middle at
     * the bottom. Put together with those at the bottom, not to be drawn over them.
     */
    @JvmStatic
    fun withUnder(placed: List<Cue>, under: List<Cue>): List<Cue> {
        if (under.isEmpty()) {
            return placed
        }

        val result = ArrayList(placed)
        val bottom = ArrayList<Cue>()
        val last = result.size - 1

        // The one at the top has the line it was placed at
        if (last >= 0 && result[last].line == Cue.DIMEN_UNSET) {
            bottom.add(result.removeAt(last))
        }

        bottom.addAll(under)
        result.addAll(together(bottom))

        return result
    }

    /**
     * The cues as they were shown before they had their styles, when they aren't: a cue with styles keeps its lines now (see
     * WebvttCueParser), which were joined, and SubtitleManager.Lane#align takes a line break for one of automatic captions
     */
    @JvmStatic
    fun withJoinedLines(cues: List<Cue>): List<Cue> {
        var result: MutableList<Cue>? = null

        for (i in cues.indices) {
            val cue = cues[i]
            val cueText = cue.text

            if (isStyled(cue) && cueText != null && TextUtils.indexOf(cueText, '\n') >= 0) {
                val lines = result ?: ArrayList(cues).also { result = it }
                lines[i] = Cue.Builder().setText(LINE_BREAK.matcher(cueText).replaceAll(" ")).build()
            }
        }

        return result ?: cues
    }

    /**
     * The cue's text as it was shown before it had lines of its own (see #withJoinedLines): Media3's parser keeps the line
     * breaks of every cue, ExoPlayer 2's joined a plain cue's lines with a space. A styled cue keeps its breaks.
     */
    private fun joinedText(cue: Cue): CharSequence {
        val cueText = checkNotNull(cue.text)

        return if (!isStyled(cue) && TextUtils.indexOf(cueText, '\n') >= 0) {
            LINE_BREAK.matcher(cueText).replaceAll(" ")
        } else {
            cueText
        }
    }

    private fun append(text: SpannableStringBuilder?, cueText: CharSequence): SpannableStringBuilder {
        if (text == null) {
            return SpannableStringBuilder(cueText)
        }

        return text.append('\n').append(cueText)
    }

    /**
     * Above the middle of the screen: by a fraction of its height, or by lines from its top
     */
    private fun isAtTop(cue: Cue): Boolean {
        if (cue.line == Cue.DIMEN_UNSET) {
            return false
        }

        return if (cue.lineType == Cue.LINE_TYPE_NUMBER) cue.line >= 0 else cue.line < 0.5f
    }

    /**
     * A color, italics, bold, an underline or a strikethrough. Not the times of words (see WordTimeSpan), sizes or fonts.
     */
    private fun hasStyle(text: CharSequence?): Boolean {
        if (text !is Spanned) {
            return false
        }

        val length = text.length

        return text.getSpans(0, length, ForegroundColorSpan::class.java).isNotEmpty() ||
            text.getSpans(0, length, BackgroundColorSpan::class.java).isNotEmpty() ||
            text.getSpans(0, length, StyleSpan::class.java).isNotEmpty() ||
            text.getSpans(0, length, UnderlineSpan::class.java).isNotEmpty() ||
            text.getSpans(0, length, StrikethroughSpan::class.java).isNotEmpty()
    }
}
