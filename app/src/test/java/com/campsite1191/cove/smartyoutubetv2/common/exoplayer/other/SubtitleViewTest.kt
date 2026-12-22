package com.campsite1191.cove.playback.exoplayer.other

import androidx.media3.common.text.Cue
import androidx.media3.ui.SubtitleView
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/**
 * Every cue given is drawn, as ExoPlayer draws them: e.g. the romaji of a song at the top while its translation shows at the bottom
 * (_vrfkvf8BKk at 0:16), as YouTube shows them. Cues that would be drawn over each other are put together before they get here (see
 * StyledCaptions#together).
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31])
class SubtitleViewTest {
    @Test
    fun cues_areAllDrawn() {
        val view = SubtitleView(RuntimeEnvironment.getApplication())

        view.setCues(listOf(TOP, BOTTOM))

        assertEquals(listOf(TOP, BOTTOM), drawnCues(view))
    }

    @Suppress("UNCHECKED_CAST")
    private fun drawnCues(view: SubtitleView): List<Cue> {
        val cues = SubtitleView::class.java.getDeclaredField("cues")
        cues.isAccessible = true

        return cues.get(view) as List<Cue>
    }

    private companion object {
        private val TOP = Cue.Builder()
            .setText("Kare ga itta kotoba")
            .setLine(0f, Cue.LINE_TYPE_FRACTION)
            .setLineAnchor(Cue.ANCHOR_TYPE_START)
            .build()
        private val BOTTOM = Cue.Builder().setText("Those words he said,").build()
    }
}
