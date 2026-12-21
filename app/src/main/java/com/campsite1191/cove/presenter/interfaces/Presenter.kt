package com.campsite1191.cove.presenter.interfaces

import android.content.Context

interface Presenter<T> {
    var view: T?
    var context: Context?
    fun onViewInitialized()
    fun onViewDestroyed()
    fun onViewPaused()
    fun onViewResumed()
    fun onFinish()
}
