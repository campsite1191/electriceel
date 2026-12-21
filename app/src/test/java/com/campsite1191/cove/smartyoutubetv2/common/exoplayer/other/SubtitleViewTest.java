package com.campsite1191.cove.smartyoutubetv2.common.exoplayer.other;

import androidx.media3.common.text.Cue;
import androidx.media3.ui.SubtitleView;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import java.lang.reflect.Field;
import java.util.Arrays;
import java.util.List;

import static org.junit.Assert.assertEquals;

/**
 * Every cue given is drawn, as ExoPlayer draws them: e.g. the romaji of a song at the top while its translation shows at the bottom
 * (_vrfkvf8BKk at 0:16), as YouTube shows them. Cues that would be drawn over each other are put together before they get here (see
 * StyledCaptions#together).
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 31)
public class SubtitleViewTest {
    private static final Cue TOP = new Cue.Builder()
            .setText("Kare ga itta kotoba")
            .setLine(0f, Cue.LINE_TYPE_FRACTION)
            .setLineAnchor(Cue.ANCHOR_TYPE_START)
            .build();
    private static final Cue BOTTOM = new Cue.Builder().setText("Those words he said,").build();

    @Test
    public void cues_areAllDrawn() throws Exception {
        SubtitleView view = new SubtitleView(RuntimeEnvironment.getApplication());

        view.setCues(Arrays.asList(TOP, BOTTOM));

        assertEquals(Arrays.asList(TOP, BOTTOM), drawnCues(view));
    }

    @SuppressWarnings("unchecked")
    private static List<Cue> drawnCues(SubtitleView view) throws Exception {
        Field cues = SubtitleView.class.getDeclaredField("cues");
        cues.setAccessible(true);

        return (List<Cue>) cues.get(view);
    }
}
