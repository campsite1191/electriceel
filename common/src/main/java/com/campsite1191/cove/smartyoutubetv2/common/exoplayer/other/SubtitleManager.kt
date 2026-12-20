package com.campsite1191.cove.smartyoutubetv2.common.exoplayer.other

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.os.Build
import android.util.TypedValue
import android.view.View
import android.view.accessibility.CaptioningManager
import androidx.annotation.RequiresApi
import androidx.annotation.VisibleForTesting
import androidx.core.content.ContextCompat
import androidx.media3.common.text.Cue
import androidx.media3.common.text.CueGroup
import androidx.media3.exoplayer.text.TextOutput
import androidx.media3.ui.CaptionStyleCompat
import androidx.media3.ui.SubtitleView
import com.campsite1191.cove.sharedutils.helpers.Helpers
import com.campsite1191.cove.smartyoutubetv2.common.R
import com.campsite1191.cove.smartyoutubetv2.common.prefs.CaptionStylesData
import com.campsite1191.cove.smartyoutubetv2.common.prefs.PlayerData
import com.campsite1191.cove.smartyoutubetv2.common.prefs.common.DataChangeBase.OnDataChange

class SubtitleManager(view: SubtitleView) : TextOutput, OnDataChange {
    private val subtitleView: SubtitleView = view
    private val context: Context = view.context
    private val subtitleStyles = ArrayList<SubtitleStyle>()
    private val playerData = PlayerData.instance(context)
    private val captionStylesData = CaptionStylesData.instance(context)

    // The first track's cues and the second's shown under them (see SecondSubtitles)
    private val firstLane = Lane()
    private val secondLane = Lane()

    init {
        playerData.setOnChange(this)
        captionStylesData.setOnChange(this)
        configureSubtitleView()
    }

    class SubtitleStyle @JvmOverloads constructor(
        @JvmField val nameResId: Int,
        @JvmField val subsColorResId: Int = -1,
        @JvmField val backgroundColorResId: Int = -1,
        @JvmField val captionStyle: Int = -1
    ) {
        fun isSystem(): Boolean = subsColorResId == -1 && backgroundColorResId == -1 && captionStyle == -1
    }

    override fun onDataChange() {
        configureSubtitleView()
    }

    override fun onCues(cueGroup: CueGroup) {
        val cues = cueGroup.cues

        val first = ArrayList<Cue>(cues.size)
        val second = ArrayList<Cue>()
        SecondSubtitles.split(cues, first, second)
        // A second track's, in the middle at the bottom under the first's
        val under = secondLane.align(StyledCaptions.withJoinedLines(second))

        // In the colors, italics and places their author gave them (see StyledCaptions)
        if (captionStylesData.isApplied() && StyledCaptions.containsStyled(first)) {
            val placed = StyledCaptions.withUnder(StyledCaptions.place(first), under)

            // One at the top and one at the bottom. When the subtitle position setting raises the bottom one near the top one: together
            // where it's raised, one under the other, not drawn over each other
            subtitleView.setCues(
                if (StyledCaptions.areApart(placed, playerData.subtitlePosition)) {
                    placed
                } else {
                    StyledCaptions.together(placed)
                }
            )
            firstLane.reset()
        } else {
            val shown = ArrayList(firstLane.align(StyledCaptions.withJoinedLines(first)))
            shown.addAll(under)
            // All in the middle at the bottom: together, one under the other, not drawn over each other
            subtitleView.setCues(StyledCaptions.together(shown))
        }
    }

    fun show(show: Boolean) {
        subtitleView.visibility = if (show) View.VISIBLE else View.GONE
    }

    private fun getSubtitleStyles(): List<SubtitleStyle> = subtitleStyles

    private fun getSubtitleStyle(): SubtitleStyle = playerData.subtitleStyle

    private fun setSubtitleStyle(subtitleStyle: SubtitleStyle) {
        playerData.subtitleStyle = subtitleStyle
        configureSubtitleView()
    }

    /**
     * One track's cues, all in the middle at the bottom (see #align). The same cues again give what they gave: they're sent again
     * when only the other track's change (see SecondSubtitles), and the repeated lines fix taken twice cut a line out of itself.
     */
    @VisibleForTesting
    class Lane {
        private var buffer: CharSequence? = null
        private var lastKeys: List<String>? = null
        private var lastAligned: List<Cue>? = null

