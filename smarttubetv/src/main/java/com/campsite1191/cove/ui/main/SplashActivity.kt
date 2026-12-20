package com.campsite1191.cove.ui.main

import android.content.Intent
import android.os.Bundle
import com.campsite1191.cove.smartyoutubetv2.common.app.presenters.SplashPresenter
import com.campsite1191.cove.smartyoutubetv2.common.app.views.PlaybackView
import com.campsite1191.cove.smartyoutubetv2.common.app.views.SplashView
import com.campsite1191.cove.smartyoutubetv2.common.app.views.ViewManager
import com.campsite1191.cove.smartyoutubetv2.common.autoframerate.ModeSyncManager
import com.campsite1191.cove.smartyoutubetv2.common.misc.MotherActivity

class SplashActivity : MotherActivity(), SplashView {
    private var newIntent: Intent? = null
    private lateinit var presenter: SplashPresenter

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // FIX: shown at a start from the launcher or a link, asking for no mode it took the display out of the mode kept after the
        // player (see ModeSyncManager#keepMode). Not over the player: its mode is the AFR's (see
        // SplashPresenter#releasePlayerDisplayMode). The screen below, not the presenter's view: a card's preview stays its view.
        if (ViewManager.instance(this).topView != PlaybackView::class.java) {
            ModeSyncManager.instance().register(this)
        }

        newIntent = intent

        presenter = SplashPresenter.instance(this)
        presenter.setView(this)
        presenter.onViewInitialized()

        //finish();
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

    override fun getNewIntent(): Intent? {
        return newIntent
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
