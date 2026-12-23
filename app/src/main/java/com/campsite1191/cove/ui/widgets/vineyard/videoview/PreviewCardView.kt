package com.campsite1191.cove.ui.widgets.vineyard.videoview

import android.content.Context
import android.util.AttributeSet
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.ProgressBar
import com.campsite1191.cove.R

class PreviewCardView(
    context: Context,
    attrs: AttributeSet?,
    defStyleAttr: Int
) : FrameLayout(context, attrs, defStyleAttr) {
    constructor(context: Context, attrs: AttributeSet?) : this(context, attrs, 0)

    constructor(context: Context) : this(context, null, 0)

    private lateinit var mainContainer: FrameLayout
    private lateinit var videoView: LoopingVideoView
    private lateinit var imageView: ImageView
    private lateinit var overlayView: View
    private lateinit var progressCard: ProgressBar
    private var videoUrl: String? = null

    init {
        init()
    }

    private fun init() {
        val view = inflate(context, R.layout.widget_preview_card, this)

        mainContainer = view.findViewById(R.id.main_container)
        videoView = view.findViewById(R.id.main_video)
        imageView = view.findViewById(R.id.main_image)
        overlayView = view.findViewById(R.id.view_overlay)
        progressCard = view.findViewById(R.id.progress_card)
    }

    fun setVideoUrl(videoUrl: String?) {
        this.videoUrl = videoUrl
    }

    fun getImageView(): ImageView = imageView

    fun setLoading() {
        overlayView.visibility = View.VISIBLE
        progressCard.visibility = View.VISIBLE
        videoView.visibility = View.VISIBLE
        videoView.setupMediaPlayer(
            videoUrl!!,
            LoopingVideoView.OnVideoReadyListener {
                overlayView.visibility = View.INVISIBLE
                progressCard.visibility = View.INVISIBLE
                imageView.visibility = View.INVISIBLE
            }
        )
    }

    fun setFinished() {
        videoView.visibility = View.INVISIBLE
        videoView.stopMediaPlayer()
        imageView.visibility = View.VISIBLE
        overlayView.visibility = View.INVISIBLE
        progressCard.visibility = View.INVISIBLE
    }
}
