package com.campsite1191.cove.ui.widgets.complexcardview

import android.content.Context
import android.graphics.Color
import android.util.AttributeSet
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.ImageView.ScaleType
import android.widget.ProgressBar
import android.widget.RelativeLayout
import android.widget.TextView
import coil3.dispose
import coil3.load
import coil3.request.CachePolicy
import com.campsite1191.cove.R
import com.campsite1191.cove.model.Video
import com.campsite1191.cove.ui.widgets.embedplayer.EmbedPlayerView
import com.campsite1191.cove.util.Utils
import java.lang.ref.WeakReference
import kotlin.properties.Delegates

class ComplexImageView : RelativeLayout {
    private var mainImage: ImageView? = null
    private var previewImage: ImageView? = null
    private var previewPlayer: EmbedPlayerView? = null
    private var previewContainer: FrameLayout by Delegates.notNull()
    private var progressBar: ProgressBar? = null
    private var badgeText: TextView? = null
    private var progressContainer: ViewGroup by Delegates.notNull()
    private var previewWidth = 0
    private var previewHeight = 0
    private var createAndStartPlayerRunnable: Runnable? = null
    private var videoRef: WeakReference<Video>? = null
    private var previewUrlIsEnabled = false
    private var muteEnabled = false

    constructor(context: Context) : super(context) {
        init()
    }

    constructor(context: Context, attrs: AttributeSet?) : super(context, attrs) {
        init()
    }

    constructor(context: Context, attrs: AttributeSet?, defStyleAttr: Int) : super(context, attrs, defStyleAttr) {
        init()
    }

    private fun init() {
        inflate(context, R.layout.text_badge_image_view, this)
        mainImage = findViewById(R.id.main_image)
        badgeText = findViewById(R.id.extra_text_badge)
        progressBar = findViewById(R.id.clip_progress)
        progressContainer = findViewById(R.id.clip_info)
        previewContainer = findViewById(R.id.preview_container)
    }

    /**
     * Main trick is to apply visibility to child image views<br></br>
     * The same trick the classic card used: the child image views follow this view's visibility.
     */
    override fun setVisibility(visibility: Int) {
        super.setVisibility(visibility)
        mainImage?.visibility = visibility
    }

    override fun onWindowFocusChanged(hasWindowFocus: Boolean) {
        super.onWindowFocusChanged(hasWindowFocus)

        if (!hasWindowFocus) {
            stopPlayback()
        }
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()

        stopPlayback()
    }

    /**
     * Sets the badge text.
     */
    fun updateBadgeText(text: String?) {
        val badge = badgeText ?: return
        if (text != null) {
            badge.text = text
            badge.visibility = View.VISIBLE
        } else {
            badge.visibility = View.INVISIBLE
        }
    }

    fun updateBadgeColor(color: Int) {
        badgeText?.setBackgroundColor(color)
    }

    /**
     * Sets the progress.
     */
    fun changeProgress(percent: Int) {
        val progress = progressBar ?: return
        if (percent > 0) {
            progress.progress = percent
            progress.visibility = View.VISIBLE
        } else {
            progress.visibility = View.INVISIBLE
        }
    }

    fun updatePreviewUrlEnabled(enabled: Boolean) {
        previewUrlIsEnabled = enabled
    }

    fun updatePreview(video: Video?) {
        if (video != null) {
            videoRef = WeakReference(video)
        }
    }

    fun updateMute(mute: Boolean) {
        muteEnabled = mute
    }

    fun startPlayback() {
        val video = video ?: return

        if (previewUrlIsEnabled) {
            val previewUrl = video.previewUrl ?: return

            if (previewImage == null) {
                val image = ImageView(context)
                image.scaleType = ScaleType.CENTER_CROP
                image.adjustViewBounds = true
                previewContainer.addView(image, FrameLayout.LayoutParams(previewWidth, previewHeight))
                previewContainer.visibility = View.VISIBLE
                previewImage = image
            }

            requireNotNull(previewImage).load(previewUrl) {
                // Ensure the preview animation starts at its beginning
                diskCachePolicy(CachePolicy.DISABLED)
                memoryCachePolicy(CachePolicy.DISABLED)
            }
        } else if (video.videoId != null) {
            val runnable: Runnable = createAndStartPlayerRunnable ?: Runnable(::createAndStartPlayer).also {
                createAndStartPlayerRunnable = it
            }

            Utils.postDelayed(runnable, PLAYER_START_DELAY_MS)
        }
    }

    private fun createAndStartPlayer() {
        val video = video ?: return

        if (previewPlayer == null) {
            val player = EmbedPlayerView(context)
            player.updateQuality(if (minOf(previewWidth, previewHeight) < 300) EmbedPlayerView.QUALITY_LOW else EmbedPlayerView.QUALITY_NORMAL)
            player.setUseController(false)
            player.updateMute(muteEnabled)
            player.setBackgroundColor(Color.BLACK)
            previewContainer.addView(player, FrameLayout.LayoutParams(previewWidth, previewHeight))
            previewContainer.visibility = View.VISIBLE
            previewPlayer = player
        }

        requireNotNull(previewPlayer).openVideo(video)
    }

    fun stopPlayback() {
        stopPlayback(false)
    }

    fun stopPlayback(stopImmediately: Boolean) {
        val video = video ?: return

        if (previewUrlIsEnabled) {
            if (video.previewUrl == null) {
                return
            }

            val image = previewImage
            if (image != null) {
                previewContainer.removeView(image)
                previewContainer.visibility = View.GONE
                image.setImageDrawable(null)
                image.dispose()
                previewImage = null
            }
        } else if (video.videoId != null) {
            createAndStartPlayerRunnable?.let { Utils.removeCallbacks(it) }

            val player = previewPlayer
            if (player != null) {
                previewContainer.visibility = View.GONE
                if (stopImmediately) {
                    player.finish()
                    previewContainer.removeView(player)
                } else {
                    player.updateMute(true)
                    Utils.postDelayed(
                        {
                            player.finish()
                            previewContainer.removeView(player)
                        },
                        500
                    )
                }
                previewPlayer = null
            }
        }
    }

    fun updateMainImageAdjustViewBounds(adjustViewBounds: Boolean) {
        previewImage?.adjustViewBounds = adjustViewBounds
    }

    fun updateMainImageScaleType(scaleType: ScaleType) {
        previewImage?.scaleType = scaleType
    }

    fun setMainImageDimensions(width: Int, height: Int) {
        setPreviewDimensions(width, height)
        setProgressDimensions(width, height)
    }

    private fun setProgressDimensions(width: Int, height: Int) {
        val lp = progressContainer.layoutParams
        lp.width = width
        progressContainer.layoutParams = lp
    }

    private fun setPreviewDimensions(width: Int, height: Int) {
        previewWidth = width
        previewHeight = height
        // ViewGroup.LayoutParams lp = mPreviewImage.getLayoutParams();
        // lp.width = width;
        // lp.height = height;
        // mPreviewImage.setLayoutParams(lp);
    }

    private val video: Video?
        get() = videoRef?.get()

    companion object {
        private const val PLAYER_START_DELAY_MS = 2_000L
    }
}
