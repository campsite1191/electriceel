package com.campsite1191.cove.browse.ui.channeluploads

import android.os.Bundle
import android.view.KeyEvent
import com.campsite1191.cove.R
import com.campsite1191.cove.ui.common.LeanbackActivity
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class ChannelUploadsActivity : LeanbackActivity() {
    private var fragment: ChannelUploadsFragment? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.fragment_channel_uploads)
        fragment = supportFragmentManager.findFragmentById(R.id.channel_uploads_fragment) as ChannelUploadsFragment?
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        // Up from the first row goes to the buttons of the title (see ChannelUploadsFragment.onUpKey)
        if (event.action == KeyEvent.ACTION_DOWN && event.keyCode == KeyEvent.KEYCODE_DPAD_UP &&
            fragment?.onUpKey() == true) {
            return true
        }

        return super.dispatchKeyEvent(event)
    }

    override fun onBackPressed() {
        // The results of a search close first (see ChannelUploadsPresenter.onBack)
        if (fragment?.onBackPressed() == true) {
            return
        }

        super.onBackPressed()
    }

    override fun finishReally() {
        super.finishReally()

        fragment?.onFinish()
    }
}
