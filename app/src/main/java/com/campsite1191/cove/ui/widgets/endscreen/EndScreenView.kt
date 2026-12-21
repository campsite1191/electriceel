package com.campsite1191.cove.ui.widgets.endscreen

import android.content.Context
import android.graphics.Color
import android.graphics.Outline
import android.graphics.Rect
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.StateListDrawable
import android.text.TextUtils
import android.util.AttributeSet
import android.util.TypedValue
import android.view.FocusFinder
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.TextView
import androidx.annotation.NonNull
import androidx.annotation.Nullable
import com.bumptech.glide.Glide
import com.campsite1191.cove.R
import com.campsite1191.cove.media.mediaserviceinterfaces.data.EndScreenItem
import com.campsite1191.cove.smartyoutubetv2.common.app.models.playback.ui.EndScreenPlacement
import java.util.ArrayList
import java.util.HashMap

/**
 * The end screen cards over the video (see EndScreenController), where the creator placed them on the video's frame.<br></br>
 * They take no focus until [.enter] (D-pad up while they show): then the arrows move between them, OK opens one and back
 * (or down from the lowest one) leaves them, while the video plays on.<br></br>
 * A channel is round, with its name under it. The others show their title over the bottom of the image, and a badge (the length of a
 * video, the size of a playlist, the site of a link) in the top corner.
 */
class EndScreenView(@NonNull context: Context, @Nullable attrs: AttributeSet?) : FrameLayout(context, attrs) {
    private val cards = HashMap<EndScreenItem, Card>()
    private val cardItems = ArrayList<EndScreenItem>()
    private val frame = Rect()

    private val cornerRadius = resources.getDimensionPixelSize(R.dimen.end_screen_corner_radius)
    private val focusStroke = resources.getDimensionPixelSize(R.dimen.end_screen_focus_stroke)
    private val cardPadding = resources.getDimensionPixelSize(R.dimen.end_screen_padding)
    private val labelGap = resources.getDimensionPixelSize(R.dimen.end_screen_label_gap)

    // Laid out again after the frame, not inside its layout
    private val frameChanged = View.OnLayoutChangeListener { _, _, _, _, _, _, _, _, _ -> post { requestLayout() } }

    @Nullable
    private var frameView: View? = null

    @Nullable
    private var cardListener: Listener? = null

    @Nullable
    private var focusBefore: View? = null

    fun interface Listener {
        fun onCardClicked(item: EndScreenItem)
    }

    /**
     * The views of a card: the card itself and, for a channel, its name under it
     */
    private class Card(val view: View, @Nullable val label: View?)

    init {
        descendantFocusability = FOCUS_BLOCK_DESCENDANTS
        clipChildren = false
    }

    /**
     * The view the video is drawn in: the cards are placed on it
     */
    fun setFrameView(@Nullable frameView: View?) {
        this.frameView?.removeOnLayoutChangeListener(frameChanged)

        this.frameView = frameView

        frameView?.addOnLayoutChangeListener(frameChanged)

        requestLayout()
    }

    fun setListener(@Nullable listener: Listener?) {
        cardListener = listener
    }

    /**
     * The cards to show now. The ones already shown stay as they are (their images aren't loaded again). Null or empty: none.
     */
    fun setItems(@Nullable items: List<EndScreenItem>?) {
        val newItems = items ?: ArrayList()
        val focus = findFocus()
        val focusedItem = focus?.tag as? EndScreenItem

        for (item in ArrayList(cards.keys)) {
            if (!newItems.contains(item)) {
                val card = cards.remove(item)

                if (card != null) {
                    removeCard(card)
                }
            }
        }

        cardItems.clear()
        cardItems.addAll(newItems)

        for (item in cardItems) {
            if (!cards.containsKey(item)) {
                cards[item] = addCard(item)
            }
        }

        // The focused card went: the focus moves to another one, or leaves the cards
        if (isActive() && (focusedItem == null || !cards.containsKey(focusedItem))) {
            val first = findFirstCard()

            if (first != null) {
                first.requestFocus()
            } else {
                exit()
            }
        }

        requestLayout()
    }

    fun hasCards(): Boolean {
        return cardItems.isNotEmpty() && visibility == VISIBLE
    }

    /**
     * The cards have the focus (see [.enter])
     */
    fun isActive(): Boolean {
        return descendantFocusability != FOCUS_BLOCK_DESCENDANTS
    }

    /**
     * The focus moves to the first card: the one at the top left
     *
     * @return whether a card got it
     */
    fun enter(): Boolean {
        val first = findFirstCard() ?: return false

        focusBefore = rootView.findFocus()
        descendantFocusability = FOCUS_AFTER_DESCENDANTS

        if (!first.requestFocus()) {
            descendantFocusability = FOCUS_BLOCK_DESCENDANTS
            focusBefore = null
            return false
        }

        return true
    }

