package com.campsite1191.cove.config.prefs

import android.text.TextUtils
import com.campsite1191.cove.di.AppPrefsEntryPoint
import com.campsite1191.cove.di.GlobalPreferencesEntryPoint
import com.campsite1191.cove.di.PlayerTweaksDataEntryPoint
import com.campsite1191.cove.media.mediaserviceinterfaces.oauth.Account
import com.campsite1191.cove.util.Utils
import com.campsite1191.cove.util.helpers.Helpers
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper

/**
 * The Timestamps button is on by default, and so is Video links for buttons saved before it could be turned off (settings that never
 * saved the second field): it's in that field of the buttons.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31])
class PlayerTweaksDataButtonsTest {
    @Before
    fun setUp() {
        // Reaches this test application's graph: the legacy static helpers keep its context.
        GlobalPreferencesEntryPoint.from(RuntimeEnvironment.getApplication())
        selectAccount(null) // the anonymous account
        clearSaved()
    }

    @After
    fun tearDown() {
        Utils.mainHandler.removeCallbacksAndMessages(null)
        selectAccount(null)
        clearSaved()
    }

    @Test
    fun onForANewUser() {
        assertTrue(getData().isPlayerButtonEnabled(PlayerTweaksData.PLAYER_BUTTON_TIMESTAMPS.toLong()))
        // Only the defaults: nothing to save (the storage sync would take the defaults for changes made here)
        assertTrue(TextUtils.isEmpty(getPrefs().getProfileData(PlayerTweaksData.VIDEO_PLAYER_TWEAKS_DATA)))
    }

    @Test
    fun turnedOnForTheSavedButtons() {
        saveButtons(OLD_BUTTONS or PlayerTweaksData.PLAYER_BUTTON_NEXT_FRAME.toLong())

        val data = getData()

        assertTrue(data.isPlayerButtonEnabled(PlayerTweaksData.PLAYER_BUTTON_TIMESTAMPS.toLong()))
        // The others stay as they were
        assertTrue(data.isPlayerButtonEnabled(PlayerTweaksData.PLAYER_BUTTON_NEXT_FRAME.toLong()))
        assertFalse(data.isPlayerButtonEnabled(PlayerTweaksData.PLAYER_BUTTON_PLAYBACK_QUEUE.toLong()))
        // Saved right away
        assertEquals(
            OLD_BUTTONS or PlayerTweaksData.PLAYER_BUTTON_NEXT_FRAME.toLong() or PlayerTweaksData.PLAYER_BUTTON_TIMESTAMPS.toLong(),
            savedButtons()
        )
    }

    @Test
    fun turnedOffStaysOff() {
        saveButtons(OLD_BUTTONS)
        getData().setPlayerButtonDisabled(PlayerTweaksData.PLAYER_BUTTON_TIMESTAMPS.toLong())
        restart()

        assertFalse(getData().isPlayerButtonEnabled(PlayerTweaksData.PLAYER_BUTTON_TIMESTAMPS.toLong()))
    }

    /**
     * A new user that turns it off: the defaults had it, so it was never turned on, but it's marked as added all the same
     */
    @Test
    fun turnedOffByANewUserStaysOff() {
        getData().setPlayerButtonDisabled(PlayerTweaksData.PLAYER_BUTTON_TIMESTAMPS.toLong())
        restart()

        assertFalse(getData().isPlayerButtonEnabled(PlayerTweaksData.PLAYER_BUTTON_TIMESTAMPS.toLong()))
    }

    @Test
    fun eachAccountTurnsItOnOnce() {
        selectAccount(FIRST_ACCOUNT)
        saveButtons(OLD_BUTTONS)
        getData().setPlayerButtonDisabled(PlayerTweaksData.PLAYER_BUTTON_TIMESTAMPS.toLong())
        ShadowLooper.shadowMainLooper().idle() // saved before the account changes

        selectAccount(SECOND_ACCOUNT)
        saveButtons(OLD_BUTTONS)

        // Turned on for this one too, though the other one turned it off
        assertTrue(getData().isPlayerButtonEnabled(PlayerTweaksData.PLAYER_BUTTON_TIMESTAMPS.toLong()))

        selectAccount(FIRST_ACCOUNT)

        assertFalse(getData().isPlayerButtonEnabled(PlayerTweaksData.PLAYER_BUTTON_TIMESTAMPS.toLong()))
    }

    /**
     * Copying another account's settings copies whether it was turned on already: turned off there, it stays off, though this
     * account's settings are from a version before the button
     */
    @Test
    fun copiedSettingsKeepItOff() {
        val prefs = getPrefs()

        selectAccount(FIRST_ACCOUNT)
        getData().setPlayerButtonDisabled(PlayerTweaksData.PLAYER_BUTTON_TIMESTAMPS.toLong())
        ShadowLooper.shadowMainLooper().idle() // saved before the account changes

        selectAccount(SECOND_ACCOUNT)
        saveButtons(OLD_BUTTONS)
        prefs.setProfileData(PlayerTweaksData.PLAYER_BUTTONS_ADDED_DATA, "")
        prefs.copyProfileData(FIRST_ACCOUNT)

        assertFalse(getData().isPlayerButtonEnabled(PlayerTweaksData.PLAYER_BUTTON_TIMESTAMPS.toLong()))
    }

    @Test
    fun videoLinksOffForANewUser() {
        assertFalse(getData().isPlayerButtonEnabled(PlayerTweaksData.PLAYER_BUTTON_VIDEO_LINKS))
        // Only the defaults: nothing to save
        assertTrue(TextUtils.isEmpty(getPrefs().getProfileData(PlayerTweaksData.PLAYER_BUTTONS2_DATA)))
    }

    /**
     * Saved by the version of the Timestamps button, which was turned off: Video links is on, Timestamps stays off
     */
    @Test
    fun videoLinksOnForTheButtonsOfTheTimestampsVersion() {
        saveTimestampsVersionButtons(OLD_BUTTONS)

        val data = getData()

        assertTrue(data.isPlayerButtonEnabled(PlayerTweaksData.PLAYER_BUTTON_VIDEO_LINKS))
        assertFalse(data.isPlayerButtonEnabled(PlayerTweaksData.PLAYER_BUTTON_TIMESTAMPS.toLong()))
        assertEquals(OLD_BUTTONS, savedButtons())
    }

    @Test
    fun videoLinksTurnedOffStaysOff() {
        saveTimestampsVersionButtons(OLD_BUTTONS or PlayerTweaksData.PLAYER_BUTTON_TIMESTAMPS.toLong())
        getData().setPlayerButtonDisabled(PlayerTweaksData.PLAYER_BUTTON_VIDEO_LINKS)
        restart()

        val data = getData()

        assertFalse(data.isPlayerButtonEnabled(PlayerTweaksData.PLAYER_BUTTON_VIDEO_LINKS))
        // The first field is kept as it was
        assertTrue(data.isPlayerButtonEnabled(PlayerTweaksData.PLAYER_BUTTON_TIMESTAMPS.toLong()))
        assertEquals(OLD_BUTTONS or PlayerTweaksData.PLAYER_BUTTON_TIMESTAMPS.toLong(), savedButtons())
        assertEquals("0", getPrefs().getProfileData(PlayerTweaksData.PLAYER_BUTTONS2_DATA))
    }

    /**
     * The clocks button isn't on by default (turned on in Time options or the player buttons), and is saved in the second field
     */
    @Test
    fun clocksButtonOffByDefaultAndSavedInTheSecondField() {
        assertFalse(getData().isPlayerButtonEnabled(PlayerTweaksData.PLAYER_BUTTON_CLOCKS))

        getData().setPlayerButtonEnabled(PlayerTweaksData.PLAYER_BUTTON_CLOCKS)
        restart()

        val data = getData()

        assertTrue(data.isPlayerButtonEnabled(PlayerTweaksData.PLAYER_BUTTON_CLOCKS))
        assertFalse(data.isPlayerButtonEnabled(PlayerTweaksData.PLAYER_BUTTON_VIDEO_LINKS))
        assertEquals(
            (PlayerTweaksData.PLAYER_BUTTON_CLOCKS ushr 32).toString(),
            getPrefs().getProfileData(PlayerTweaksData.PLAYER_BUTTONS2_DATA)
        )
    }

    /**
     * A button of one field turned off keeps the buttons of the other
     */
    @Test
    fun fieldsApart() {
        val data = getData()

        data.setPlayerButtonEnabled(PlayerTweaksData.PLAYER_BUTTON_VIDEO_LINKS)
        data.setPlayerButtonDisabled(PlayerTweaksData.PLAYER_BUTTON_TIMESTAMPS.toLong())

        assertTrue(data.isPlayerButtonEnabled(PlayerTweaksData.PLAYER_BUTTON_VIDEO_LINKS))

        data.setPlayerButtonEnabled(PlayerTweaksData.PLAYER_BUTTON_TIMESTAMPS.toLong())
        data.setPlayerButtonDisabled(PlayerTweaksData.PLAYER_BUTTON_VIDEO_LINKS)

        assertTrue(data.isPlayerButtonEnabled(PlayerTweaksData.PLAYER_BUTTON_TIMESTAMPS.toLong()))
        assertFalse(data.isPlayerButtonEnabled(PlayerTweaksData.PLAYER_BUTTON_TIMESTAMPS.toLong() or PlayerTweaksData.PLAYER_BUTTON_VIDEO_LINKS))
    }

    /**
     * All of them off (as Child mode does), then the defaults back
     */
    @Test
    fun allOffAndTheDefaultsBack() {
        val data = getData()

        data.setPlayerButtonDisabled(Long.MAX_VALUE)

        assertFalse(data.isPlayerButtonEnabled(PlayerTweaksData.PLAYER_BUTTON_VIDEO_LINKS))
        assertFalse(data.isPlayerButtonEnabled(PlayerTweaksData.PLAYER_BUTTON_SEARCH.toLong()))

        data.setPlayerButtonEnabled(PlayerTweaksData.PLAYER_BUTTON_DEFAULT)

        assertTrue(data.isPlayerButtonEnabled(PlayerTweaksData.PLAYER_BUTTON_DEFAULT))
    }

    /**
     * The first field's marks stay an int: a version before the second field reads them. Video links isn't marked: the second field
     * came with it, so it's never turned on again.
     */
    @Test
    fun addedMarksOfEachField() {
        saveButtons(OLD_BUTTONS)
        getData()

        assertEquals(PlayerTweaksData.PLAYER_BUTTON_TIMESTAMPS.toString(), getPrefs().getProfileData(PlayerTweaksData.PLAYER_BUTTONS_ADDED_DATA))
        assertTrue(TextUtils.isEmpty(getPrefs().getProfileData(PlayerTweaksData.PLAYER_BUTTONS2_ADDED_DATA)))
    }

    /**
     * The storage sync wrote the second field (see SyncedSettings): read again
     */
    @Test
    fun secondFieldSynced() {
        val data = getData()

        getPrefs().setProfileData(PlayerTweaksData.PLAYER_BUTTONS2_DATA, "0")
        getPrefs().onProfileDataSynced(setOf(PlayerTweaksData.PLAYER_BUTTONS2_DATA))
        ShadowLooper.shadowMainLooper().idle()

        assertFalse(data.isPlayerButtonEnabled(PlayerTweaksData.PLAYER_BUTTON_VIDEO_LINKS))
    }

    companion object {
        private val FIRST_ACCOUNT = TestAccounts.FIRST
        private val SECOND_ACCOUNT = TestAccounts.SECOND

        /**
         * Saved by a version before the Timestamps button: the defaults of then, without the button
         */
        private val OLD_BUTTONS = PlayerTweaksData.PLAYER_BUTTON_DEFAULT and PlayerTweaksData.PLAYER_BUTTON_TIMESTAMPS.toLong().inv()
        private const val BUTTONS_INDEX = 13
        private var sAccount: Account? = null

        /**
         * The buttons of the current account, as a version before the Timestamps button saved them: not marked as added
         */
        private fun saveButtons(buttons: Long) {
            val values = arrayOfNulls<String>(BUTTONS_INDEX + 1)
            values[BUTTONS_INDEX] = buttons.toString()
            getPrefs().setProfileData(PlayerTweaksData.VIDEO_PLAYER_TWEAKS_DATA, Helpers.mergeData(*values))
            getPrefs().setProfileData(PlayerTweaksData.PLAYER_BUTTONS_ADDED_DATA, "")
            getPrefs().setProfileData(PlayerTweaksData.PLAYER_BUTTONS2_DATA, "")
            getPrefs().setProfileData(PlayerTweaksData.PLAYER_BUTTONS2_ADDED_DATA, "")
            restart()
        }

        /**
         * As the version of the Timestamps button saved them, before the second field: Timestamps marked as added
         */
        private fun saveTimestampsVersionButtons(buttons: Long) {
            val values = arrayOfNulls<String>(BUTTONS_INDEX + 1)
            values[BUTTONS_INDEX] = buttons.toString()
            getPrefs().setProfileData(PlayerTweaksData.VIDEO_PLAYER_TWEAKS_DATA, Helpers.mergeData(*values))
            getPrefs().setProfileData(PlayerTweaksData.PLAYER_BUTTONS_ADDED_DATA, PlayerTweaksData.PLAYER_BUTTON_TIMESTAMPS.toString())
            getPrefs().setProfileData(PlayerTweaksData.PLAYER_BUTTONS2_DATA, "")
            getPrefs().setProfileData(PlayerTweaksData.PLAYER_BUTTONS2_ADDED_DATA, "")
            restart()
        }

        private fun savedButtons(): Long {
            val split = Helpers.splitData(getPrefs().getProfileData(PlayerTweaksData.VIDEO_PLAYER_TWEAKS_DATA))
            return Helpers.parseInt(split, BUTTONS_INDEX, -1).toLong()
        }

        private fun selectAccount(account: Account?) {
            sAccount = account
            getPrefs().onAccountChanged(account)
        }

        private fun restart() {
            ShadowLooper.shadowMainLooper().idle()
            // Reads the saved values again, as the next start does, for the same account
            getPrefs().onAccountChanged(sAccount)
        }

        private fun clearSaved() {
            val prefs = getPrefs()
            TestAccounts.clearSaved(prefs, PlayerTweaksData.VIDEO_PLAYER_TWEAKS_DATA)
            TestAccounts.clearSaved(prefs, PlayerTweaksData.PLAYER_BUTTONS_ADDED_DATA)
            TestAccounts.clearSaved(prefs, PlayerTweaksData.PLAYER_BUTTONS2_DATA)
            TestAccounts.clearSaved(prefs, PlayerTweaksData.PLAYER_BUTTONS2_ADDED_DATA)
            getPrefs().onAccountChanged(null) // reads the cleared values again
        }

        private fun getPrefs(): AppPrefs = AppPrefsEntryPoint.from(RuntimeEnvironment.getApplication())

        private fun getData(): PlayerTweaksData = PlayerTweaksDataEntryPoint.from(RuntimeEnvironment.getApplication())
    }
}
