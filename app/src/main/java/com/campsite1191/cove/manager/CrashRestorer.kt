package com.campsite1191.cove.manager

import android.content.Context
import android.os.Bundle
import com.campsite1191.cove.model.Video
import com.campsite1191.cove.playback.models.service.VideoStateService
import com.campsite1191.cove.playback.models.service.VideoStateService.State
import com.campsite1191.cove.di.PlaybackEntryPoint
import com.campsite1191.cove.di.VideoStateServiceEntryPoint
import com.campsite1191.cove.di.ViewManagerEntryPoint

class CrashRestorer(context: Context?, savedState: Bundle?) {
    private var mSelectedHeaderIndex = -1
    private var mSelectedVideo: Video? = null
    private var mIsPlayerInForeground = false
    private val mContext: Context = context!!.applicationContext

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

        mSelectedHeaderIndex = savedState.getInt(SELECTED_HEADER_INDEX, -1)
        mSelectedVideo = Video.fromString(savedState.getString(SELECTED_VIDEO))
        mIsPlayerInForeground = savedState.getBoolean(IS_PLAYER_IN_FOREGROUND, false)
    }

    fun persistHeaderIndex(outState: Bundle, selectedPosition: Int) {
        // multiple crashes without user interaction
        val position = if (selectedPosition == -1) mSelectedHeaderIndex else selectedPosition
        outState.putInt(SELECTED_HEADER_INDEX, position)
    }

    fun persistVideo(outState: Bundle, currentVideo: Video?) {
        // multiple crashes without user interaction
        val video = currentVideo ?: mSelectedVideo

        if (video != null) {
            outState.putString(SELECTED_VIDEO, video.toString())
        }
        outState.putBoolean(IS_PLAYER_IN_FOREGROUND, ViewManagerEntryPoint.from(mContext).isPlayerInForeground())
    }

    fun restorePlayback() {
        if (mIsPlayerInForeground && PlaybackEntryPoint.from(mContext).getPlayer() == null) {
            val stateService = VideoStateServiceEntryPoint.from(mContext)
            val isVideoStateSynced = mSelectedVideo == null || stateService.getByVideoId(mSelectedVideo?.videoId) != null
            val lastState: State? = stateService.getLastState()
            openVideo(if (lastState != null && isVideoStateSynced) lastState.video else mSelectedVideo)
        }

        // Restore can be called only once
        mIsPlayerInForeground = false
    }

    fun restoreHeader(onRestoreHeader: OnRestoreHeader) {
        if (mSelectedHeaderIndex != -1) {
            onRestoreHeader.onRestore(mSelectedHeaderIndex, mSelectedVideo)
        }

        // Restore can be called only once
        mSelectedHeaderIndex = -1
    }

    private fun openVideo(video: Video?) {
        if (video != null) {
            video.fromCrashRestorer = true // tell the state controller to not reset the position
        }

        PlaybackEntryPoint.from(mContext).openVideo(video)
    }

    companion object {
        private const val SELECTED_HEADER_INDEX = "SelectedHeaderIndex"
        private const val SELECTED_VIDEO = "SelectedVideo"
        private const val IS_PLAYER_IN_FOREGROUND = "IsPlayerInForeground"
    }
}
