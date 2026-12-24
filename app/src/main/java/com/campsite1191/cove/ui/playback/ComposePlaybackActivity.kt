package com.campsite1191.cove.ui.playback

import android.view.KeyEvent
import com.campsite1191.cove.R
import com.campsite1191.cove.playback.ui.PlaybackActivity
import com.campsite1191.cove.ui.components.ColorScheme
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class ComposePlaybackActivity : PlaybackActivity() {
    override fun getContentLayoutId(): Int = R.layout.fragment_playback

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        val fragment = supportFragmentManager.findFragmentById(R.id.playback_controls_fragment)

        if (dispatchCardKey(event)) {
            return true
        }

        if (fragment is ComposePlaybackFragment && fragment.dispatchShortsKey(event)) {
            return true
        }

        if (fragment is ComposePlaybackFragment && fragment.dispatchNavigationKey(event)) {
            return true
        }

        return super.dispatchKeyEvent(event)
    }

    override fun initTheme() {
        setTheme(R.style.Theme_Modern_Player)
        ColorScheme.applyKeepingWindow(this)
    }
}
