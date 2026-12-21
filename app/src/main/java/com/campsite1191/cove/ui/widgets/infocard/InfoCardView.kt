package com.campsite1191.cove.ui.widgets.infocard

import android.content.Context
import android.graphics.Color
import android.graphics.Outline
import android.graphics.Rect
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.StateListDrawable
import android.text.TextUtils
import android.util.AttributeSet
import android.util.TypedValue
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.annotation.NonNull
import androidx.annotation.Nullable
import com.bumptech.glide.Glide
import com.campsite1191.cove.R
import com.campsite1191.cove.media.mediaserviceinterfaces.data.InfoCardItem
import com.campsite1191.cove.sharedutils.helpers.Helpers

/**
 * The teaser of an info card over the video (see InfoCardController), at the top end of the video's frame, below the corner clock when
 * it shows.<br></br>
 * It takes no focus until [.enter] (D-pad up while it shows): then OK opens its card and back (or down) leaves it, while the
 * video plays on. Picked, it stays till it's left, past the time of its teaser.<br></br>
 * Its image (round for a channel) and the teaser's text, with what the card opens under it when the teaser says something else, or else
 * the video's author, the channel's subscribers or the link's description. A video's length is on its image.
 */
class InfoCardView(@NonNull context: Context, @Nullable attrs: AttributeSet?) : FrameLayout(context, attrs) {
    private val videoFrame = Rect()

    private val cardMargin = resources.getDimensionPixelSize(R.dimen.info_card_margin)
    private val cornerRadius = resources.getDimensionPixelSize(R.dimen.info_card_corner_radius)
    private val focusStroke = resources.getDimensionPixelSize(R.dimen.info_card_focus_stroke)
    private val borderWidth = resources.getDimensionPixelSize(R.dimen.info_card_border_width)
    private val cardPadding = resources.getDimensionPixelSize(R.dimen.info_card_padding)
    private val imageWidth = resources.getDimensionPixelSize(R.dimen.info_card_image_width)
    private val imageHeight = resources.getDimensionPixelSize(R.dimen.info_card_image_height)
    private val textGap = resources.getDimensionPixelSize(R.dimen.info_card_text_gap)
    private val textMaxWidth = resources.getDimensionPixelSize(R.dimen.info_card_text_max_width)

    // Laid out again after the frame and the corner, not inside their layout
    private val relayout = View.OnLayoutChangeListener { _, _, _, _, _, _, _, _, _ -> post { requestLayout() } }

    @Nullable
    private var frameView: View? = null

    @Nullable
    private var cornerView: ViewGroup? = null

    @Nullable
    private var cardListener: Listener? = null

    @Nullable
    private var focusBefore: View? = null

    // The one shown, and the one to show once the shown one is left (see setItem)
    @Nullable
    private var shownItem: InfoCardItem? = null

    @Nullable
    private var requestedItem: InfoCardItem? = null

    @Nullable
    private var card: View? = null

    @Nullable
    private var image: ImageView? = null

    fun interface Listener {
        fun onCardClicked(item: InfoCardItem)
    }

    init {
        descendantFocusability = FOCUS_BLOCK_DESCENDANTS
    }

    /**
     * The view the video is drawn in: the teaser goes at its top end
     */
    fun setFrameView(@Nullable frameView: View?) {
        this.frameView?.removeOnLayoutChangeListener(relayout)

        this.frameView = frameView

        frameView?.addOnLayoutChangeListener(relayout)

        requestLayout()
    }

    /**
     * The corner clock (global clock and ending time) at the top end of the screen: the teaser goes below it when it shows
     */
    fun setCornerView(@Nullable cornerView: ViewGroup?) {
        this.cornerView?.removeOnLayoutChangeListener(relayout)

        this.cornerView = cornerView

        cornerView?.addOnLayoutChangeListener(relayout)

        requestLayout()
    }

    fun setListener(@Nullable listener: Listener?) {
        cardListener = listener
    }

    /**
     * The card whose teaser shows now, null for none. One that has the focus stays till it's left (see [.exit]): then this one
     * shows.
     */
    fun setItem(@Nullable item: InfoCardItem?) {
        requestedItem = item

        if (!isActive()) {
            show(item)
        }
    }

    fun hasCard(): Boolean {
        return card != null && visibility == VISIBLE
    }

    /**
     * The teaser has the focus (see [.enter])
     */
    fun isActive(): Boolean {
        return descendantFocusability != FOCUS_BLOCK_DESCENDANTS
    }

