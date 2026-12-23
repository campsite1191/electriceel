package com.campsite1191.cove.ui.webbrowser

import android.os.Bundle
import com.campsite1191.cove.R
import com.campsite1191.cove.ui.common.LeanbackActivity
import com.campsite1191.cove.util.helpers.MessageHelpers
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class WebBrowserActivity : LeanbackActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Caused by android.app.Fragment$InstantiationException
        // Trying to instantiate a class com.campsite1191.cove.ui.webbrowser.WebBrowserFragment that is not a Fragment
        // WebBrowserFragment is not a Fragment: ClassCastException or Fragment.InstantiationException
        try {
            setContentView(R.layout.fragment_webbrowser)
        } catch (e: Exception) {
            e.printStackTrace()
            MessageHelpers.showMessage(this, e.message)
            finish()
        }
    }
}