    /**
     * The focus goes back to where it was before [.enter]
     */
    fun exit() {
        if (!isActive()) {
            return
        }

        val before = focusBefore
        focusBefore = null
        val hadFocus = hasFocus()
        val isRestored = hadFocus && before != null && before.isAttachedToWindow && before.requestFocus()

        // Drops the card's focus when it wasn't moved back
        descendantFocusability = FOCUS_BLOCK_DESCENDANTS

        if (hadFocus && !isRestored) {
            // The cards can't take it now: the first view of the window outside them does
            rootView.requestFocus()
        }
    }

    /**
     * A key pressed while the cards have the focus: the arrows move between them, OK opens one, back (or down from the lowest one)
     * leaves them
     *
     * @return true if handled, false for a key the player handles (e.g. a media key)
     */
    fun onActiveKeyDown(event: KeyEvent): Boolean {
        val direction = toFocusDirection(event.keyCode)

        if (direction != 0) {
            val focus = findFocus()
            val next = if (focus != null) FocusFinder.getInstance().findNextFocus(this, focus, direction) else findFirstCard()

            if (next != null) {
                next.requestFocus(direction)
            } else if (direction == FOCUS_DOWN) {
                // Up went in: down goes out
                exit()
            }

            return true
        }

        when (event.keyCode) {
            KeyEvent.KEYCODE_DPAD_CENTER,
            KeyEvent.KEYCODE_ENTER,
            KeyEvent.KEYCODE_NUMPAD_ENTER,
            KeyEvent.KEYCODE_BUTTON_A -> {
                if (event.repeatCount == 0) {
                    val focus = findFocus()
                    val item = focus?.tag as? EndScreenItem
                    exit()

                    if (item != null) {
                        cardListener?.onCardClicked(item)
                    }
                }
                return true
            }
            KeyEvent.KEYCODE_BACK,
            KeyEvent.KEYCODE_ESCAPE -> {
                exit()
                return true
            }
            else -> return false
        }
    }

    private fun toFocusDirection(keyCode: Int): Int {
        return when (keyCode) {
            KeyEvent.KEYCODE_DPAD_UP -> FOCUS_UP
            KeyEvent.KEYCODE_DPAD_DOWN -> FOCUS_DOWN
            KeyEvent.KEYCODE_DPAD_LEFT -> FOCUS_LEFT
            KeyEvent.KEYCODE_DPAD_RIGHT -> FOCUS_RIGHT
            else -> 0
        }
    }

