package com.campsite1191.cove.smartyoutubetv2.common.exoplayer.other;

import androidx.media3.common.text.Cue;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.Assert.assertEquals;

/**
 * One track's cues put in the middle at the bottom (see SubtitleManager.Lane), and a second track's put under the first's (see
 * StyledCaptions#withUnder)
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 31)
public class SubtitleLaneTest {
    /**
     * The second track's events send the first's cues again: the repeated lines fix taken twice cut the line out of itself
     */
    @Test
    public void theSameCuesAgain_showTheSameLines() {
        SubtitleManager.Lane lane = new SubtitleManager.Lane();
        List<Cue> line = Collections.singletonList(new Cue.Builder().setText("I thought that carrying a giant").build());

        assertEquals(Arrays.asList("I thought that carrying a giant"), textsOf(lane.align(line)));
        assertEquals(Arrays.asList("I thought that carrying a giant"), textsOf(lane.align(line)));
    }

    /**
     * TTML's automatic captions: the line before, then the new one under it
     */
    @Test
    public void rollingLines_againShowTheNewLine() {
        SubtitleManager.Lane lane = new SubtitleManager.Lane();
        lane.align(Collections.singletonList(new Cue.Builder().setText("so we went\nto the shop").build()));
        List<Cue> next = Collections.singletonList(new Cue.Builder().setText("to the shop\nand bought bread").build());

        assertEquals(Arrays.asList("and bought bread"), textsOf(lane.align(next)));
        assertEquals(Arrays.asList("and bought bread"), textsOf(lane.align(next)));
    }

    @Test
    public void reset_takesTheCuesAsNew() {
        SubtitleManager.Lane lane = new SubtitleManager.Lane();
        lane.align(Collections.singletonList(new Cue.Builder().setText("so we went\nto the shop").build()));
        lane.reset();

        assertEquals(Arrays.asList("to the shop\nand bought bread"),
                textsOf(lane.align(Collections.singletonList(new Cue.Builder().setText("to the shop\nand bought bread").build()))));
    }

    @Test
    public void under_goesUnderTheBottomOne() {
        Cue top = new Cue.Builder().setText("Hello Stonehenge!").setLine(0.14f, Cue.LINE_TYPE_FRACTION).setLineAnchor(Cue.ANCHOR_TYPE_START).build();
        List<Cue> placed = Arrays.asList(top, new Cue.Builder().setText("and that's actually part of the problem.").build());
        List<Cue> result = StyledCaptions.withUnder(placed, Collections.singletonList(new Cue.Builder().setText("und das ist eigentlich Teil des Problems.").build()));

        assertEquals(2, result.size());
        assertEquals(top, result.get(0));
        assertEquals("and that's actually part of the problem.\nund das ist eigentlich Teil des Problems.", result.get(1).text.toString());
    }

    @Test
    public void under_aloneAtTheBottom_withOnlyOneAtTheTop() {
        Cue top = new Cue.Builder().setText("Hello Stonehenge!").setLine(0.14f, Cue.LINE_TYPE_FRACTION).setLineAnchor(Cue.ANCHOR_TYPE_START).build();
        List<Cue> result = StyledCaptions.withUnder(Collections.singletonList(top), Collections.singletonList(new Cue.Builder().setText("Hallo Stonehenge!").build()));

        assertEquals(2, result.size());
        assertEquals(top, result.get(0));
        assertEquals("Hallo Stonehenge!", result.get(1).text.toString());
        assertEquals(Cue.DIMEN_UNSET, result.get(1).line, 0);
    }

    @Test
    public void nothingUnder_leavesThemAsPlaced() {
        List<Cue> placed = Collections.singletonList(new Cue.Builder().setText("And it was.").build());

        assertEquals(placed, StyledCaptions.withUnder(placed, Collections.emptyList()));
    }

    private static List<String> textsOf(List<Cue> cues) {
        List<String> texts = new ArrayList<>();

        for (Cue cue : cues) {
            texts.add(String.valueOf(cue.text));
        }

        return texts;
    }
}
