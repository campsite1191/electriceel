package com.campsite1191.cove.view

import android.content.Intent

interface SplashView {
    val newIntent: Intent?
    fun finishView()

    fun isNavigationHost(): Boolean = false
}
