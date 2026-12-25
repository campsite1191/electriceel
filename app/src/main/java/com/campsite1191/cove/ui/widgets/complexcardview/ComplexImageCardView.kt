package com.campsite1191.cove.ui.widgets.complexcardview
import android.animation.ObjectAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.drawable.Drawable
import android.os.Handler
import android.os.Looper
import android.util.AttributeSet
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.ImageView.ScaleType
import android.widget.RelativeLayout
import android.widget.TextView
import com.campsite1191.cove.R
import com.campsite1191.cove.model.Video
import com.campsite1191.cove.util.ViewUtil
import kotlin.math.max
import kotlin.properties.Delegates


/**
 * The classic video card: the image (and its badge, progress and preview), the info area under it
 * with the title and the content text.
 *
 * It replaces the Leanback ImageCardView it used to extend, keeping its API and its layout: the
 * image on top, the info area under it (shown with the card activated), both stacked vertically.
 */
open class ComplexImageCardView : FrameLayout {
    private var complexImageView: ComplexImageView by Delegates.notNull()
    @get:JvmName("mainImageViewField")
    private var mainImageView: ImageView by Delegates.notNull()
    private var infoField: RelativeLayout by Delegates.notNull()
    private var titleView: TextView by Delegates.notNull()
    private var contentView: TextView by Delegates.notNull()
    private var badgeImageView: ImageView? = null
    private var fadeInAnimator: ObjectAnimator? = null
    private var attachedToWindow = false
    private val mainHandler = Handler.createAsync(Looper.getMainLooper())
    private var isCardTextAutoScrollEnabled = false
    private var isBadgeEnabled = false
    private var contentIsHidden = false
    private var savedOutlineProvider: ViewOutlineProvider? = null
    private var cardType = CARD_TYPE_INFO_UNDER

    // The measured size of the main region: the info area is as wide as it
    private var mainMeasuredWidth = 0
    private var mainMeasuredHeight = 0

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
        // As the ImageCardView it replaces
        isFocusable = true
        isFocusableInTouchMode = true

        LayoutInflater.from(context).inflate(R.layout.lb_image_card_view, this)

        complexImageView = findViewById(R.id.main_image_wrapper)
        mainImageView = findViewById(R.id.main_image)
        infoField = findViewById(R.id.info_field)

        if (mainImageView.drawable == null) {
            mainImageView.visibility = View.INVISIBLE
        }

        fadeInAnimator = ObjectAnimator.ofFloat(mainImageView, "alpha", 1f).apply {
            duration = resources.getInteger(android.R.integer.config_mediumAnimTime).toLong()
        }

        val inflater = LayoutInflater.from(context)

        titleView = inflater.inflate(R.layout.lb_image_card_view_themed_title, infoField, false) as TextView
        infoField.addView(titleView)

        contentView = inflater.inflate(R.layout.lb_image_card_view_themed_content, infoField, false) as TextView
        infoField.addView(contentView)

