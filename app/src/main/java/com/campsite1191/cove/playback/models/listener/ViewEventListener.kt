package com.campsite1191.cove.playback.models.listener

interface ViewEventListener {
    fun onViewCreated()
    fun onViewDestroyed()
    fun onViewPaused()
    fun onViewResumed()
}