    @Nullable
    private fun findFirstCard(): View? {
        var result: View? = null
        var best: IntArray? = null

        for (item in cardItems) {
            val card = cards[item] ?: continue
            val place = placeOnFrame(item)

            if (best == null || place[1] < best[1] || (place[1] == best[1] && place[0] < best[0])) {
                best = place
                result = card.view
            }
        }

        return result
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        setMeasuredDimension(
            getDefaultSize(suggestedMinimumWidth, widthMeasureSpec),
            getDefaultSize(suggestedMinimumHeight, heightMeasureSpec)
        )
        updateFrame()

        for (item in cardItems) {
            val card = cards[item] ?: continue
            val place = placeOnFrame(item)
            val width = place[2] - place[0]
            card.view.measure(
                MeasureSpec.makeMeasureSpec(width, MeasureSpec.EXACTLY),
                MeasureSpec.makeMeasureSpec(place[3] - place[1], MeasureSpec.EXACTLY)
            )

            card.label?.let {
                // Wider than the circle: a name a bit longer than it fits on one line
                it.measure(
                    MeasureSpec.makeMeasureSpec(width + width / 2, MeasureSpec.EXACTLY),
                    MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED)
                )
            }
        }
    }

    override fun onLayout(changed: Boolean, left: Int, top: Int, right: Int, bottom: Int) {
        for (item in cardItems) {
            val card = cards[item] ?: continue
            val place = placeOnFrame(item)
            card.view.layout(place[0], place[1], place[2], place[3])

            card.label?.let {
                val labelLeft = (place[0] + place[2] - it.measuredWidth) / 2
                val labelTop = place[3] + labelGap
                it.layout(labelLeft, labelTop, labelLeft + it.measuredWidth, labelTop + it.measuredHeight)
            }
        }
    }

    /**
     * The video's frame as it's shown (scaled, moved next to a dialog), in this view's coordinates. The whole view before the video
     * has a size.
     */
    private fun updateFrame() {
        val frameView = frameView
        if (frameView != null && frameView.width > 0 && frameView.height > 0 && frameView.parent == parent) {
            frameView.getHitRect(frame)
            frame.offset(-left, -top)
        } else {
            frame.set(0, 0, measuredWidth, measuredHeight)
        }
    }

    private fun placeOnFrame(item: EndScreenItem): IntArray {
        return EndScreenPlacement.place(item, frame.left, frame.top, frame.width(), frame.height())
    }

    private fun addCard(item: EndScreenItem): Card {
        val context = context
        val isRound = item.type == EndScreenItem.TYPE_CHANNEL

        val view = FrameLayout(context)
        view.tag = item
        view.isFocusable = true
        view.contentDescription = item.title
        view.background = ColorDrawable(PLACEHOLDER_COLOR)
        view.foreground = createFocusRing(isRound)
        view.outlineProvider = object : ViewOutlineProvider() {
            override fun getOutline(v: View, outline: Outline) {
                if (isRound) {
                    outline.setOval(0, 0, v.width, v.height)
                } else {
                    outline.setRoundRect(0, 0, v.width, v.height, cornerRadius.toFloat())
                }
            }
        }
        view.clipToOutline = true
        view.setOnClickListener {
            exit()

            cardListener?.onCardClicked(item)
        }

        val image = ImageView(context)
        image.scaleType = ImageView.ScaleType.CENTER_CROP
        view.addView(image, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        Glide.with(context).load(item.imageUrl).into(image)

        var label: TextView? = null

        if (isRound) {
            label = createText(R.dimen.end_screen_title_text_size)
            label.text = item.title
            label.gravity = Gravity.CENTER_HORIZONTAL
            label.setShadowLayer(3f, 1f, 1f, LABEL_SHADOW_COLOR)
        } else {
            val title = createText(R.dimen.end_screen_title_text_size)
            title.text = item.title
            title.maxLines = 2
            title.setPadding(cardPadding, cardPadding * 2, cardPadding, cardPadding)
            title.background = GradientDrawable(
                GradientDrawable.Orientation.BOTTOM_TOP,
                intArrayOf(TITLE_SCRIM_COLOR, Color.TRANSPARENT)
            )
            view.addView(title, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT, Gravity.BOTTOM))

            val badgeText = if (item.type == EndScreenItem.TYPE_LINK) item.metadata else item.badge

            if (!TextUtils.isEmpty(badgeText)) {
                val badgePadding = resources.getDimensionPixelSize(R.dimen.end_screen_badge_padding)
                val badge = createText(R.dimen.end_screen_badge_text_size)
                badge.text = badgeText
                badge.setPadding(badgePadding * 2, badgePadding, badgePadding * 2, badgePadding)
                val background = GradientDrawable()
                background.setColor(BADGE_COLOR)
                background.cornerRadius = cornerRadius.toFloat()
                badge.background = background
                val params = LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT, Gravity.TOP or Gravity.END)
                params.setMargins(cardPadding, cardPadding, cardPadding, cardPadding)
                view.addView(badge, params)
            }
        }

        addView(view)

        if (label != null) {
            addView(label)
        }

        return Card(view, label)
    }

    private fun removeCard(card: Card) {
        if (card.view.hasFocus()) {
            // Not to the next view in the window: setItems moves it to another card or out of the cards
            card.view.clearFocus()
        }

        val cardView = card.view as ViewGroup

        for (i in 0 until cardView.childCount) {
            val child = cardView.getChildAt(i)

            if (child is ImageView) {
                // Not the activity's Glide: it throws once the activity is destroyed, and the player released in
                // PlaybackFragment#onDestroy takes the cards away (J9T6DZWN, T33S5T0B). The application's finds the load wherever it is.
                Glide.with(context.applicationContext).clear(child)
            }
        }

        removeView(card.view)

        card.label?.let { removeView(it) }
    }

    private fun createText(textSizeResId: Int): TextView {
        val text = TextView(context)
        text.setTextColor(Color.WHITE)
        text.setTextSize(TypedValue.COMPLEX_UNIT_PX, resources.getDimension(textSizeResId))
        text.maxLines = 1
        text.ellipsize = TextUtils.TruncateAt.END
        return text
    }

    private fun createFocusRing(isRound: Boolean): Drawable {
        val ring = GradientDrawable()
        ring.shape = if (isRound) GradientDrawable.OVAL else GradientDrawable.RECTANGLE
        ring.setStroke(focusStroke, Color.WHITE)
        ring.setColor(Color.TRANSPARENT)

        if (!isRound) {
            ring.cornerRadius = cornerRadius.toFloat()
        }

        val result = StateListDrawable()
        result.addState(intArrayOf(android.R.attr.state_focused), ring)
        result.addState(intArrayOf(), ColorDrawable(Color.TRANSPARENT))
        return result
    }

    companion object {
        private val TITLE_SCRIM_COLOR = 0xCC000000.toInt()
        private val BADGE_COLOR = 0xCC000000.toInt()
        private val PLACEHOLDER_COLOR = 0x80000000.toInt()
        private val LABEL_SHADOW_COLOR = Color.BLACK
    }
}
