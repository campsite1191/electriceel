package com.campsite1191.cove.ui.playback

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.util.AttributeSet
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.widget.AppCompatImageView
import android.content.res.ColorStateList
import android.util.TypedValue
import androidx.annotation.Nullable
import androidx.core.content.ContextCompat
import androidx.core.content.res.getColorOrThrow
import androidx.core.graphics.withClip
import androidx.core.widget.ImageViewCompat
import coil3.dispose
import coil3.load
import coil3.request.transformations
import coil3.transform.CircleCropTransformation
import com.campsite1191.cove.R
import com.campsite1191.cove.media.googlecommon.common.helpers.ServiceHelper
import com.campsite1191.cove.model.Video
import com.campsite1191.cove.ui.components.ColorScheme
import com.campsite1191.cove.util.ChannelAvatars
import kotlin.math.max
import kotlin.math.min
import kotlin.properties.Delegates

/**
 * Shorts screen: vertical video on the start side, details and actions on the end side.<br></br>
 * The background is drawn around the video area, the video surface shows through it.
 */
class ShortsOverlay(context: Context) : FrameLayout(context) {
    private val backgroundPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val background = Path()
    private val videoRect = RectF()
    private var title: TextView by Delegates.notNull()
    private var channelBacking: View? = null
    private var channel: View
        get() = requireNotNull(channelBacking)
        set(value) {
            channelBacking = value
        }
    private var subscribe: View by Delegates.notNull()
    private var actions: LinearLayout by Delegates.notNull()
    private var panel: LinearLayout by Delegates.notNull()
    private var listener: Listener? = null
    private val trackPaint = Paint()
    private val progressPaint = Paint()
    private val videoClip = Path()
    private val tick: Runnable = { updatePlaybackState() }
    private var state: ImageView by Delegates.notNull()
    private var time: TextView by Delegates.notNull()
    private var progress = 0f

    // A load started for an earlier video doesn't replace the avatar of the next one
    private var channelIconRequest = 0

    interface Listener {
        fun onShortsAction(actionId: Int)
        fun onShortsNext()
        fun onShortsPrevious()
        fun onShortsTogglePlayback()
        fun onShortsMore()
        fun isShortsActionActive(actionId: Int): Boolean
        val shortsPositionMs: Long
        val shortsDurationMs: Long
        fun isShortsPlaying(): Boolean
    }

    init {
        setWillNotDraw(false)
        backgroundPaint.color = ColorScheme.background(context)
        trackPaint.color = ContextCompat.getColor(context, R.color.white_30)
        progressPaint.color = ColorScheme.accent(context)
        buildChildren()
    }

    private fun dimen(id: Int): Int = resources.getDimensionPixelSize(id)

    private fun buildChildren() {
        layoutDirection = LAYOUT_DIRECTION_LTR
        visibility = GONE

        panel = LinearLayout(context).apply {
            id = R.id.shorts_panel
            orientation = LinearLayout.VERTICAL
            layoutParams = LayoutParams(dimen(R.dimen.shorts_panel_width), LayoutParams.WRAP_CONTENT).apply {
                marginStart = dimen(R.dimen.shorts_panel_left)
                topMargin = dimen(R.dimen.shorts_panel_top)
            }
        }
        title = TextView(context).apply {
            id = R.id.shorts_title
            ellipsize = android.text.TextUtils.TruncateAt.END
            includeFontPadding = false
            maxLines = 2
            setPadding(dimen(R.dimen.shorts_padding), dimen(R.dimen.shorts_padding), dimen(R.dimen.shorts_padding), dimen(R.dimen.shorts_padding))
            setTextColor(ContextCompat.getColor(context, R.color.text_primary))
            setTextSize(TypedValue.COMPLEX_UNIT_PX, resources.getDimension(R.dimen.shorts_title_size))
            setTypeface(typeface, android.graphics.Typeface.BOLD)
        }
        panel.addView(title, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT))

        channel = createRow().also { it.id = R.id.shorts_channel; panel.addView(it) }
        subscribe = createRow().also { it.id = R.id.shorts_subscribe; panel.addView(it) }

