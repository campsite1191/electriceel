package com.campsite1191.cove.manager

import android.content.Context
import android.os.Bundle
import com.campsite1191.cove.di.PlaybackEntryPoint
import com.campsite1191.cove.di.VideoStateServiceEntryPoint
import com.campsite1191.cove.di.ViewManagerEntryPoint
import com.campsite1191.cove.model.Video
import com.campsite1191.cove.playback.models.service.VideoStateService
import com.campsite1191.cove.playback.models.service.VideoStateService.State

class CrashRestorer(context: Context?, savedState: Bundle?) {
    private var selectedHeaderIndex = -1
    private var selectedVideo: Video? = null
    private var isPlayerInForeground = false
    private val context: Context = requireNotNull(context).applicationContext

    fun interface OnRestoreHeader {
        fun onRestore(selectedHeaderIndex: Int, selectedVideo: Video?)
    }

    init {
        this.init(savedState)
    }

    private fun init(savedState: Bundle?) {
        if (savedState == null) {
            return
        }

        selectedHeaderIndex = savedState.getInt(SELECTED_HEADER_INDEX, -1)
        selectedVideo = Video.fromString(savedState.getString(SELECTED_VIDEO))
        isPlayerInForeground = savedState.getBoolean(IS_PLAYER_IN_FOREGROUND, false)
    }

    fun persistHeaderIndex(outState: Bundle, selectedPosition: Int) {
        // multiple crashes without user interaction
        val position = if (selectedPosition == -1) selectedHeaderIndex else selectedPosition
        outState.putInt(SELECTED_HEADER_INDEX, position)
    }

    fun persistVideo(outState: Bundle, currentVideo: Video?) {
        // multiple crashes without user interaction
        val video = currentVideo ?: selectedVideo

        if (video != null) {
            outState.putString(SELECTED_VIDEO, video.toString())
        }
        outState.putBoolean(IS_PLAYER_IN_FOREGROUND, ViewManagerEntryPoint.from(context).isPlayerInForeground())
    }

    fun restorePlayback() {
        if (isPlayerInForeground && PlaybackEntryPoint.from(context).playerProp == null) {
            val stateService = VideoStateServiceEntryPoint.from(context)
            val isVideoStateSynced = selectedVideo == null || stateService.getByVideoId(selectedVideo?.videoId) != null
            val lastState: State? = stateService.lastState
            openVideo(if (lastState != null && isVideoStateSynced) lastState.video else selectedVideo)
        }

        // Restore can be called only once
        isPlayerInForeground = false
    }

    fun restoreHeader(onRestoreHeader: OnRestoreHeader) {
        if (selectedHeaderIndex != -1) {
            onRestoreHeader.onRestore(selectedHeaderIndex, selectedVideo)
        }

        // Restore can be called only once
        selectedHeaderIndex = -1
    }

    private fun openVideo(video: Video?) {
        if (video != null) {
            video.fromCrashRestorer = true // tell the state controller to not reset the position
        }

        PlaybackEntryPoint.from(context).openVideo(video)
    }

    companion object {
        private const val SELECTED_HEADER_INDEX = "SelectedHeaderIndex"
        private const val SELECTED_VIDEO = "SelectedVideo"
        private const val IS_PLAYER_IN_FOREGROUND = "IsPlayerInForeground"
    }
}
