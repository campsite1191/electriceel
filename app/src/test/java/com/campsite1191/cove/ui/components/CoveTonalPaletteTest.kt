package com.campsite1191.cove.ui.components

import android.content.Context
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.core.content.ContextCompat
import androidx.test.core.app.ApplicationProvider
import com.campsite1191.cove.R
import com.campsite1191.cove.di.MainUIDataEntryPoint
import com.campsite1191.cove.ui.main.MainApplication
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31], application = MainApplication::class, qualifiers = "w960dp-h540dp-mdpi")
class CoveTonalPaletteTest {
    private val context: Context = ApplicationProvider.getApplicationContext()

    @Test
    fun allSchemesProduceDistinctTonalContainersAndSafeContrast() {
        val schemes = MainUIDataEntryPoint.from(context).colorSchemes
        for (scheme in schemes) {
            val themed = ColorScheme.schemeThemed(context, scheme.id)
            val palette = Palette(
                primary = Color(ColorScheme.textPrimary(themed)),
                secondary = Color(ColorScheme.textSecondary(themed)),
                headerUnfocused = Color(ColorScheme.textHeaderUnfocused(themed)),
                inactive = Color(ColorScheme.iconInactive(themed)),
                focusedPill = Color(ColorScheme.focusedPill(themed)),
                onFocusedPill = Color(ColorScheme.onFocusedPill(themed)),
                surface10 = Color(ColorScheme.surface10(themed)),
                surface20 = Color(ColorScheme.surface20(themed)),
                surface30 = Color(ColorScheme.surface30(themed)),
                accent = Color(ColorScheme.accent(themed)),
                onAccent = Color(ColorScheme.onAccent(themed)),
                focusRing = Color(ColorScheme.focusRing(themed)),
                brand = Color(ColorScheme.brand(themed)),
                background = Color(ColorScheme.background(themed)),
                liveBadge = Color(ContextCompat.getColor(themed, R.color.dark_red)),
                durationBadge = Color(ContextCompat.getColor(themed, R.color.duration_bg)),
                thumbPlaceholder = Color(ContextCompat.getColor(themed, R.color.surface_thumb_placeholder))
            )

            val cs = palette.toExpressiveColorScheme()
            val isOled = palette.background == Color.Black

            if (isOled) {
                assertEquals("OLED background ${scheme.id}", Color.Black, cs.background)
                assertEquals("OLED surface ${scheme.id}", Color.Black, cs.surface)
                assertEquals("OLED surfaceContainerLowest ${scheme.id}", Color.Black, cs.surfaceContainerLowest)
                assertTrue("OLED surfaceContainerLow above crush ${scheme.id}", cs.surfaceContainerLow.luminance() >= 0.005f)
            } else {
                assertTrue("Non-OLED surfaceLowest < surfaceLow ${scheme.id}", cs.surfaceContainerLowest.luminance() < cs.surfaceContainerLow.luminance())
            }

            assertTrue("surfaceContainerLow < surfaceContainer ${scheme.id}", cs.surfaceContainerLow.luminance() < cs.surfaceContainer.luminance())
            assertTrue("surfaceContainer < surfaceContainerHigh ${scheme.id}", cs.surfaceContainer.luminance() < cs.surfaceContainerHigh.luminance())
            assertTrue("surfaceContainerHigh < surfaceContainerHighest ${scheme.id}", cs.surfaceContainerHigh.luminance() < cs.surfaceContainerHighest.luminance())

            assertNotEquals("Anti-bloom inverseSurface != pure white ${scheme.id}", Color.White, cs.inverseSurface)
            assertTrue("onSurface contrast >= 7.0 ${scheme.id}", contrastRatio(cs.onSurface, cs.background) >= 7.0f)
            assertTrue("onSurfaceVariant contrast >= 4.5 ${scheme.id}", contrastRatio(cs.onSurfaceVariant, cs.background) >= 4.5f)
            assertTrue("inverseSurface AAA contrast >= 10.0 ${scheme.id}", contrastRatio(cs.inverseSurface, cs.inverseOnSurface) >= 10.0f)
            assertTrue("primaryContainer contrast >= 4.5 ${scheme.id}", contrastRatio(cs.onPrimaryContainer, cs.primaryContainer) >= 4.5f)
            assertTrue("primary contrast >= 4.5 ${scheme.id}", contrastRatio(cs.onPrimary, cs.primary) >= 4.5f)
        }
    }
}
