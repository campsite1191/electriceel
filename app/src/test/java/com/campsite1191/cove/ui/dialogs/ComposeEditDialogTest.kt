package com.campsite1191.cove.ui.dialogs

import android.os.Looper
import androidx.activity.ComponentActivity
import com.campsite1191.cove.R
import com.campsite1191.cove.util.SimpleEditDialog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowDialog

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w960dp-h540dp-xhdpi")
class ComposeEditDialogTest {

    @Test
    fun simpleEditDialog_showsComposeDialog_andRunsDismissCallback() {
        val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        activity.setTheme(R.style.Theme_Cove)

        var dismissed = false
        SimpleEditDialog.show(
            activity,
            "Rename",
            "Enter name",
            "Initial",
            { true },
            { dismissed = true }
        )
        shadowOf(Looper.getMainLooper()).idle()

        val dialog = ShadowDialog.getLatestDialog()
        assertTrue(dialog != null && dialog.isShowing)
        assertFalse(dismissed)

        dialog!!.dismiss()
        shadowOf(Looper.getMainLooper()).idle()
        assertEquals(true, dismissed)
    }
}
