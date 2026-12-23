package com.campsite1191.cove.ui.main

import android.content.Intent
import android.os.Bundle
import com.campsite1191.cove.manager.MotherActivity
import com.campsite1191.cove.playback.autoframerate.ModeSyncManager
import com.campsite1191.cove.presenter.SplashPresenter
import com.campsite1191.cove.view.PlaybackView
import com.campsite1191.cove.view.SplashView
import com.campsite1191.cove.view.ViewManager
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class SplashActivity :
    MotherActivity(),
    SplashView {
    override var newIntent: Intent? = null

    @Inject lateinit var presenter: SplashPresenter

    @Inject lateinit var viewManagerService: ViewManager

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // FIX: shown at a start from the launcher or a link, asking for no mode it took the display out of the mode kept after the
        // player (see ModeSyncManager#keepMode). Not over the player: its mode is the AFR's (see
        // SplashPresenter#releasePlayerDisplayMode). The screen below, not the presenter's view: a card's preview stays its view.
        if (viewManagerService.topView != PlaybackView::class.java) {
            ModeSyncManager.instance().register(this)
        }

        newIntent = intent

        presenter.view = this
        presenter.onViewInitialized()

        // finish();
    }

    override fun isRecreatedOnThemeOrLocaleChange(): Boolean {
        // Recreating would run the start-up intent again (e.g. the account from the intent picked after the master password)
        return false
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)

        newIntent = intent

        presenter.onViewInitialized()
    }

    override fun onDestroy() {
        super.onDestroy()
        ModeSyncManager.instance().unregister(this)
        presenter.onViewDestroyed()
    }

    override fun finishView() {
        try {
            finish()
        } catch (e: NullPointerException) {
            // NullPointerException: Attempt to invoke virtual method 'void com.android.server.wm.DisplayContent.moveStack(com.android.server.wm.TaskStack, boolean)'
            e.printStackTrace()
        }
    }
}
