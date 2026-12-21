package com.campsite1191.cove.ui.modern.common

import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaGroup
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaItem
import com.campsite1191.cove.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class ModernIconsTest {
    @Test
    fun knownSections_mapToOutlinedOrFilled() {
        assertEquals(R.drawable.modern_ic_home, ModernIcons.forSection(MediaGroup.TYPE_HOME, false))
        assertEquals(R.drawable.modern_ic_home_filled, ModernIcons.forSection(MediaGroup.TYPE_HOME, true))
        assertEquals(R.drawable.modern_ic_subscriptions, ModernIcons.forSection(MediaGroup.TYPE_SUBSCRIPTIONS, false))
        assertEquals(R.drawable.modern_ic_history_filled, ModernIcons.forSection(MediaGroup.TYPE_HISTORY, true))
        assertEquals(R.drawable.modern_ic_settings, ModernIcons.forSection(MediaGroup.TYPE_SETTINGS, false))
    }

    @Test
    fun unknownSection_mapsToPin() {
        assertEquals(R.drawable.modern_ic_push_pin, ModernIcons.forSection(123456, false))
        assertEquals(R.drawable.modern_ic_push_pin_filled, ModernIcons.forSection(123456, true))
    }

    @Test
    fun channelTabs_mapToTheirIcons() {
        assertEquals(R.drawable.modern_ic_smart_display, ModernIcons.forChannelTab(MediaItem.CHANNEL_TAB_VIDEOS))
        assertEquals(R.drawable.modern_ic_shorts, ModernIcons.forChannelTab(MediaItem.CHANNEL_TAB_SHORTS))
        assertEquals(R.drawable.modern_ic_sensors, ModernIcons.forChannelTab(MediaItem.CHANNEL_TAB_LIVE))
        assertEquals(R.drawable.modern_ic_podcasts, ModernIcons.forChannelTab(MediaItem.CHANNEL_TAB_PODCASTS))
        assertEquals(R.drawable.modern_ic_playlist_play, ModernIcons.forChannelTab(MediaItem.CHANNEL_TAB_PLAYLISTS))
        assertEquals(R.drawable.modern_ic_album, ModernIcons.forChannelTab(MediaItem.CHANNEL_TAB_RELEASES))
        assertEquals(R.drawable.modern_ic_school, ModernIcons.forChannelTab(MediaItem.CHANNEL_TAB_COURSES))
    }

    /**
     * A tab with an icon YouTube added since still has one, like the other tiles of the row
     */
    @Test
    fun unknownChannelTab_hasAGenericIcon() {
        assertEquals(R.drawable.modern_ic_video_library, ModernIcons.forChannelTab(MediaItem.CHANNEL_TAB_OTHER))
        assertNotEquals(0, ModernIcons.forChannelTab(123456))
    }
}
