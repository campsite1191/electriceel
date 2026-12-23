package com.campsite1191.cove.config.prefs

import com.campsite1191.cove.di.AppPrefsEntryPoint

import com.campsite1191.cove.di.GeneralDataEntryPoint

import com.campsite1191.cove.util.Utils

import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull

/**
 * The changelog the in-app updater saved is shown with the version it's of only (see Settings - About)
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31])
class GeneralDataChangelogTest {
    @Before
    fun setUp() {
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
    fun installedVersion_hasItsChangelog() {
        val data = getData()
        data.setChangelog(CHANGES, "32.80.9.3")

        repeat(2) {
            assertEquals(CHANGES, data.getChangelog("32.80.9.3"))

            data.persistPendingData()
            data.onProfileChanged() // read again
        }
    }

    /**
     * Another version installed (not by the in-app updater, which saves the changelog): the saved one is an older version's
     */
    @Test
    fun anotherVersion_hasNone() {
        val data = getData()
        data.setChangelog(CHANGES, "32.80.9.3")
        data.persistPendingData()
        data.onProfileChanged()

        assertNull(data.getChangelog("32.81.0.0"))
    }

    private fun clearSaved() {
        TestAccounts.clearSaved(getPrefs(), GeneralData.GENERAL_DATA)
        getData().onProfileChanged()
    }

    private fun getPrefs(): AppPrefs =
        AppPrefsEntryPoint.from(RuntimeEnvironment.getApplication())

    private fun getData(): GeneralData =
        GeneralDataEntryPoint.from(RuntimeEnvironment.getApplication())

    private companion object {
        val CHANGES: List<String> = listOf("Fixed one thing", "Added another")
    }
}