        // The icon on the right of the info area (the app's own badge is on the image)
        badgeImageView = ImageView(context).apply {
            visibility = View.GONE
            scaleType = ScaleType.FIT_CENTER
            adjustViewBounds = true
        }
        infoField.addView(
            badgeImageView,
            RelativeLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                addRule(RelativeLayout.ALIGN_PARENT_END)
            }
        )
    }

    private fun enableTitleAnimation(enable: Boolean) {
        enableTextAnimation(titleView, enable)
    }

    private fun enableContentAnimation(enable: Boolean) {
        enableTextAnimation(contentView, enable)
    }

    private fun enableTextAnimation(view: TextView, enable: Boolean) {
        if (enable) {
            val enableMarquee: Runnable = { ViewUtil.enableMarquee(view) }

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
    fun updateBadgeText(text: String?) {
        if (isBadgeEnabled) {
            complexImageView.updateBadgeText(text)
        }
    }

    fun updateBadgeColor(color: Int) {
        complexImageView.updateBadgeColor(color)
    }

    /**
     * Sets the progress.
     */
    fun changeProgress(percent: Int) {
        complexImageView.changeProgress(percent)
    }

    override fun setSelected(selected: Boolean) {
        super.setSelected(selected)

        if (isCardTextAutoScrollEnabled) {
            enableTitleAnimation(selected)
            enableContentAnimation(selected)
        }

        enableVideoPreview(selected)
    }

    override fun setActivated(activated: Boolean) {
        if (activated == isActivated) {
            return
        }

        super.setActivated(activated)

        // The info area shows with the card activated (see updateChildVisibility)
        updateChildVisibility()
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

    fun updatePreview(video: Video) {
        complexImageView.updatePreview(video)
    }

    fun updateMute(muted: Boolean) {
        complexImageView.updateMute(muted)
    }

    fun updateTitleLinesNum(lines: Int) {
        if (lines <= 0) {
            return
        }

        titleView.maxLines = lines
        titleView.setLines(lines)
    }

    fun updateContentLinesNum(lines: Int) {
        if (lines <= 0) {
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

    fun updateTextScrollSpeed(speed: Float) {
        ViewUtil.updateTextScrollSpeed(titleView, speed)
        ViewUtil.updateTextScrollSpeed(contentView, speed)
    }

    fun enableTitle(enabled: Boolean) {
        ViewUtil.enableView(titleView, enabled)
    }

    fun enableContent(enabled: Boolean) {
        ViewUtil.enableView(contentView, enabled)
    }

    /**
     * The image the card shows (the one inside its image wrapper).
     */
    val mainImageViewValue: ImageView get() = mainImageView

    /**
     * Enables or disables adjustment of view bounds on the main image.
     */
    fun updateMainImageAdjustViewBounds(adjustViewBounds: Boolean) {
        mainImageView.adjustViewBounds = adjustViewBounds
        complexImageView.updateMainImageAdjustViewBounds(adjustViewBounds)
    }

    /**
     * Sets the ScaleType of the main image.
     */
    fun updateMainImageScaleType(scaleType: ScaleType) {
        mainImageView.scaleType = scaleType
        complexImageView.updateMainImageScaleType(scaleType)
    }

    /**
     * Sets the layout dimensions of the ImageView.
     */
    fun setMainImageDimensions(width: Int, height: Int) {
        val lp = mainImageView.layoutParams
        lp.width = width
        lp.height = height
        mainImageView.layoutParams = lp

        complexImageView.setMainImageDimensions(width, height)
    }

    fun updateMainImage(drawable: Drawable?) {
        updateMainImage(drawable, true)
    }

    fun updateMainImage(drawable: Drawable?, fade: Boolean) {
        mainImageView.setImageDrawable(drawable)

        if (drawable == null) {
            fadeInAnimator?.cancel()
            mainImageView.alpha = 1f
            mainImageView.visibility = View.INVISIBLE
            return
        }

        mainImageView.visibility = View.VISIBLE

        if (fade) {
            fadeIn()
        } else {
            fadeInAnimator?.cancel()
            mainImageView.alpha = 1f
        }
    }

    val mainImage: Drawable? get() = mainImageView.drawable

    val infoAreaBackground: Drawable? get() = infoField.background

    fun updateInfoAreaBackground(drawable: Drawable?) {
        infoField.background = drawable
    }

    fun updateInfoAreaBackgroundColor(color: Int) {
        infoField.setBackgroundColor(color)
    }

    fun updateTitleText(titleText: CharSequence?) {
        titleView.text = titleText
    }

    val titleText: CharSequence? get() = titleView.text

    fun updateContentText(contentText: CharSequence?) {
        contentView.text = contentText
    }

    val contentText: CharSequence? get() = contentView.text

    fun updateBadgeImage(drawable: Drawable?) {
        val badge = badgeImageView ?: return

        badge.setImageDrawable(drawable)
        badge.visibility = if (drawable != null) View.VISIBLE else View.GONE
    }

    val badgeImage: Drawable? get() = badgeImageView?.drawable

    fun updateCardType(cardType: Int) {
        if (cardType == this.cardType) {
            return
        }

        this.cardType = cardType
        requestLayout()
    }

    val cardTypeValue: Int get() = cardType

    private fun fadeIn() {
        mainImageView.alpha = 0f

        if (attachedToWindow) {
            fadeInAnimator?.start()
        }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()

        attachedToWindow = true

        if (mainImageView.alpha == 0f) {
            fadeIn()
        }
    }

    override fun onDetachedFromWindow() {
        attachedToWindow = false
        fadeInAnimator?.cancel()
        mainImageView.alpha = 1f

        super.onDetachedFromWindow()
    }

    override fun hasOverlappingRendering(): Boolean = false

    /**
     * Draws nothing while hidden (e.g. till its image is in), keeping its place and its focus.
     * Not with the alpha, which the grid's item animations set (e.g. the fade in of the cards added).
     */
    fun updateContentHidden(hidden: Boolean) {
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

    /**
     * The info area shows with the card activated, under the image (the Leanback ImageCardView's
     * card type infoUnder and info visibility activated).
     */
    private fun updateChildVisibility() {
        // Also makes the image visible (see ComplexImageView.setVisibility)
        complexImageView.visibility = View.VISIBLE

        infoField.visibility = if (isInfoRegionVisible()) View.VISIBLE else View.GONE
    }

    private fun isInfoRegionVisible(): Boolean = when (cardType) {
        CARD_TYPE_MAIN_ONLY -> false
        CARD_TYPE_INFO_OVER -> true
        CARD_TYPE_INFO_UNDER, CARD_TYPE_INFO_UNDER_WITH_EXTRA -> isActivated
        else -> false
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        updateChildVisibility()

        var measuredWidth = 0
        var mainHeight = 0
        var infoHeight = 0
        var measuredState = 0

        val unspecified = View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)

        if (complexImageView.visibility != View.GONE) {
            measureChild(complexImageView, unspecified, unspecified)

            measuredWidth = max(measuredWidth, complexImageView.measuredWidth)
            mainHeight += complexImageView.measuredHeight
            measuredState = View.combineMeasuredStates(measuredState, complexImageView.measuredState)
        }

        val exactWidth = View.MeasureSpec.makeMeasureSpec(measuredWidth, View.MeasureSpec.EXACTLY)

        if (infoField.visibility != View.GONE) {
            measureChild(infoField, exactWidth, unspecified)

            infoHeight += infoField.measuredHeight
            measuredState = View.combineMeasuredStates(measuredState, infoField.measuredState)
        }

        mainMeasuredWidth = measuredWidth
        mainMeasuredHeight = mainHeight

        setPivotX(measuredWidth / 2f)
        setPivotY((mainHeight + infoHeight) / 2f)

        setMeasuredDimension(
            View.resolveSizeAndState(measuredWidth + paddingLeft + paddingRight, widthMeasureSpec, measuredState),
            View.resolveSizeAndState(
                mainHeight + infoHeight + paddingTop + paddingBottom,
                heightMeasureSpec,
                measuredState shl View.MEASURED_HEIGHT_STATE_SHIFT
            )
        )
    }

    override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
        var top = paddingTop.toFloat()

        if (complexImageView.visibility != View.GONE) {
            complexImageView.layout(
                paddingLeft,
                top.toInt(),
                mainMeasuredWidth + paddingLeft,
                (top + complexImageView.measuredHeight).toInt()
            )
            top += complexImageView.measuredHeight
        }

        if (infoField.visibility != View.GONE) {
            infoField.layout(
                paddingLeft,
                top.toInt(),
                mainMeasuredWidth + paddingLeft,
                (top + infoField.measuredHeight).toInt()
            )
        }

        onSizeChanged(0, 0, r - l, b - t)
    }

    companion object {
        // The BaseCardView card types
        const val CARD_TYPE_MAIN_ONLY = 0
        const val CARD_TYPE_INFO_OVER = 1
        const val CARD_TYPE_INFO_UNDER = 2
        const val CARD_TYPE_INFO_UNDER_WITH_EXTRA = 3
    }
}
