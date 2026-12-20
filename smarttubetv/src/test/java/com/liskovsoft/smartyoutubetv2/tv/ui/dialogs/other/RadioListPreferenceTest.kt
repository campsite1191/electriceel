package com.liskovsoft.smartyoutubetv2.tv.ui.dialogs.other

import android.app.Application
import android.content.Context
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.ConscryptMode

/**
 * The modern skin shows a radio list's value as its summary, and ListPreference formats summaries
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = Application::class)
// The app's Conscrypt has no native library here, and no TLS is used
@ConscryptMode(ConscryptMode.Mode.OFF)
class RadioListPreferenceTest {
    /**
     * Settings → Player → Audio: the volume's "100%" threw UnknownFormatConversionException while the row was bound,
     * so the Volume row and the Audio checkboxes after it were missing
     */
    @Test
    fun summaryWithPercentIsShownAsSet() {
        val pref = createVolumeList()

        pref.summary = "100%"

        assertEquals("100%", pref.summary.toString())
    }

    @Test
    fun summaryWithFormatSpecifiersIsShownAsSet() {
        val pref = createVolumeList()

        pref.summary = "%s %d 50%"

        assertEquals("%s %d 50%", pref.summary.toString())
    }

    @Test
    fun clearedSummaryIsNull() {
        val pref = createVolumeList()

        pref.summary = "100%"
        pref.summary = null

        assertNull(pref.summary)
    }

    private fun createVolumeList(): RadioListPreference {
        val pref = RadioListPreference(getContext())
        pref.entries = arrayOf<CharSequence>("95%", "100%", "105%")
        pref.entryValues = arrayOf<CharSequence>("a", "b", "c")
        pref.value = "b"
        return pref
    }

    private fun getContext(): Context {
        return RuntimeEnvironment.getApplication()
    }
}