        actions = LinearLayout(context).apply {
            id = R.id.shorts_actions
            orientation = LinearLayout.HORIZONTAL
            val h = dimen(R.dimen.badge_padding_h)
            setPadding(h, 0, h, 0)
        }
        panel.addView(actions, LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
            topMargin = dimen(R.dimen.shorts_row_gap)
        })
        addView(panel)

        state = AppCompatImageView(context).apply {
            id = R.id.shorts_state
            val size = dimen(R.dimen.shorts_state_size)
            layoutParams = LayoutParams(size, size)
            setBackgroundResource(R.drawable.shorts_state_bg)
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
            setPadding(dimen(R.dimen.shorts_state_padding), dimen(R.dimen.shorts_state_padding), dimen(R.dimen.shorts_state_padding), dimen(R.dimen.shorts_state_padding))
            setImageResource(R.drawable.ic_play_arrow_filled)
            ImageViewCompat.setImageTintList(this, ColorStateList.valueOf(ContextCompat.getColor(context, R.color.text_primary)))
            visibility = GONE
        }
        addView(state)

        time = TextView(context).apply {
            id = R.id.shorts_time
            layoutParams = LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT)
            setBackgroundResource(R.drawable.duration_bg)
            includeFontPadding = false
            val h = dimen(R.dimen.shorts_time_padding_h)
            val v = dimen(R.dimen.shorts_time_padding_v)
            setPadding(h, v, h, v)
            setTextColor(ContextCompat.getColor(context, R.color.text_primary))
            setTextSize(TypedValue.COMPLEX_UNIT_PX, resources.getDimension(R.dimen.tile_meta_size))
            setTypeface(typeface, android.graphics.Typeface.BOLD)
            visibility = GONE
        }
        addView(time)

        bindRow(subscribe, R.drawable.ic_add, context.getString(com.campsite1191.cove.R.string.action_subscribe))
        channel.setOnClickListener { requireNotNull(listener).onShortsAction(com.campsite1191.cove.R.id.action_channel) }
        subscribe.setOnClickListener {
            requireNotNull(listener).onShortsAction(com.campsite1191.cove.R.id.action_subscribe)
            // The player updates the state asynchronously
            postDelayed({ refreshActions() }, 500)
        }

        addAction(com.campsite1191.cove.R.id.action_thumbs_up, com.campsite1191.cove.R.string.action_like)
        addAction(com.campsite1191.cove.R.id.action_thumbs_down, com.campsite1191.cove.R.string.action_dislike)
        addAction(com.campsite1191.cove.R.id.action_chat, com.campsite1191.cove.R.string.open_comments)
        val more = addButton(R.drawable.ic_more_vert, com.campsite1191.cove.R.string.context_menu)
        more.setOnClickListener { requireNotNull(listener).onShortsMore() }
    }

    private fun createRow(): LinearLayout = LinearLayout(context).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dimen(R.dimen.shorts_row_height)).apply {
            topMargin = dimen(R.dimen.shorts_row_gap)
        }
        setBackgroundResource(R.drawable.suggestion_bg)
        isFocusable = true
        isFocusableInTouchMode = true
        val p = dimen(R.dimen.shorts_padding)
        setPadding(p, 0, p, 0)

        val avatar = ImageView(context).apply {
            id = R.id.shorts_row_icon
            val size = dimen(R.dimen.rail_avatar_size)
            layoutParams = LinearLayout.LayoutParams(size, size).apply { marginEnd = p }
            isDuplicateParentStateEnabled = true
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
            scaleType = ImageView.ScaleType.CENTER_INSIDE
        }
        addView(avatar)
        val text = TextView(context).apply {
            id = R.id.shorts_row_text
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT)
            isDuplicateParentStateEnabled = true
            ellipsize = android.text.TextUtils.TruncateAt.END
            typeface = android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL)
            includeFontPadding = false
            isSingleLine = true
            setTextColor(ContextCompat.getColor(context, R.color.pill_text))
            setTextSize(TypedValue.COMPLEX_UNIT_PX, resources.getDimension(R.dimen.rail_label_size))
        }
        addView(text)
    }

    fun updateListener(listener: Listener?) {
        this.listener = listener
    }

    fun bind(video: Video) {
        title.text = video.displayTitle()
        bindRow(channel, 0, video.displayAuthor())
        val avatar = channel.findViewById<ImageView>(R.id.shorts_row_icon)
        ImageViewCompat.setImageTintList(avatar, null)
        refreshActions()
    }

    /**
     * A collaboration's first two channels as a group (see ChannelAvatars)
     */
    fun updateChannelIcons(urls: List<String>?) {
        val request = ++channelIconRequest

        if (urls == null || urls.isEmpty() || !(channelBacking != null)) {
            return
        }

        val avatar = channel.findViewById<ImageView>(R.id.shorts_row_icon)

        if (urls.size == 1) {
            avatar.load(urls[0]) { transformations(CircleCropTransformation()) }
            return
        }

        // An avatar still loading would come over the group
        avatar.dispose()
        ChannelAvatars.loadGroup(context, urls, resources.getDimensionPixelSize(R.dimen.rail_avatar_size)) { group ->
            if (group != null && request == channelIconRequest) {
                avatar.setImageDrawable(group)
            }
        }
    }

    /**
     * Re-read like/dislike states from the player actions.
     */
    fun refreshActions() {
        val listener = listener
        val subscribed = listener != null && listener.isShortsActionActive(com.campsite1191.cove.R.id.action_subscribe)
        bindRow(
            subscribe,
            if (subscribed) R.drawable.ic_notifications_filled else R.drawable.ic_add,
            context.getString(if (subscribed) com.campsite1191.cove.R.string.subscribed_to_channel else com.campsite1191.cove.R.string.action_subscribe)
        )

        for (i in 0 until actions.childCount) {
            val button = actions.getChildAt(i)
            val id = button.tag
            if (id is Int && listener != null) {
                val icon = ActionStyle.iconOf(id, listener.isShortsActionActive(id))
                if (icon != 0) {
                    (button as ImageView).setImageResource(icon)
                }
            }
        }
    }

    fun setVideoRect(left: Int, top: Int, right: Int, bottom: Int) {
        videoRect.set(left.toFloat(), top.toFloat(), right.toFloat(), bottom.toFloat())

        // Play icon in the middle of the video, time at its bottom start
        val stateSize = resources.getDimensionPixelSize(R.dimen.shorts_state_size)
        val stateParams = state.layoutParams as LayoutParams
        stateParams.leftMargin = (left + right - stateSize) / 2
        stateParams.topMargin = (top + bottom - stateSize) / 2
        state.layoutParams = stateParams

        val margin = resources.getDimensionPixelSize(R.dimen.shorts_time_margin)
        val timeParams = time.layoutParams as LayoutParams
        timeParams.gravity = Gravity.BOTTOM or Gravity.START
        timeParams.leftMargin = left + margin
        timeParams.bottomMargin = if (height > 0) height - bottom + margin else margin
        time.layoutParams = timeParams

        invalidate()
    }

    /**
     * Like the reference: a thin progress line at the bottom of the video; while paused a play icon in the middle and
     * the time. OK toggles the playback.
     */
    private fun updatePlaybackState() {
        removeCallbacks(tick)
        val listener = listener

        if (listener == null || !isShown) {
            return
        }

        val duration = listener.shortsDurationMs
        val position = max(0, listener.shortsPositionMs)
        val progress = if (duration > 0) min(1f, position / duration.toFloat()) else 0f
        val paused = !listener.isShortsPlaying()

        if (progress != this.progress) {
            this.progress = progress
            invalidate()
        }

        state.visibility = if (paused) View.VISIBLE else View.GONE
        time.visibility = if (paused && duration > 0) View.VISIBLE else View.GONE

        if (paused && duration > 0) {
            time.text = context.getString(R.string.shorts_time, ServiceHelper.millisToTimeText(position), ServiceHelper.millisToTimeText(duration))
        }

        postDelayed(tick, TICK_MS)
    }

    override fun onVisibilityChanged(changedView: View, visibility: Int) {
        super.onVisibilityChanged(changedView, visibility)
        updatePlaybackState()
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        updatePlaybackState()
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        removeCallbacks(tick)
    }

    fun isPanelFocused(): Boolean = panel.hasFocus()

    /**
     * Keys while the video (not the panel) is focused.
     */
    fun onVideoKey(event: KeyEvent): Boolean {
        if (event.action != KeyEvent.ACTION_DOWN) {
            return isHandledKey(event.keyCode)
        }

        when (event.keyCode) {
            KeyEvent.KEYCODE_DPAD_DOWN -> {
                requireNotNull(listener).onShortsNext()
                return true
            }

            KeyEvent.KEYCODE_DPAD_UP -> {
                requireNotNull(listener).onShortsPrevious()
                return true
            }

            KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER -> {
                requireNotNull(listener).onShortsTogglePlayback()
                // The new state shows at once, not at the next tick
                post { updatePlaybackState() }
                return true
            }

            KeyEvent.KEYCODE_DPAD_RIGHT -> {
                title.isFocusable = false
                channel.requestFocus()
                return true
            }

            KeyEvent.KEYCODE_DPAD_LEFT -> {
                return true
            }
        }

        return false
    }

    /**
     * Left from the panel goes back to the video.
     */
    fun onPanelKey(event: KeyEvent): Boolean {
        if (event.action == KeyEvent.ACTION_DOWN && movePanelFocus(event.keyCode)) {
            return true
        }

        if (event.action == KeyEvent.ACTION_DOWN && event.keyCode == KeyEvent.KEYCODE_DPAD_LEFT) {
            val focused = findFocus()
            val next = focused?.focusSearch(View.FOCUS_LEFT)
            if (next == null || !isInside(next, panel)) {
                focused?.clearFocus()
                return true
            }
        }

        if (event.action == KeyEvent.ACTION_DOWN && event.keyCode == KeyEvent.KEYCODE_BACK) {
            val focused = findFocus()
            if (focused != null) {
                focused.clearFocus()
                return true
            }
        }

        return false
    }

    /**
     * Panel order, top to bottom: channel, subscribe, actions row. Down from a row always reaches the first item
     * of the next one (a geometric search picks whatever button is closest), the ends of the panel keep the focus.
     */
    private fun movePanelFocus(keyCode: Int): Boolean {
        val focused = findFocus() ?: return false

        val inActions = focused.parent == actions

        when (keyCode) {
            KeyEvent.KEYCODE_DPAD_DOWN -> {
                if (focused == channel) {
                    return subscribe.requestFocus()
                }
                if (focused == subscribe) {
                    return actions.getChildAt(0).requestFocus()
                }
                return inActions
            }

            KeyEvent.KEYCODE_DPAD_UP -> {
                if (inActions) {
                    return subscribe.requestFocus()
                }
                if (focused == subscribe) {
                    return channel.requestFocus()
                }
                return focused == channel
            }

            KeyEvent.KEYCODE_DPAD_RIGHT -> {
                return !inActions || focused == actions.getChildAt(actions.childCount - 1)
            }
        }

        return false
    }

    override fun onDraw(canvas: Canvas) {
        // Everything but the video area (rounded)
        val radius = resources.getDimension(R.dimen.shorts_video_radius)
        background.reset()
        background.fillType = Path.FillType.EVEN_ODD
        background.addRect(0f, 0f, width.toFloat(), height.toFloat(), Path.Direction.CW)
        if (!videoRect.isEmpty) {
            background.addRoundRect(videoRect, radius, radius, Path.Direction.CW)
        }
        canvas.drawPath(background, backgroundPaint)

        if (!videoRect.isEmpty) {
            // Progress line along the bottom of the video, inside its rounded corners
            val height = resources.getDimensionPixelSize(R.dimen.shorts_progress_height)
            videoClip.reset()
            videoClip.addRoundRect(videoRect, radius, radius, Path.Direction.CW)
            canvas.withClip(videoClip) {
                drawRect(videoRect.left, videoRect.bottom - height, videoRect.right, videoRect.bottom, trackPaint)
                drawRect(videoRect.left, videoRect.bottom - height, videoRect.left + videoRect.width() * progress, videoRect.bottom, progressPaint)
            }
        }

        super.onDraw(canvas)
    }

    private fun bindRow(row: View, iconResId: Int, text: CharSequence?) {
        val icon = row.findViewById<ImageView>(R.id.shorts_row_icon)
        if (iconResId != 0) {
            icon.setImageResource(iconResId)
            ImageViewCompat.setImageTintList(icon, ContextCompat.getColorStateList(context, R.color.pill_text))
        }
        (row.findViewById<TextView>(R.id.shorts_row_text)).text = text
    }

    private fun addAction(actionId: Int, labelResId: Int) {
        val button = addButton(ActionStyle.iconOf(actionId, false), labelResId)
        button.tag = actionId
        button.setOnClickListener {
            requireNotNull(listener).onShortsAction(actionId)
            // The player updates the state asynchronously
            postDelayed({ refreshActions() }, 500)
        }
    }

    private fun addButton(iconResId: Int, labelResId: Int): View {
        val button = ImageView(context)
        val size = resources.getDimensionPixelSize(R.dimen.player_button)
        val padding = (size - resources.getDimensionPixelSize(R.dimen.player_button_icon)) / 2
        button.setPadding(padding, padding, padding, padding)
        button.setImageResource(iconResId)
        button.setBackgroundResource(R.drawable.player_button_bg_grouped)
        button.isFocusable = true
        button.isFocusableInTouchMode = true
        button.contentDescription = context.getString(labelResId)
        val tint = ContextCompat.getColorStateList(context, R.color.pill_text)
        ImageViewCompat.setImageTintList(button, tint)
        val params = LinearLayout.LayoutParams(size, size)
        params.rightMargin = resources.getDimensionPixelSize(R.dimen.player_group_gap) * 2
        actions.addView(button, params)
        return button
    }

    companion object {
        private const val TICK_MS = 250L

        private fun isHandledKey(keyCode: Int): Boolean = keyCode == KeyEvent.KEYCODE_DPAD_DOWN || keyCode == KeyEvent.KEYCODE_DPAD_UP || keyCode == KeyEvent.KEYCODE_DPAD_CENTER ||
            keyCode == KeyEvent.KEYCODE_ENTER || keyCode == KeyEvent.KEYCODE_DPAD_LEFT || keyCode == KeyEvent.KEYCODE_DPAD_RIGHT

        private fun isInside(view: View, parent: View): Boolean {
            var current: View? = view
            while (current != null) {
                if (current == parent) {
                    return true
                }
                current = current.parent as? View
            }
            return false
        }

        fun inflate(parent: ViewGroup): ShortsOverlay = ShortsOverlay(parent.context).also {
            it.layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        }
    }
}
