package com.liskovsoft.smartyoutubetv2.tv.ui.skin;

import android.app.Application;
import android.content.Context;

import com.liskovsoft.smartyoutubetv2.common.app.views.BrowseView;
import com.liskovsoft.smartyoutubetv2.common.app.views.PlaybackView;
import com.liskovsoft.smartyoutubetv2.common.app.views.SplashView;
import com.liskovsoft.smartyoutubetv2.common.app.views.ViewManager;
import com.liskovsoft.smartyoutubetv2.common.misc.Skins;
import com.liskovsoft.smartyoutubetv2.common.prefs.MainUIData;
import com.liskovsoft.smartyoutubetv2.tv.R;
import com.liskovsoft.smartyoutubetv2.tv.ui.browse.BrowseActivity;
import com.liskovsoft.smartyoutubetv2.tv.ui.main.SplashActivity;
import com.liskovsoft.smartyoutubetv2.tv.ui.modern.browse.ModernBrowseActivity;
import com.liskovsoft.smartyoutubetv2.tv.ui.modern.playback.ModernPlaybackActivity;
import com.liskovsoft.smartyoutubetv2.tv.ui.playback.PlaybackActivity;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.ConscryptMode;

import java.util.Collections;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, application = Application.class)
// The app's Conscrypt has no native library here, and no TLS is used
@ConscryptMode(ConscryptMode.Mode.OFF)
public class SkinRegistryTest {
    private SkinRegistry mRegistry;

    @Before
    public void setUp() {
        mRegistry = new SkinRegistry(Collections.singletonList(new ModernSkin()));
        mRegistry.setClassicRoot(BrowseActivity.class);
        mRegistry.addView(SplashView.class, SplashActivity.class, true);
        mRegistry.addView(BrowseView.class, BrowseActivity.class, true);
        mRegistry.addView(PlaybackView.class, PlaybackActivity.class, false);
    }

    @After
    public void tearDown() {
        Skins.setProvider(null);
    }

    @Test
    public void modernSkinIsAppliedAtStart() {
        mRegistry.init(getContext());

        assertEquals(MainUIData.SKIN_MODERN, Skins.getAppliedSkinId());
        assertEquals(MainUIData.SKIN_MODERN, Skins.getAppliedLookId());
        assertSame(ModernBrowseActivity.class, getViewManager().getRootActivity());
        assertSame(ModernBrowseActivity.class, getViewManager().getActivity(BrowseView.class));
        assertSame(ModernPlaybackActivity.class, getViewManager().getActivity(PlaybackView.class));
        // A view the skin has no activity for keeps the classic one
        assertSame(SplashActivity.class, getViewManager().getActivity(SplashView.class));
    }

    @Test
    public void modernIsTheOnlySkinListed() {
        mRegistry.init(getContext());

        assertEquals(Collections.singletonList(MainUIData.SKIN_MODERN), Skins.getSkinIds());
        assertEquals(R.string.skin_modern, Skins.getSkinNameResId(MainUIData.SKIN_MODERN));
        assertEquals(MainUIData.SKIN_MODERN, mRegistry.getSkin(99).getId());
    }

    @Test
    public void modernActivitiesAreNotReplaced() {
        mRegistry.init(getContext());

        assertNull(mRegistry.getReplacement(ModernBrowseActivity.class));
        assertNull(mRegistry.getReplacement(ModernPlaybackActivity.class));
        assertNull(mRegistry.getReplacement(SplashActivity.class));
    }

    private static Context getContext() {
        return RuntimeEnvironment.getApplication();
    }

    private static ViewManager getViewManager() {
        return ViewManager.instance(getContext());
    }
}
