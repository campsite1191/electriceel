package com.campsite1191.cove.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The audio delay typed in its dialog (see AppDialogUtil#createAudioDelayCategory)
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31])
class AudioDelayInputTest {
    /**
     * The keyboards of many languages type a comma as the decimal separator: it was refused without a word
     */
    @Test
    fun aCommaIsADecimalSeparator() {
        assertEquals(500, AppDialogUtil.parseAudioDelayMs("0,5"))
        assertEquals(-250, AppDialogUtil.parseAudioDelayMs("-0,25"))
        assertEquals(1500, AppDialogUtil.parseAudioDelayMs("1,5"))
    }

    @Test
    fun aDotAndWholeSecondsAsBefore() {
        assertEquals(500, AppDialogUtil.parseAudioDelayMs("0.5"))
        assertEquals(2000, AppDialogUtil.parseAudioDelayMs("2"))
        assertEquals(0, AppDialogUtil.parseAudioDelayMs("0"))
        assertEquals(500, AppDialogUtil.parseAudioDelayMs(" 0.5 "))
    }

    @Test
    fun notANumberOrUnderAMillisecondIsRefused() {
        assertNull(AppDialogUtil.parseAudioDelayMs(null))
        assertNull(AppDialogUtil.parseAudioDelayMs(""))
        assertNull(AppDialogUtil.parseAudioDelayMs("abc"))
        assertNull(AppDialogUtil.parseAudioDelayMs("0,5,1"))
        assertNull(AppDialogUtil.parseAudioDelayMs("0.0001"))
        // Arabic-Indic digits: isNumeric takes them, Float.parseFloat throws
        assertNull(AppDialogUtil.parseAudioDelayMs("٠.٥"))
    }
}
