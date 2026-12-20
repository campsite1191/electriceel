package com.campsite1191.cove.ui.dialogs

import android.os.Bundle
import com.campsite1191.cove.smartyoutubetv2.common.app.views.PlaybackView
import com.campsite1191.cove.smartyoutubetv2.common.app.views.ViewManager
import com.campsite1191.cove.smartyoutubetv2.common.autoframerate.ModeSyncManager

// Android 8 fallback
class AppDialogActivityOpaque : AppDialogActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // FIX: opaque, it covers the screen below and its window decides the display mode: asking for none, it took the display out of
        // the mode kept after the player (see ModeSyncManager#keepMode). Not over the player: its mode is the AFR's. The
        // screen below, not the presenter's view: a card's preview, or the player in PIP, stays its view (see EmbedPlayerView#canOpen).
        if (ViewManager.instance(this).topView != PlaybackView::class.java) {
            ModeSyncManager.instance().register(this)
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        ModeSyncManager.instance().unregister(this)
    }
}