    /**
     * The focus moves to the teaser
     *
     * @return whether it got it
     */
    fun enter(): Boolean {
        val card = card ?: return false

        focusBefore = rootView.findFocus()
        descendantFocusability = FOCUS_AFTER_DESCENDANTS

        if (!card.requestFocus()) {
            descendantFocusability = FOCUS_BLOCK_DESCENDANTS
            focusBefore = null
            return false
        }

        return true
    }

    /**
     * The focus goes back to where it was before [.enter], and the teaser asked for meanwhile shows (see [.setItem])
     */
    fun exit() {
        if (!isActive()) {
            return
        }

        val before = focusBefore
        focusBefore = null
        val hadFocus = hasFocus()
        val isRestored = hadFocus && before != null && before.isAttachedToWindow && before.requestFocus()

        // Drops the teaser's focus when it wasn't moved back
        descendantFocusability = FOCUS_BLOCK_DESCENDANTS

        if (hadFocus && !isRestored) {
            // The teaser can't take it now: the first view of the window outside it does
            rootView.requestFocus()
        }

        show(requestedItem)
    }

    /**
     * A key pressed while the teaser has the focus: OK opens its card, back or down leaves it, the other arrows go nowhere
     *
     * @return true if handled, false for a key the player handles (e.g. a media key)
     */
    fun onActiveKeyDown(event: KeyEvent): Boolean {
        when (event.keyCode) {
            KeyEvent.KEYCODE_DPAD_CENTER,
            KeyEvent.KEYCODE_ENTER,
            KeyEvent.KEYCODE_NUMPAD_ENTER,
            KeyEvent.KEYCODE_BUTTON_A -> {
                if (event.repeatCount == 0) {
                    val item = shownItem
                    exit()

                    if (item != null) {
                        cardListener?.onCardClicked(item)
                    }
                }
                return true
            }
            KeyEvent.KEYCODE_DPAD_DOWN,
            KeyEvent.KEYCODE_BACK,
            KeyEvent.KEYCODE_ESCAPE -> {
                // Up went in: down goes out
                exit()
                return true
            }
            KeyEvent.KEYCODE_DPAD_UP,
            KeyEvent.KEYCODE_DPAD_LEFT,
            KeyEvent.KEYCODE_DPAD_RIGHT -> return true
            else -> return false
        }
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        setMeasuredDimension(
            getDefaultSize(suggestedMinimumWidth, widthMeasureSpec),
            getDefaultSize(suggestedMinimumHeight, heightMeasureSpec)
        )

        card?.let {
            // The same height whatever the text: the image's
            it.measure(
                MeasureSpec.makeMeasureSpec(measuredWidth, MeasureSpec.AT_MOST),
                MeasureSpec.makeMeasureSpec(imageHeight + cardPadding * 2, MeasureSpec.EXACTLY)
            )
        }
    }

    override fun onLayout(changed: Boolean, left: Int, top: Int, right: Int, bottom: Int) {
        val card = card ?: return

        updateFrame()

        val cardRight = videoFrame.right - cardMargin
        val cardTop = maxOf(videoFrame.top + cardMargin, getCornerBottom())

        card.layout(cardRight - card.measuredWidth, cardTop, cardRight, cardTop + card.measuredHeight)
    }

    /**
     * The video's frame as it's shown (scaled, moved next to a dialog), in this view's coordinates. The whole view before the video
     * has a size.
     */
    private fun updateFrame() {
        val frameView = frameView
        if (frameView != null && frameView.width > 0 && frameView.height > 0 && frameView.parent == parent) {
            frameView.getHitRect(videoFrame)
            videoFrame.offset(-left, -top)
        } else {
            videoFrame.set(0, 0, measuredWidth, measuredHeight)
        }
    }

    /**
     * The bottom of the corner clock in this view's coordinates, 0 when nothing of it shows
     */
    private fun getCornerBottom(): Int {
        val cornerView = cornerView
        if (cornerView == null || cornerView.visibility != VISIBLE || cornerView.parent != parent) {
            return 0
        }

        for (i in 0 until cornerView.childCount) {
            if (cornerView.getChildAt(i).visibility == VISIBLE) {
                return cornerView.bottom - top
            }
        }

        return 0
    }

    private fun show(@Nullable item: InfoCardItem?) {
        if (item == shownItem) {
            return
        }

        val currentCard = card
        if (currentCard != null) {
            image?.let {
                // Not the activity's Glide: it throws once the activity is destroyed, where the player released in
                // PlaybackFragment#onDestroy takes the card away (as EndScreenView's did, J9T6DZWN)
                Glide.with(context.applicationContext).clear(it)
            }

            removeView(currentCard)
            card = null
            image = null
        }

        shownItem = item

        if (item != null) {
            val newCard = createCard(item)
            card = newCard
            addView(newCard)
        }

        requestLayout()
    }