        fun align(cues: List<Cue>): List<Cue> {
            val keys = keysOf(cues)

            val lastAligned = lastAligned

            if (lastAligned != null && keys == lastKeys) {
                return lastAligned
            }

            val aligned = forceCenterAlignment(cues)
            lastKeys = keys
            this.lastAligned = aligned

            return aligned
        }

        /**
         * The cues before are no longer the ones shown before the next
         */
        fun reset() {
            buffer = null
            lastKeys = null
            lastAligned = null
        }

        private fun forceCenterAlignment(cues: List<Cue>): List<Cue> {
            val result = ArrayList<Cue>()

            for (cue in cues) {
                val cueText = cue.text ?: continue

                // Already one sentence of the text as said, centered (see Sentences)
                if (Sentences.isSentenceCue(cue)) {
                    result.add(cue)
                    buffer = null
                    continue
                }

                // Autogenerated subs repeated lines fix
                val textStr = cueText.toString()
                if (Helpers.endsWithAny(textStr, "\n", " ")) { // vtt subs format
                    buffer = textStr
                } else if (textStr.contains("\n")) { // ttml subs format
                    val buffer = buffer
                    val text: CharSequence =
                        if (buffer != null && textStr.contains(buffer)) {
                            textStr.replace(buffer.toString(), "").replace("\n", "")
                        } else {
                            textStr
                        }

                    result.add(Cue.Builder().setText(text).build()) // sub centered by default

                    val split = textStr.split("\n")
                    this.buffer = if (split.size == 2) split[1] else textStr
                } else {
                    val buffer = buffer
                    val text: CharSequence = if (buffer != null) textStr.replace(buffer.toString(), "") else textStr
                    result.add(Cue.Builder().setText(text).build()) // sub centered by default
                    this.buffer = text
                }
            }

            return result
        }

        private companion object {
            fun keysOf(cues: List<Cue>): List<String> {
                val keys = ArrayList<String>(cues.size)

                for (cue in cues) {
                    keys.add((if (Sentences.isSentenceCue(cue)) "s:" else "c:") + cue.text)
                }

                return keys
            }
        }
    }

    private fun configureSubtitleView() {
        // Only the colors and italics of the captions that have them (see StyledCaptions), not their sizes: the size setting's kept
        subtitleView.setApplyEmbeddedStyles(captionStylesData.isApplied())
        subtitleView.setApplyEmbeddedFontSizes(false)

        val subtitleStyle = getSubtitleStyle()

        if (subtitleStyle.isSystem()) {
            if (Build.VERSION.SDK_INT >= 19) {
                applySystemStyle()
            }
        } else {
            applyStyle(subtitleStyle)
        }

        subtitleView.setBottomPaddingFraction(playerData.subtitlePosition)
    }

    private fun applyStyle(subtitleStyle: SubtitleStyle) {
        val textColor = ContextCompat.getColor(context, subtitleStyle.subsColorResId)
        val outlineColor = ContextCompat.getColor(context, R.color.black)
        val backgroundColor = ContextCompat.getColor(context, subtitleStyle.backgroundColorResId)

        val style = CaptionStyleCompat(
            textColor,
            backgroundColor,
            Color.TRANSPARENT,
            subtitleStyle.captionStyle,
            outlineColor,
            Typeface.DEFAULT_BOLD
        )
        subtitleView.setStyle(style)

        val textSize = getTextSizePx()
        subtitleView.setFixedTextSize(TypedValue.COMPLEX_UNIT_PX, textSize)
    }

    @RequiresApi(19)
    private fun applySystemStyle() {
        val captioningManager = context.getSystemService(Context.CAPTIONING_SERVICE) as CaptioningManager?

        if (captioningManager != null) {
            val userStyle = captioningManager.userStyle

            val style = CaptionStyleCompat(
                userStyle.foregroundColor,
                userStyle.backgroundColor,
                if (Build.VERSION.SDK_INT >= 21) userStyle.windowColor else Color.TRANSPARENT,
                userStyle.edgeType,
                userStyle.edgeColor,
                userStyle.getTypeface()
            )
            subtitleView.setStyle(style)

            val textSizePx = getTextSizePx()
            subtitleView.setFixedTextSize(TypedValue.COMPLEX_UNIT_PX, textSizePx * captioningManager.fontScale)
        }
    }

    private fun getTextSizePx(): Float {
        val textSizePx = subtitleView.context.resources.getDimension(R.dimen.subtitle_text_size)
        return textSizePx * playerData.subtitleScale
    }
}
