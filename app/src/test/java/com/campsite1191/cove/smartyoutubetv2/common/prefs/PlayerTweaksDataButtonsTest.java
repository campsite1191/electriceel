package com.campsite1191.cove.config.prefs;

import com.campsite1191.cove.util.prefs.GlobalPreferences;
import com.campsite1191.cove.di.PlayerTweaksDataEntryPoint;
import android.text.TextUtils;

import com.campsite1191.cove.media.mediaserviceinterfaces.oauth.Account;
import com.campsite1191.cove.util.helpers.Helpers;
import com.campsite1191.cove.util.Utils;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowLooper;

import java.util.Collections;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/**
 * The Timestamps button is on by default, and so is Video links for buttons saved before it could be turned off (settings that never
 * saved the second field): it's in that field of the buttons.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 31)
public class PlayerTweaksDataButtonsTest {
    private static final Account FIRST_ACCOUNT = TestAccounts.FIRST;
    private static final Account SECOND_ACCOUNT = TestAccounts.SECOND;
    /**
     * Saved by a version before the Timestamps button: the defaults of then, without the button
     */
    private static final int OLD_BUTTONS = (int) (PlayerTweaksData.PLAYER_BUTTON_DEFAULT & ~PlayerTweaksData.PLAYER_BUTTON_TIMESTAMPS);
    private static final int BUTTONS_INDEX = 13;
    private static Account sAccount;

    @Before
    public void setUp() {
        // Robolectric makes a new application for each test, but the preferences keep the first one: the Hilt graph is
        // per application, so a stale context would resolve another instance than the one injected here.
        GlobalPreferences.sInstance = null;
        GlobalPreferences.instance(RuntimeEnvironment.getApplication());
        selectAccount(null); // the anonymous account
        clearSaved();
    }

    @After
    public void tearDown() {
        Utils.sHandler.removeCallbacksAndMessages(null);
        selectAccount(null);
        clearSaved();
    }

    @Test
    public void onForANewUser() {
        assertTrue(getData().isPlayerButtonEnabled(PlayerTweaksData.PLAYER_BUTTON_TIMESTAMPS));
        // Only the defaults: nothing to save (the storage sync would take the defaults for changes made here)
        assertTrue(TextUtils.isEmpty(getPrefs().getProfileData(PlayerTweaksData.VIDEO_PLAYER_TWEAKS_DATA)));
    }

    @Test
    public void turnedOnForTheSavedButtons() {
        saveButtons(OLD_BUTTONS | PlayerTweaksData.PLAYER_BUTTON_NEXT_FRAME);

        PlayerTweaksData data = getData();

        assertTrue(data.isPlayerButtonEnabled(PlayerTweaksData.PLAYER_BUTTON_TIMESTAMPS));
        // The others stay as they were
        assertTrue(data.isPlayerButtonEnabled(PlayerTweaksData.PLAYER_BUTTON_NEXT_FRAME));
        assertFalse(data.isPlayerButtonEnabled(PlayerTweaksData.PLAYER_BUTTON_PLAYBACK_QUEUE));
        // Saved right away
        assertEquals(OLD_BUTTONS | PlayerTweaksData.PLAYER_BUTTON_NEXT_FRAME | PlayerTweaksData.PLAYER_BUTTON_TIMESTAMPS, savedButtons());
    }

    @Test
    public void turnedOffStaysOff() {
        saveButtons(OLD_BUTTONS);
        getData().setPlayerButtonDisabled(PlayerTweaksData.PLAYER_BUTTON_TIMESTAMPS);
        restart();

        assertFalse(getData().isPlayerButtonEnabled(PlayerTweaksData.PLAYER_BUTTON_TIMESTAMPS));
    }

    /**
     * A new user that turns it off: the defaults had it, so it was never turned on, but it's marked as added all the same
     */
    @Test
    public void turnedOffByANewUserStaysOff() {
        getData().setPlayerButtonDisabled(PlayerTweaksData.PLAYER_BUTTON_TIMESTAMPS);
        restart();

        assertFalse(getData().isPlayerButtonEnabled(PlayerTweaksData.PLAYER_BUTTON_TIMESTAMPS));
    }

    @Test
    public void eachAccountTurnsItOnOnce() {
        selectAccount(FIRST_ACCOUNT);
        saveButtons(OLD_BUTTONS);
        getData().setPlayerButtonDisabled(PlayerTweaksData.PLAYER_BUTTON_TIMESTAMPS);
        ShadowLooper.shadowMainLooper().idle(); // saved before the account changes

        selectAccount(SECOND_ACCOUNT);
        saveButtons(OLD_BUTTONS);

        // Turned on for this one too, though the other one turned it off
        assertTrue(getData().isPlayerButtonEnabled(PlayerTweaksData.PLAYER_BUTTON_TIMESTAMPS));

        selectAccount(FIRST_ACCOUNT);

        assertFalse(getData().isPlayerButtonEnabled(PlayerTweaksData.PLAYER_BUTTON_TIMESTAMPS));
    }

    /**
     * Copying another account's settings copies whether it was turned on already: turned off there, it stays off, though this
     * account's settings are from a version before the button
     */
    @Test
    public void copiedSettingsKeepItOff() {
        AppPrefs prefs = getPrefs();

        selectAccount(FIRST_ACCOUNT);
        getData().setPlayerButtonDisabled(PlayerTweaksData.PLAYER_BUTTON_TIMESTAMPS);
        ShadowLooper.shadowMainLooper().idle(); // saved before the account changes

        selectAccount(SECOND_ACCOUNT);
        saveButtons(OLD_BUTTONS);
        prefs.setProfileData(PlayerTweaksData.PLAYER_BUTTONS_ADDED_DATA, "");
        prefs.copyProfileData(FIRST_ACCOUNT);

        assertFalse(getData().isPlayerButtonEnabled(PlayerTweaksData.PLAYER_BUTTON_TIMESTAMPS));
    }

    @Test
    public void videoLinksOffForANewUser() {
        assertFalse(getData().isPlayerButtonEnabled(PlayerTweaksData.PLAYER_BUTTON_VIDEO_LINKS));
        // Only the defaults: nothing to save
        assertTrue(TextUtils.isEmpty(getPrefs().getProfileData(PlayerTweaksData.PLAYER_BUTTONS2_DATA)));
    }

    /**
     * Saved by the version of the Timestamps button, which was turned off: Video links is on, Timestamps stays off
     */
    @Test
    public void videoLinksOnForTheButtonsOfTheTimestampsVersion() {
        saveTimestampsVersionButtons(OLD_BUTTONS);

        PlayerTweaksData data = getData();

        assertTrue(data.isPlayerButtonEnabled(PlayerTweaksData.PLAYER_BUTTON_VIDEO_LINKS));
        assertFalse(data.isPlayerButtonEnabled(PlayerTweaksData.PLAYER_BUTTON_TIMESTAMPS));
        assertEquals(OLD_BUTTONS, savedButtons());
    }

    @Test
    public void videoLinksTurnedOffStaysOff() {
        saveTimestampsVersionButtons(OLD_BUTTONS | PlayerTweaksData.PLAYER_BUTTON_TIMESTAMPS);
        getData().setPlayerButtonDisabled(PlayerTweaksData.PLAYER_BUTTON_VIDEO_LINKS);
        restart();

        PlayerTweaksData data = getData();

        assertFalse(data.isPlayerButtonEnabled(PlayerTweaksData.PLAYER_BUTTON_VIDEO_LINKS));
        // The first field is kept as it was
        assertTrue(data.isPlayerButtonEnabled(PlayerTweaksData.PLAYER_BUTTON_TIMESTAMPS));
        assertEquals(OLD_BUTTONS | PlayerTweaksData.PLAYER_BUTTON_TIMESTAMPS, savedButtons());
        assertEquals("0", getPrefs().getProfileData(PlayerTweaksData.PLAYER_BUTTONS2_DATA));
    }

    /**
     * The clocks button isn't on by default (turned on in Time options or the player buttons), and is saved in the second field
     */
    @Test
    public void clocksButtonOffByDefaultAndSavedInTheSecondField() {
        assertFalse(getData().isPlayerButtonEnabled(PlayerTweaksData.PLAYER_BUTTON_CLOCKS));

        getData().setPlayerButtonEnabled(PlayerTweaksData.PLAYER_BUTTON_CLOCKS);
        restart();

        PlayerTweaksData data = getData();

        assertTrue(data.isPlayerButtonEnabled(PlayerTweaksData.PLAYER_BUTTON_CLOCKS));
        assertFalse(data.isPlayerButtonEnabled(PlayerTweaksData.PLAYER_BUTTON_VIDEO_LINKS));
        assertEquals(String.valueOf(PlayerTweaksData.PLAYER_BUTTON_CLOCKS >>> 32),
                getPrefs().getProfileData(PlayerTweaksData.PLAYER_BUTTONS2_DATA));
    }

    /**
     * A button of one field turned off keeps the buttons of the other
     */
    @Test
    public void fieldsApart() {
        PlayerTweaksData data = getData();

        data.setPlayerButtonEnabled(PlayerTweaksData.PLAYER_BUTTON_VIDEO_LINKS);
        data.setPlayerButtonDisabled(PlayerTweaksData.PLAYER_BUTTON_TIMESTAMPS);

        assertTrue(data.isPlayerButtonEnabled(PlayerTweaksData.PLAYER_BUTTON_VIDEO_LINKS));

        data.setPlayerButtonEnabled(PlayerTweaksData.PLAYER_BUTTON_TIMESTAMPS);
        data.setPlayerButtonDisabled(PlayerTweaksData.PLAYER_BUTTON_VIDEO_LINKS);

        assertTrue(data.isPlayerButtonEnabled(PlayerTweaksData.PLAYER_BUTTON_TIMESTAMPS));
        assertFalse(data.isPlayerButtonEnabled(PlayerTweaksData.PLAYER_BUTTON_TIMESTAMPS | PlayerTweaksData.PLAYER_BUTTON_VIDEO_LINKS));
    }

    /**
     * All of them off (as Child mode does), then the defaults back
     */
    @Test
    public void allOffAndTheDefaultsBack() {
        PlayerTweaksData data = getData();

        data.setPlayerButtonDisabled(Long.MAX_VALUE);

        assertFalse(data.isPlayerButtonEnabled(PlayerTweaksData.PLAYER_BUTTON_VIDEO_LINKS));
        assertFalse(data.isPlayerButtonEnabled(PlayerTweaksData.PLAYER_BUTTON_SEARCH));

        data.setPlayerButtonEnabled(PlayerTweaksData.PLAYER_BUTTON_DEFAULT);

        assertTrue(data.isPlayerButtonEnabled(PlayerTweaksData.PLAYER_BUTTON_DEFAULT));
    }

    /**
     * The first field's marks stay an int: a version before the second field reads them. Video links isn't marked: the second field
     * came with it, so it's never turned on again.
     */
    @Test
    public void addedMarksOfEachField() {
        saveButtons(OLD_BUTTONS);
        getData();

        assertEquals(String.valueOf(PlayerTweaksData.PLAYER_BUTTON_TIMESTAMPS), getPrefs().getProfileData(PlayerTweaksData.PLAYER_BUTTONS_ADDED_DATA));
        assertTrue(TextUtils.isEmpty(getPrefs().getProfileData(PlayerTweaksData.PLAYER_BUTTONS2_ADDED_DATA)));
    }

    /**
     * The storage sync wrote the second field (see SyncedSettings): read again
     */
    @Test
    public void secondFieldSynced() {
        PlayerTweaksData data = getData();

        getPrefs().setProfileData(PlayerTweaksData.PLAYER_BUTTONS2_DATA, "0");
        getPrefs().onProfileDataSynced(Collections.singleton(PlayerTweaksData.PLAYER_BUTTONS2_DATA));
        ShadowLooper.shadowMainLooper().idle();

        assertFalse(data.isPlayerButtonEnabled(PlayerTweaksData.PLAYER_BUTTON_VIDEO_LINKS));
    }

    /**
     * The buttons of the current account, as a version before the Timestamps button saved them: not marked as added
     */
    private static void saveButtons(int buttons) {
        String[] values = new String[BUTTONS_INDEX + 1];
        values[BUTTONS_INDEX] = String.valueOf(buttons);
        getPrefs().setProfileData(PlayerTweaksData.VIDEO_PLAYER_TWEAKS_DATA, Helpers.mergeData((Object[]) values));
        getPrefs().setProfileData(PlayerTweaksData.PLAYER_BUTTONS_ADDED_DATA, "");
        getPrefs().setProfileData(PlayerTweaksData.PLAYER_BUTTONS2_DATA, "");
        getPrefs().setProfileData(PlayerTweaksData.PLAYER_BUTTONS2_ADDED_DATA, "");
        restart();
    }

    /**
     * As the version of the Timestamps button saved them, before the second field: Timestamps marked as added
     */
    private static void saveTimestampsVersionButtons(int buttons) {
        String[] values = new String[BUTTONS_INDEX + 1];
        values[BUTTONS_INDEX] = String.valueOf(buttons);
        getPrefs().setProfileData(PlayerTweaksData.VIDEO_PLAYER_TWEAKS_DATA, Helpers.mergeData((Object[]) values));
        getPrefs().setProfileData(PlayerTweaksData.PLAYER_BUTTONS_ADDED_DATA, String.valueOf(PlayerTweaksData.PLAYER_BUTTON_TIMESTAMPS));
        getPrefs().setProfileData(PlayerTweaksData.PLAYER_BUTTONS2_DATA, "");
        getPrefs().setProfileData(PlayerTweaksData.PLAYER_BUTTONS2_ADDED_DATA, "");
        restart();
    }

    private static int savedButtons() {
        String[] split = Helpers.splitData(getPrefs().getProfileData(PlayerTweaksData.VIDEO_PLAYER_TWEAKS_DATA));
        return Helpers.parseInt(split, BUTTONS_INDEX, -1);
    }

    private static void selectAccount(Account account) {
        sAccount = account;
        getPrefs().onAccountChanged(account);
    }

    private static void restart() {
        ShadowLooper.shadowMainLooper().idle();
        // Reads the saved values again, as the next start does, for the same account
        getPrefs().onAccountChanged(sAccount);
    }

    private static void clearSaved() {
        AppPrefs prefs = getPrefs();
        TestAccounts.clearSaved(prefs, PlayerTweaksData.VIDEO_PLAYER_TWEAKS_DATA);
        TestAccounts.clearSaved(prefs, PlayerTweaksData.PLAYER_BUTTONS_ADDED_DATA);
        TestAccounts.clearSaved(prefs, PlayerTweaksData.PLAYER_BUTTONS2_DATA);
        TestAccounts.clearSaved(prefs, PlayerTweaksData.PLAYER_BUTTONS2_ADDED_DATA);
        getPrefs().onAccountChanged(null); // reads the cleared values again
    }

    private static AppPrefs getPrefs() {
        return AppPrefs.instance(RuntimeEnvironment.getApplication());
    }

    private static PlayerTweaksData getData() {
        return PlayerTweaksDataEntryPoint.from(RuntimeEnvironment.getApplication());
    }
}
