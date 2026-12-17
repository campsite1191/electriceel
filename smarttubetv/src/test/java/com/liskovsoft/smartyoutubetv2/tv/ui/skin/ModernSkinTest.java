package com.liskovsoft.smartyoutubetv2.tv.ui.skin;

import android.app.Activity;

import com.liskovsoft.smartyoutubetv2.common.app.views.BrowseView;
import com.liskovsoft.smartyoutubetv2.common.app.views.PlaybackView;
import com.liskovsoft.smartyoutubetv2.common.app.views.SplashView;
import com.liskovsoft.smartyoutubetv2.common.prefs.MainUIData;
import com.liskovsoft.smartyoutubetv2.tv.R;
import com.liskovsoft.smartyoutubetv2.tv.ui.browse.BrowseActivity;
import com.liskovsoft.smartyoutubetv2.tv.ui.main.SplashActivity;
import com.liskovsoft.smartyoutubetv2.tv.ui.modern.browse.ModernBrowseActivity;
import com.liskovsoft.smartyoutubetv2.tv.ui.modern.playback.ModernPlaybackActivity;
import com.liskovsoft.smartyoutubetv2.tv.ui.playback.PlaybackActivity;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class ModernSkinTest {
    private final Skin mSkin = new ModernSkin();

    @Test
    public void viewWithAModernActivityResolvesToIt() {
        assertEquals(ModernBrowseActivity.class, mSkin.resolve(BrowseView.class, BrowseActivity.class));
        assertEquals(ModernPlaybackActivity.class, mSkin.resolve(PlaybackView.class, PlaybackActivity.class));
    }

    @Test
    public void viewWithoutAModernActivityKeepsTheClassicOne() {
        assertEquals(SplashActivity.class, mSkin.resolve(SplashView.class, SplashActivity.class));
    }

    @Test
    public void rootIsTheModernBrowse() {
        assertEquals(ModernBrowseActivity.class, mSkin.resolveRoot(BrowseActivity.class));
    }

    @Test
    public void unknownRootIsKept() {
        assertEquals(OtherActivity.class, mSkin.resolveRoot(OtherActivity.class));
    }

    @Test
    public void modernSkinIdentityAndTraits() {
        assertEquals(MainUIData.SKIN_MODERN, mSkin.getId());
        assertEquals(MainUIData.SKIN_MODERN, mSkin.getLookId());
        assertEquals(R.string.skin_modern, mSkin.getNameResId());
        assertTrue(mSkin.hasModernPlayer());
        assertFalse(mSkin.hasOwnSearchKeyboard());
        assertTrue(mSkin.hasFixedCardSubtitle());
        assertTrue(mSkin.showsListValuesAsSummary());
        assertTrue(mSkin.keepsSectionOnChannelError());
        assertTrue(mSkin.prefetchesFocusedVideo());
    }

    private static class OtherActivity extends Activity {
    }
}
