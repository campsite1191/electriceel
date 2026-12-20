package com.campsite1191.cove.ui.widgets.complexcardview

import android.content.Context
import android.graphics.Canvas
import android.os.Handler
import android.os.Looper
import android.util.AttributeSet
import android.view.ViewOutlineProvider
import android.widget.ImageView.ScaleType
import android.widget.TextView
import androidx.leanback.widget.ImageCardView
import com.campsite1191.cove.R
import com.campsite1191.cove.smartyoutubetv2.common.app.models.data.Video
import com.campsite1191.cove.util.ViewUtil

open class ComplexImageCardView : ImageCardView {
    private lateinit var complexImageView: ComplexImageView
    private val mainHandler = Handler(Looper.getMainLooper())
    private var isCardTextAutoScrollEnabled = false
    private var isBadgeEnabled = false
    private var contentIsHidden = false
    private var savedOutlineProvider: ViewOutlineProvider? = null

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
        complexImageView = findViewById(R.id.main_image_wrapper)
    }

    private fun enableTitleAnimation(enable: Boolean) {
        enableTextAnimation(findViewById(R.id.title_text), enable)
    }

    private fun enableContentAnimation(enable: Boolean) {
        enableTextAnimation(findViewById(R.id.content_text), enable)
    }

    private fun enableTextAnimation(view: TextView?, enable: Boolean) {
        if (view == null) {
            return
        }

        if (enable) {
            val enableMarquee = Runnable { ViewUtil.enableMarquee(view) }

            mainHandler.postDelayed(enableMarquee, 1_000)

            view.tag = enableMarquee
        } else {
            val tag = view.tag
            if (tag is Runnable) {
                mainHandler.removeCallbacks(tag)
                view.tag = null
            }

            ViewUtil.disableMarquee(view)
        }
    }

    /**
     * Sets the badge text.
     */
    fun setBadgeText(text: String?) {
        if (isBadgeEnabled) {
            complexImageView.setBadgeText(text)
        }
    }

    fun setBadgeColor(color: Int) {
        complexImageView.setBadgeColor(color)
    }

    /**
     * Sets the progress.
     */
    fun setProgress(percent: Int) {
        complexImageView.setProgress(percent)
    }

    override fun setSelected(selected: Boolean) {
        super.setSelected(selected)

        if (isCardTextAutoScrollEnabled) {
            enableTitleAnimation(selected)
            enableContentAnimation(selected)
        }

        enableVideoPreview(selected)
    }

    override fun performClick(): Boolean {
        complexImageView.stopPlayback(true)

        return super.performClick()
    }

    override fun performLongClick(): Boolean {
        complexImageView.stopPlayback(true)

        return super.performLongClick()
    }

    private fun enableVideoPreview(selected: Boolean) {
        if (selected) {
            complexImageView.startPlayback()
        } else {
            complexImageView.stopPlayback()
        }
    }

    fun setPreview(video: Video) {
        complexImageView.setPreview(video)
    }

    fun setMute(muted: Boolean) {
        complexImageView.setMute(muted)
    }

    fun setTitleLinesNum(lines: Int) {
        val titleView = findViewById<TextView>(R.id.title_text)

        if (titleView == null || lines <= 0) {
            return
        }

        titleView.maxLines = lines
        titleView.setLines(lines)
    }

    fun setContentLinesNum(lines: Int) {
        val contentView = findViewById<TextView>(R.id.content_text)

        if (contentView == null || lines <= 0) {
            return
        }

        contentView.maxLines = lines
        contentView.setLines(lines)
    }

    fun enableBadge(enabled: Boolean) {
        isBadgeEnabled = enabled
    }

    fun enableTextAutoScroll(enabled: Boolean) {
        isCardTextAutoScrollEnabled = enabled
    }

    fun setTextScrollSpeed(speed: Float) {
        findViewById<TextView>(R.id.title_text)?.let { ViewUtil.setTextScrollSpeed(it, speed) }
        findViewById<TextView>(R.id.content_text)?.let { ViewUtil.setTextScrollSpeed(it, speed) }
    }

    fun enableTitle(enabled: Boolean) {
        ViewUtil.enableView(findViewById(R.id.title_text), enabled)
    }

    fun enableContent(enabled: Boolean) {
        ViewUtil.enableView(findViewById(R.id.content_text), enabled)
    }

    /**
     * Enables or disables adjustment of view bounds on the main image.
     */
    override fun setMainImageAdjustViewBounds(adjustViewBounds: Boolean) {
        super.setMainImageAdjustViewBounds(adjustViewBounds)
        complexImageView.setMainImageAdjustViewBounds(adjustViewBounds)
    }

    /**
     * Sets the ScaleType of the main image.
     */
    override fun setMainImageScaleType(scaleType: ScaleType) {
        super.setMainImageScaleType(scaleType)
        complexImageView.setMainImageScaleType(scaleType)
    }

    /**
     * Sets the layout dimensions of the ImageView.
     */
    override fun setMainImageDimensions(width: Int, height: Int) {
        super.setMainImageDimensions(width, height)
        complexImageView.setMainImageDimensions(width, height)
    }

    /**
     * Draws nothing while hidden (e.g. till its image is in, see CardHold), keeping its place and its focus.
     * Not with the alpha, which the grid's item animations set (e.g. the fade in of the cards added).
     */
    fun setContentHidden(hidden: Boolean) {
        if (contentIsHidden == hidden) {
            return
        }

        contentIsHidden = hidden

        // No outline, no shadow of the focused card while it's hidden
        if (hidden) {
            savedOutlineProvider = outlineProvider
            outlineProvider = null
        } else {
            outlineProvider = savedOutlineProvider
            savedOutlineProvider = null
        }

        invalidate()
    }

    override fun draw(canvas: Canvas) {
        if (!contentIsHidden) {
            super.draw(canvas)
        }
    }

    override fun dispatchDraw(canvas: Canvas) {
        if (!contentIsHidden) {
            super.dispatchDraw(canvas)
        }
    }
}
