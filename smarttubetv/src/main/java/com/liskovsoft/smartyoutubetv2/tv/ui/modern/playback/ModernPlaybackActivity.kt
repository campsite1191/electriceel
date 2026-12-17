package com.liskovsoft.smartyoutubetv2.tv.ui.modern.playback

import android.view.KeyEvent
import com.liskovsoft.smartyoutubetv2.common.misc.KeyTrace
import com.liskovsoft.smartyoutubetv2.tv.R
import com.liskovsoft.smartyoutubetv2.tv.ui.modern.common.ModernColorScheme
import com.liskovsoft.smartyoutubetv2.tv.ui.playback.PlaybackActivity

class ModernPlaybackActivity : PlaybackActivity() {
    override fun getContentLayoutId(): Int = R.layout.modern_fragment_playback

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        val fragment = supportFragmentManager.findFragmentById(R.id.playback_controls_fragment)

        if (dispatchCardKey(event)) {
            return true
        }

        if (fragment is ModernPlaybackFragment && fragment.dispatchShortsKey(event)) {
            KeyTrace.onTaken(this, event)
            return true
        }

        if (fragment is ModernPlaybackFragment && fragment.dispatchNavigationKey(event)) {
            KeyTrace.onTaken(this, event)
            return true
        }

        return super.dispatchKeyEvent(event)
    }

    override fun initTheme() {
        setTheme(R.style.Theme_Modern_Player)
        ModernColorScheme.applyKeepingWindow(this)
    }
}