    private fun createCard(item: InfoCardItem): View {
        val context = context
        val isRound = item.type == InfoCardItem.TYPE_CHANNEL

        val container = LinearLayout(context)
        container.orientation = LinearLayout.HORIZONTAL
        container.gravity = Gravity.CENTER_VERTICAL
        container.setPadding(cardPadding, cardPadding, cardPadding, cardPadding)
        container.isFocusable = true
        container.contentDescription = item.teaser
        val background = GradientDrawable()
        background.setColor(BACKGROUND_COLOR)
        // The card is dark: a white edge keeps it apart from a dark video
        background.setStroke(borderWidth, Color.WHITE)
        background.cornerRadius = cornerRadius.toFloat()
        container.background = background
        container.foreground = createFocusRing()
        container.setOnClickListener {
            exit()

            cardListener?.onCardClicked(item)
        }

        container.addView(
            createImage(item, isRound),
            LinearLayout.LayoutParams(if (isRound) imageHeight else imageWidth, imageHeight)
        )

        val text = LinearLayout(context)
        text.orientation = LinearLayout.VERTICAL
        val textParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        )
        textParams.leftMargin = textGap
        container.addView(text, textParams)

        val teaser = createText(R.dimen.info_card_teaser_text_size)
        teaser.text = item.teaser
        teaser.typeface = Typeface.DEFAULT_BOLD
        teaser.maxLines = 2
        text.addView(teaser)

        val subtitleText = if (Helpers.equals(item.teaser, item.title)) item.metadata else item.title

        if (!TextUtils.isEmpty(subtitleText)) {
            val subtitle = createText(R.dimen.info_card_subtitle_text_size)
            subtitle.text = subtitleText
            subtitle.setTextColor(SUBTITLE_COLOR)
            text.addView(subtitle)
        }

        return container
    }

    private fun createImage(item: InfoCardItem, isRound: Boolean): View {
        val context = context

        val frame = FrameLayout(context)
        frame.background = ColorDrawable(PLACEHOLDER_COLOR)
        frame.outlineProvider = object : ViewOutlineProvider() {
            override fun getOutline(v: View, outline: Outline) {
                if (isRound) {
                    outline.setOval(0, 0, v.width, v.height)
                } else {
                    outline.setRoundRect(0, 0, v.width, v.height, cornerRadius.toFloat())
                }
            }
        }
        frame.clipToOutline = true

        val imageView = ImageView(context)
        imageView.scaleType = ImageView.ScaleType.CENTER_CROP
        image = imageView
        frame.addView(imageView, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        Glide.with(context).load(item.imageUrl).into(imageView)

        if (!TextUtils.isEmpty(item.badge)) {
            val badgePadding = resources.getDimensionPixelSize(R.dimen.info_card_badge_padding)
            val badge = createText(R.dimen.info_card_badge_text_size)
            badge.text = item.badge
            badge.setPadding(badgePadding * 2, badgePadding, badgePadding * 2, badgePadding)
            val background = GradientDrawable()
            background.setColor(BADGE_COLOR)
            background.cornerRadius = cornerRadius.toFloat()
            badge.background = background
            val params = LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT, Gravity.BOTTOM or Gravity.END)
            params.setMargins(badgePadding, badgePadding, badgePadding, badgePadding)
            frame.addView(badge, params)
        }

        return frame
    }

    private fun createText(textSizeResId: Int): TextView {
        val text = TextView(context)
        text.setTextColor(Color.WHITE)
        text.setTextSize(TypedValue.COMPLEX_UNIT_PX, resources.getDimension(textSizeResId))
        text.maxLines = 1
        text.maxWidth = textMaxWidth
        text.ellipsize = TextUtils.TruncateAt.END
        return text
    }

    private fun createFocusRing(): Drawable {
        val ring = GradientDrawable()
        ring.setStroke(focusStroke, Color.WHITE)
        ring.setColor(Color.TRANSPARENT)
        ring.cornerRadius = cornerRadius.toFloat()

        val result = StateListDrawable()
        result.addState(intArrayOf(android.R.attr.state_focused), ring)
        result.addState(intArrayOf(), ColorDrawable(Color.TRANSPARENT))
        return result
    }

    companion object {
        private val BACKGROUND_COLOR = 0xCC000000.toInt()
        private val BADGE_COLOR = 0xCC000000.toInt()
        private val PLACEHOLDER_COLOR = 0x80000000.toInt()
        private val SUBTITLE_COLOR = 0xB3FFFFFF.toInt()
    }
}
