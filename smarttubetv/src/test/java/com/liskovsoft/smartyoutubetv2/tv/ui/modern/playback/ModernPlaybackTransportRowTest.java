package com.liskovsoft.smartyoutubetv2.tv.ui.modern.playback;

import android.app.Activity;
import android.app.Application;
import android.view.LayoutInflater;
import android.view.View;

import com.liskovsoft.smartyoutubetv2.tv.R;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.ConscryptMode;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;

/**
 * The modern controls row keeps what the transport presenter binds, but the View description card never draws: the Compose
 * top bar shows the title and the metadata line (see ModernPlaybackFragment).
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 31, application = Application.class, qualifiers = "w960dp-h540dp-mdpi")
// The app's Conscrypt has no native library here, and no TLS is used
@ConscryptMode(ConscryptMode.Mode.OFF)
public class ModernPlaybackTransportRowTest {
    @Test
    public void descriptionCard_isGoneWithItsBoundViewsKept() {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        activity.setTheme(R.style.Theme_Modern_Player);

        View row = LayoutInflater.from(activity).inflate(R.layout.modern_playback_transport_row, null);
        View card = row.findViewById(R.id.controls_card);

        assertNotNull(card);
        // GONE from inflation: not only once the first layout hid it
        assertEquals(View.GONE, card.getVisibility());
        // The row presenter binds these on every bind: they stay in the layout, hidden with the card
        assertNotNull(row.findViewById(R.id.image));
        assertNotNull(row.findViewById(R.id.description_dock));
    }
}
