package com.campsite1191.cove.ui.widgets.vineyard.videoview

import android.content.Context
import android.media.MediaPlayer
import android.net.Uri
import android.util.AttributeSet
import android.widget.VideoView
import androidx.annotation.RequiresApi
import androidx.core.net.toUri

class LoopingVideoView : VideoView {
    private var mediaPlayer: MediaPlayer? = null

    constructor(context: Context) : super(context)

    constructor(context: Context, attrs: AttributeSet?) : super(context, attrs)

    constructor(context: Context, attrs: AttributeSet?, defStyleAttr: Int) : super(context, attrs, defStyleAttr)

    @RequiresApi(21)
    constructor(context: Context, attrs: AttributeSet?, defStyleAttr: Int, defStyleRes: Int) :
        super(context, attrs, defStyleAttr, defStyleRes)

    fun setupMediaPlayer(url: String, onVideoReadyListener: OnVideoReadyListener) {
        setOnPreparedListener { mp ->
            mediaPlayer = mp
            mp.setOnBufferingUpdateListener { _, percent ->
                if (percent > 20) onVideoReadyListener.onVideoReady()
            }
            mp.isLooping = true
            mp.setVolume(0f, 0f)
            mp.start()
        }
        setVideoURI(url.toUri())
    }

    fun stopMediaPlayer() {
        mediaPlayer?.release()
    }

    fun interface OnVideoReadyListener {
        fun onVideoReady()
    }
}
