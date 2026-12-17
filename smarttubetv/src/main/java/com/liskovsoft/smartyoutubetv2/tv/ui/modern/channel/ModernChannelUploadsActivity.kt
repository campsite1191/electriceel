package com.liskovsoft.smartyoutubetv2.tv.ui.modern.channel

import android.os.Bundle
import android.view.KeyEvent
import android.widget.FrameLayout
import com.liskovsoft.smartyoutubetv2.tv.R
import com.liskovsoft.smartyoutubetv2.tv.ui.common.LeanbackActivity
import com.liskovsoft.smartyoutubetv2.tv.ui.modern.common.ModernColorScheme

class ModernChannelUploadsActivity : LeanbackActivity() {
    private var fragment: ModernChannelUploadsFragment? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val container = FrameLayout(this).apply { id = R.id.modern_browse_container }
        setContentView(container)

        fragment = supportFragmentManager.findFragmentByTag(FRAGMENT_TAG) as? ModernChannelUploadsFragment

        if (fragment == null) {
            fragment = ModernChannelUploadsFragment()
            supportFragmentManager.beginTransaction()
                .replace(R.id.modern_browse_container, fragment!!, FRAGMENT_TAG)
                .commitNow()
        }
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (event.action == KeyEvent.ACTION_DOWN && event.keyCode == KeyEvent.KEYCODE_DPAD_UP &&
            fragment?.onUpKey() == true
        ) {
            return true
        }

        return super.dispatchKeyEvent(event)
    }

    override fun onBackPressed() {
        if (fragment?.onBackPressed() == true) {
            return
        }

        super.onBackPressed()
    }

    override fun initTheme() {
        setTheme(R.style.Theme_Modern)
        ModernColorScheme.apply(this)
    }

    override fun finishReally() {
        super.finishReally()
        fragment?.onFinish()
    }

    companion object {
        private const val FRAGMENT_TAG = "modern_channel_uploads"
    }
}
