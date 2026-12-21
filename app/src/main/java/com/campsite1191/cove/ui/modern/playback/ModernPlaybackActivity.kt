package com.campsite1191.cove.ui.modern.playback

import android.view.KeyEvent
import com.campsite1191.cove.R
import com.campsite1191.cove.ui.modern.common.ModernColorScheme
import com.campsite1191.cove.playback.ui.PlaybackActivity
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class ModernPlaybackActivity : PlaybackActivity() {
    override fun getContentLayoutId(): Int = R.layout.modern_fragment_playback

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        val fragment = supportFragmentManager.findFragmentById(R.id.playback_controls_fragment)

        if (dispatchCardKey(event)) {
            return true
        }

        if (fragment is ModernPlaybackFragment && fragment.dispatchShortsKey(event)) {
            return true
        }

        if (fragment is ModernPlaybackFragment && fragment.dispatchNavigationKey(event)) {
            return true
        }

        return super.dispatchKeyEvent(event)
    }

    override fun initTheme() {
        setTheme(R.style.Theme_Modern_Player)
        ModernColorScheme.applyKeepingWindow(this)
    }
}
