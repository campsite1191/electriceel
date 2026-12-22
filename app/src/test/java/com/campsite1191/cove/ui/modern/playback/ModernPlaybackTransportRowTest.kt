package com.campsite1191.cove.ui.modern.playback

import android.app.Activity
import android.app.Application
import android.view.LayoutInflater
import android.view.View
import com.campsite1191.cove.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.ConscryptMode

/**
 * The modern controls row keeps what the transport presenter binds, but the View description card never draws: the Compose
 * top bar shows the title and the metadata line (see ModernPlaybackFragment).
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31], application = Application::class, qualifiers = "w960dp-h540dp-mdpi")
@ConscryptMode(ConscryptMode.Mode.OFF)
class ModernPlaybackTransportRowTest {
    @Test
    fun descriptionCard_isGoneWithItsBoundViewsKept() {
        val activity = Robolectric.buildActivity(Activity::class.java).setup().get()
        activity.setTheme(R.style.Theme_Modern_Player)

        val row = LayoutInflater.from(activity).inflate(R.layout.playback_transport_row, null)
        val card = row.findViewById<View>(R.id.controls_card)

        assertNotNull(card)
        // GONE from inflation: not only once the first layout hid it
        assertEquals(View.GONE, card.visibility)
        // The row presenter binds these on every bind: they stay in the layout, hidden with the card
        assertNotNull(row.findViewById<View>(R.id.image))
        assertNotNull(row.findViewById<View>(R.id.description_dock))
    }
}
