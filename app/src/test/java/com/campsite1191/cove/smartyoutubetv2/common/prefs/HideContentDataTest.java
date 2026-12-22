package com.campsite1191.cove.config.prefs;

import com.campsite1191.cove.di.HideContentDataEntryPoint;
import com.campsite1191.cove.media.mediaserviceinterfaces.oauth.Account;
import com.campsite1191.cove.util.helpers.FileHelpers;
import com.campsite1191.cove.util.Utils;
import com.campsite1191.cove.util.prefs.GlobalPreferences;
import com.campsite1191.cove.media.youtubeapi.service.internal.MediaServiceData;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import java.io.File;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/**
 * The ones in use are in MediaServiceData, each account has its own copy
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 31)
public class HideContentDataTest {
    private static final String SIDEBAR_DATA = "sidebar_data"; // see AppPrefs
    private static final String PREFS_DIR = "app_prefs"; // see AppPrefs
    private static final Account ADDED = TestAccounts.named("Added later"); // nothing saved under it

    @Before
    public void setUp() {
        // Robolectric makes a new application for each test, but the preferences keep the first one: the Hilt graph is
        // per application, so a stale context would resolve another instance than the one injected here.
        GlobalPreferences.sInstance = null;
        GlobalPreferences.instance(RuntimeEnvironment.getApplication());
        getPrefs().onAccountChanged(null); // the anonymous account
        clearSaved();
    }

    @After
    public void tearDown() {
        Utils.sHandler.removeCallbacksAndMessages(null);
        getPrefs().onAccountChanged(null);
        clearSaved();
        // As in the other tests: MediaServiceData doesn't read its saved values in them
        getMediaServiceData().setHiddenContentInSettings(0);
    }

    @Test
    public void eachAccountHasItsOwnHiddenContent() {
        AppPrefs prefs = getPrefs();
        MediaServiceData media = getMediaServiceData();
        getData(); // the account's, as at the start

        prefs.onAccountChanged(TestAccounts.FIRST);
        getData().setContentHidden(MediaServiceData.CONTENT_MIXES, true);

        prefs.onAccountChanged(TestAccounts.SECOND);

        // Starts from the defaults, not the other account's
        assertEquals(MediaServiceData.CONTENT_HIDDEN_DEFAULT, media.getHiddenContentInSettings());

        getData().setContentHidden(MediaServiceData.CONTENT_SHORTS_HOME, true);

        prefs.onAccountChanged(TestAccounts.FIRST);

        assertTrue(media.isContentHiddenInSettings(MediaServiceData.CONTENT_MIXES));
        assertFalse(media.isContentHiddenInSettings(MediaServiceData.CONTENT_SHORTS_HOME));

        prefs.onAccountChanged(TestAccounts.SECOND);

        // Mixes are hidden by default now (see MediaServiceData#CONTENT_HIDDEN_DEFAULT), in every account
        assertTrue(media.isContentHiddenInSettings(MediaServiceData.CONTENT_MIXES));
        assertTrue(media.isContentHiddenInSettings(MediaServiceData.CONTENT_SHORTS_HOME));
    }

    @Test
    public void eachAccountHasItsOwnShortsQuickToggle() {
        AppPrefs prefs = getPrefs();
        MediaServiceData media = getMediaServiceData();
        getData(); // the account's, as at the start

        prefs.onAccountChanged(TestAccounts.FIRST);
        getData().setShortsQuickToggleEnabled(true);
        getData().setShortsQuickToggleHiding(true);

        prefs.onAccountChanged(TestAccounts.SECOND);

        assertFalse(media.isShortsQuickToggleEnabled());
        assertFalse(media.isShortsQuickToggleHiding());

        prefs.onAccountChanged(TestAccounts.FIRST);

        assertTrue(media.isShortsQuickToggleEnabled());
        assertTrue(media.isShortsQuickToggleHiding());
    }

    @Test
    public void eachAccountHasItsOwnWatchedQuickToggle() {
        AppPrefs prefs = getPrefs();
        MediaServiceData media = getMediaServiceData();
        getData(); // the account's, as at the start

        prefs.onAccountChanged(TestAccounts.FIRST);
        getData().setWatchedQuickToggleEnabled(true);
        getData().setWatchedQuickToggleHiding(true);

        prefs.onAccountChanged(TestAccounts.SECOND);

        assertFalse(media.isWatchedQuickToggleEnabled());
        assertFalse(media.isWatchedQuickToggleHiding());

        // Its own, apart from the Shorts one
        getData().setShortsQuickToggleEnabled(true);

        prefs.onAccountChanged(TestAccounts.FIRST);

        assertTrue(media.isWatchedQuickToggleEnabled());
        assertTrue(media.isWatchedQuickToggleHiding());
        assertFalse(media.isShortsQuickToggleEnabled());

        prefs.onAccountChanged(TestAccounts.SECOND);

        assertFalse(media.isWatchedQuickToggleEnabled());
        assertTrue(media.isShortsQuickToggleEnabled());
    }

    @Test
    public void copiedSettingsAreTheOnesInUse() {
        AppPrefs prefs = getPrefs();
        MediaServiceData media = getMediaServiceData();
        getData(); // the account's, as at the start

        prefs.onAccountChanged(TestAccounts.FIRST);
        getData().setContentHidden(MediaServiceData.CONTENT_MIXES, true);
        prefs.onAccountChanged(TestAccounts.SECOND);

        prefs.copyProfileData(TestAccounts.FIRST);

        assertTrue(media.isContentHiddenInSettings(MediaServiceData.CONTENT_MIXES));
    }

    /**
     * A version before this one: the ones in use were for all the accounts, each account that has been used keeps them
     */
    @Test
    public void hiddenContentInUseStaysWithEachAccount() {
        AppPrefs prefs = getPrefs();
        MediaServiceData media = getMediaServiceData();
        prefs.onAccountChanged(TestAccounts.FIRST);
        prefs.setData(TestAccounts.FIRST.getName() + "_" + SIDEBAR_DATA, "first's"); // used before
        prefs.onAccountChanged(TestAccounts.SECOND);
        media.setContentHidden(MediaServiceData.CONTENT_MIXES, true);
        // Never saved
        new File(FileHelpers.getFilesDir(prefs.getContext()), PREFS_DIR + "/" + HideContentData.HIDE_CONTENT_DATA).delete();

        getData(); // the app starts

        assertTrue(media.isContentHiddenInSettings(MediaServiceData.CONTENT_MIXES));

        prefs.onAccountChanged(TestAccounts.FIRST);

        assertTrue(media.isContentHiddenInSettings(MediaServiceData.CONTENT_MIXES));

        prefs.onAccountChanged(ADDED);

        assertEquals(MediaServiceData.CONTENT_HIDDEN_DEFAULT, media.getHiddenContentInSettings());
    }

    /**
     * AppPrefs outlives the test, so do the saved values. So does MediaServiceData, which doesn't read its saved values in the tests.
     */
    private static void clearSaved() {
        AppPrefs prefs = getPrefs();
        TestAccounts.clearSaved(prefs, HideContentData.HIDE_CONTENT_DATA);
        TestAccounts.clearSaved(prefs, SIDEBAR_DATA);
        prefs.onAccountChanged(null); // reads the cleared values again
        MediaServiceData media = getMediaServiceData();
        media.setHiddenContentInSettings(MediaServiceData.CONTENT_HIDDEN_DEFAULT);
        media.setShortsQuickToggleEnabled(false);
        media.setShortsQuickToggleHiding(false);
        media.setWatchedQuickToggleEnabled(false);
        media.setWatchedQuickToggleHiding(false);
    }

    private static AppPrefs getPrefs() {
        return AppPrefs.instance(RuntimeEnvironment.getApplication());
    }

    private static HideContentData getData() {
        return HideContentDataEntryPoint.from(RuntimeEnvironment.getApplication());
    }

    private static MediaServiceData getMediaServiceData() {
        return MediaServiceData.instance();
    }
}
