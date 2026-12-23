package com.campsite1191.cove.config.prefs

import com.campsite1191.cove.config.prefs.common.DataChangeBase.OnDataChange
import com.campsite1191.cove.di.AppPrefsEntryPoint

import com.campsite1191.cove.di.GlobalPreferencesEntryPoint

import com.campsite1191.cove.di.SecondSubtitlesDataEntryPoint
import com.campsite1191.cove.media.mediaserviceinterfaces.oauth.Account
import com.campsite1191.cove.util.Utils
import com.campsite1191.cove.util.prefs.GlobalPreferences

import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31])
class SecondSubtitlesDataTest {
    @Before
    fun setUp() {
        // Reaches this test application's graph: the legacy static helpers keep its context.
        GlobalPreferencesEntryPoint.from(RuntimeEnvironment.getApplication())
        getPrefs().onAccountChanged(null) // the anonymous account
        clearSaved()
    }

    @After
    fun tearDown() {
        Utils.sHandler.removeCallbacksAndMessages(null)
        getPrefs().onAccountChanged(null)
        clearSaved()
    }

    @Test
    fun offByDefault() {
        assertNull(getData().language)
        assertNull(getData().name)
    }

    @Test
    fun languageSurvivesRestart() {
        getData().setLanguage("zh-Hans", "Chinese (Simplified)")
        getData().persistNow()
        ShadowLooper.shadowMainLooper().idle()
        restart()

        assertEquals("zh-Hans", getData().language)
        assertEquals("Chinese (Simplified)", getData().name)
    }

    @Test
    fun turnedOff_hasNoName() {
        getData().setLanguage("de", "German")
        getData().setLanguage(null, "German")
        getData().persistNow()
        ShadowLooper.shadowMainLooper().idle()
        restart()

        assertNull(getData().language)
        assertNull(getData().name)
    }

    @Test
    fun eachAccountHasItsOwnLanguage() {
        val prefs = getPrefs()
        val data = getData()

        prefs.onAccountChanged(FIRST_ACCOUNT)
        data.setLanguage("de", "German")
        ShadowLooper.shadowMainLooper().idle() // saved before the account changes

        prefs.onAccountChanged(SECOND_ACCOUNT)

        // Starts from the default, not the other account's value
        assertNull(data.language)

        prefs.onAccountChanged(FIRST_ACCOUNT)

        assertEquals("de", data.language)
    }

    /**
     * The language before the name: the controller reads the language on the first change (see SecondSubtitlesController)
     */
    @Test
    fun listenersHearTheLanguageFirst() {
        val data = getData()
        val heard = arrayOfNulls<String>(1)
        val listener = OnDataChange {
            if (heard[0] == null) {
                heard[0] = data.language
            }
        }
        data.setOnChange(listener)

        data.setLanguage("fr", "French")

        assertEquals("fr", heard[0])

        data.removeOnChange(listener)
    }

    private fun clearSaved() {
        TestAccounts.clearSaved(getPrefs(), SecondSubtitlesData::class.java.simpleName)
        restart()
    }

    /**
     * Reads the saved values again: what the next start does
     */
    private fun restart() {
        getPrefs().onAccountChanged(null)
    }

    private fun getPrefs(): AppPrefs =
        AppPrefsEntryPoint.from(RuntimeEnvironment.getApplication())

    private fun getData(): SecondSubtitlesData =
        SecondSubtitlesDataEntryPoint.from(RuntimeEnvironment.getApplication())

    private companion object {
        val FIRST_ACCOUNT: Account = TestAccounts.FIRST
        val SECOND_ACCOUNT: Account = TestAccounts.SECOND
    }
}
