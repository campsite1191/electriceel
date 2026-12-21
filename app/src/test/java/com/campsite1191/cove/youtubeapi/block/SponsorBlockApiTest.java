package com.campsite1191.cove.media.youtubeapi.block;

import com.campsite1191.cove.media.mediaserviceinterfaces.data.SponsorSegment;
import com.campsite1191.cove.media.youtubeapi.block.data.Segment;
import com.campsite1191.cove.media.youtubeapi.block.data.SegmentList;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.shadows.ShadowLog;

import java.util.Arrays;
import java.util.HashSet;
import java.util.List;

import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

@RunWith(RobolectricTestRunner.class)
public class SponsorBlockApiTest {
    private static final String VIDEO_ID = "0e3GPea1Tyg"; // Mr. Beast

    @Before
    public void setUp() {
        // fix issue: No password supplied for PKCS#12 KeyStore
        // https://github.com/robolectric/robolectric/issues/5115
        System.setProperty("javax.net.ssl.trustStoreType", "JKS");

        ShadowLog.stream = System.out; // catch Log class output
    }

    @Test
    public void testThatSegmentResultNotEmpty() {
        checkSegments(SponsorBlockService.instance().getSegmentList(VIDEO_ID));
    }

    @Test
    public void testThatSegmentByCategoryResultNotEmpty() {
        checkSegments(SponsorBlockService.instance().getSegmentList(VIDEO_ID, new HashSet<>(Arrays.asList(
                SponsorSegment.CATEGORY_SPONSOR, SponsorSegment.CATEGORY_INTRO, SponsorSegment.CATEGORY_OUTRO,
                SponsorSegment.CATEGORY_INTERACTION, SponsorSegment.CATEGORY_SELF_PROMO, SponsorSegment.CATEGORY_MUSIC_OFF_TOPIC
        ))));
    }

    private void checkSegments(SegmentList segmentList) {
        assertNotNull("Segment list not empty", segmentList);

        List<Segment> segments = segmentList.getSegments();

        assertNotNull("Segments not empty", segments);

        Segment firstSegment = segments.get(0);

        assertNotNull("Category not empty", firstSegment.getCategory());
        assertTrue("Start not empty", firstSegment.getStart() > 0);
        assertTrue("End not empty", firstSegment.getEnd() > 0);
        assertNotNull("UUID not empty", firstSegment.getUuid());
    }
}
