package com.liskovsoft.smartyoutubetv2.common.app.models.playback.listener

interface ViewEventListener {
    fun onViewCreated()
    fun onViewDestroyed()
    fun onViewPaused()
    fun onViewResumed()
}
