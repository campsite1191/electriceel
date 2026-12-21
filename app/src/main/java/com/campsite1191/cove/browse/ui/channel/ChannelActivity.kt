package com.campsite1191.cove.browse.ui.channel

import android.os.Bundle
import com.campsite1191.cove.R
import com.campsite1191.cove.ui.common.LeanbackActivity
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class ChannelActivity : LeanbackActivity() {
    private var fragment: ChannelFragment? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.fragment_channel)
        fragment = supportFragmentManager.findFragmentById(R.id.channel_fragment) as ChannelFragment?
    }

    override fun finishReally() {
        super.finishReally()

        fragment?.onFinish()
    }
}
