package com.campsite1191.cove.ui.components

import android.content.Context
import android.content.res.Configuration
import android.util.TypedValue
import androidx.appcompat.view.ContextThemeWrapper
import androidx.test.core.app.ApplicationProvider
import com.campsite1191.cove.R
import com.campsite1191.cove.config.prefs.MainUIData
import com.campsite1191.cove.di.MainUIDataEntryPoint
import com.campsite1191.cove.ui.main.MainApplication
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31], application = MainApplication::class, qualifiers = "w960dp-h540dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SchemesTest {
    private val context: Context = ApplicationProvider.getApplicationContext()

    @Test
    fun everyColorSchemeHasACoveOverlay() {
        for (scheme in MainUIDataEntryPoint.from(context).colorSchemes) {
            assertNotEquals("Scheme " + scheme.id, 0, ColorScheme.getOverlayResId(scheme.id))
        }
    }

    @Test
    fun coveOverlaysDiffer() {
        val overlays = ArrayList<Int>()
        for (scheme in MainUIDataEntryPoint.from(context).colorSchemes) {
            val overlay = ColorScheme.getOverlayResId(scheme.id)
            assertFalse("Scheme " + scheme.id, overlays.contains(overlay))
            overlays.add(overlay)
        }
    }

    @Test
    fun cardScreensKeepTheCoveBackground() {
        for (scheme in MainUIDataEntryPoint.from(context).colorSchemes) {
            val theme = context.resources.newTheme()
            theme.applyStyle(R.style.Theme_Cove, true)
            theme.applyStyle(ColorScheme.getOverlayResId(scheme.id), true)
            val expected = resolve(theme, R.attr.Background).data
            assertEquals("Scheme " + scheme.id, expected, resolve(theme, R.attr.shelfBackground).data)
            assertEquals("Scheme " + scheme.id, expected, resolve(theme, android.R.attr.windowBackground).data)
        }
    }

    private fun resolve(theme: android.content.res.Resources.Theme, attr: Int): TypedValue {
        val value = TypedValue()
        theme.resolveAttribute(attr, value, true)
        return value
    }
}
