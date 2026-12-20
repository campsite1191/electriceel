package com.liskovsoft.smartyoutubetv2.tv.ui.channel

import android.os.Bundle
import com.liskovsoft.smartyoutubetv2.tv.R
import com.liskovsoft.smartyoutubetv2.tv.ui.common.LeanbackActivity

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
