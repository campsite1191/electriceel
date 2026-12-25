package com.campsite1191.cove.config.prefs

import com.campsite1191.cove.config.prefs.common.DataChangeBase.OnDataChange
import com.campsite1191.cove.di.AppPrefsEntryPoint
import com.campsite1191.cove.di.GlobalPreferencesEntryPoint
import com.campsite1191.cove.di.SecondSubtitlesDataEntryPoint
import com.campsite1191.cove.media.mediaserviceinterfaces.oauth.Account
import com.campsite1191.cove.util.Utils
import com.campsite1191.cove.util.prefs.GlobalPreferences
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31])
class SecondSubtitlesDataTest {
    @Before
    fun setUp() {
        // Reaches this test application's graph: the legacy static helpers keep its context.
        GlobalPreferencesEntryPoint.from(RuntimeEnvironment.getApplication())
        prefsValue.onAccountChanged(null) // the anonymous account
        clearSaved()
    }

    @After
    fun tearDown() {
        Utils.mainHandler.removeCallbacksAndMessages(null)
        prefsValue.onAccountChanged(null)
        clearSaved()
    }

    @Test
    fun offByDefault() {
        assertNull(dataProp.language)
        assertNull(dataProp.name)
    }

    @Test
    fun languageSurvivesRestart() {
        dataProp.updateLanguage("zh-Hans", "Chinese (Simplified)")
        dataProp.persistNow()
        ShadowLooper.shadowMainLooper().idle()
        restart()

        assertEquals("zh-Hans", dataProp.language)
        assertEquals("Chinese (Simplified)", dataProp.name)
    }

    @Test
    fun turnedOff_hasNoName() {
        dataProp.updateLanguage("de", "German")
        dataProp.updateLanguage(null, "German")
        dataProp.persistNow()
        ShadowLooper.shadowMainLooper().idle()
        restart()

        assertNull(dataProp.language)
        assertNull(dataProp.name)
    }

    @Test
    fun eachAccountHasItsOwnLanguage() {
        val prefs = prefsValue
        val data = dataProp

        prefs.onAccountChanged(FIRST_ACCOUNT)
        data.updateLanguage("de", "German")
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
        val data = dataProp
        val heard = arrayOfNulls<String>(1)
        val listener = OnDataChange {
            if (heard[0] == null) {
                heard[0] = data.language
            }
        }
        data.registerOnChange(listener)

        data.updateLanguage("fr", "French")

        assertEquals("fr", heard[0])

        data.removeOnChange(listener)
    }

    private fun clearSaved() {
        TestAccounts.clearSaved(prefsValue, SecondSubtitlesData::class.java.simpleName)
        restart()
    }

    /**
     * Reads the saved values again: what the next start does
     */
    private fun restart() {
        prefsValue.onAccountChanged(null)
    }

    private val prefsValue: AppPrefs get() = AppPrefsEntryPoint.from(RuntimeEnvironment.getApplication())

    private val dataProp: SecondSubtitlesData get() = SecondSubtitlesDataEntryPoint.from(RuntimeEnvironment.getApplication())

    private companion object {
        val FIRST_ACCOUNT: Account = TestAccounts.FIRST
        val SECOND_ACCOUNT: Account = TestAccounts.SECOND
    }
}
