package com.campsite1191.cove.ui.modern.playback

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.util.AttributeSet
import android.view.Gravity
import android.view.KeyEvent
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.annotation.Nullable
import androidx.core.content.ContextCompat
import androidx.core.widget.ImageViewCompat
import com.bumptech.glide.Glide
import com.bumptech.glide.load.resource.bitmap.CircleCrop
import com.campsite1191.cove.smartyoutubetv2.common.app.models.data.Video
import com.campsite1191.cove.R
import com.campsite1191.cove.ui.modern.common.ModernColorScheme
import com.campsite1191.cove.util.ChannelAvatars
import java.util.Locale
import kotlin.math.max
import kotlin.math.min

/**
 * Shorts screen: vertical video on the start side, details and actions on the end side.<br></br>
 * The background is drawn around the video area, the video surface shows through it.
 */
class ModernShortsOverlay(context: Context, @Nullable attrs: AttributeSet?) : FrameLayout(context, attrs) {
    private val backgroundPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val background = Path()
    private val videoRect = RectF()
    private lateinit var title: TextView
    private lateinit var channel: View
    private lateinit var subscribe: View
    private lateinit var actions: LinearLayout
    private lateinit var panel: LinearLayout
    private var listener: Listener? = null
    private val trackPaint = Paint()
    private val progressPaint = Paint()
    private val videoClip = Path()
    private val tick = Runnable { updatePlaybackState() }
    private lateinit var state: ImageView
    private lateinit var time: TextView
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
        fun getShortsPositionMs(): Long
        fun getShortsDurationMs(): Long
        fun isShortsPlaying(): Boolean
    }

    init {
        setWillNotDraw(false)
        backgroundPaint.color = if (ModernColorScheme.isLight(context)) {
            ContextCompat.getColor(context, R.color.modern_bg)
        } else {
            ModernColorScheme.background(context)
        }
        trackPaint.color = ContextCompat.getColor(context, R.color.modern_white_30)
        progressPaint.color = ModernColorScheme.accent(context)
    }

    override fun onFinishInflate() {
        super.onFinishInflate()
        panel = findViewById(R.id.modern_shorts_panel)
        title = findViewById(R.id.modern_shorts_title)
        channel = findViewById(R.id.modern_shorts_channel)
        subscribe = findViewById(R.id.modern_shorts_subscribe)
        actions = findViewById(R.id.modern_shorts_actions)
        state = findViewById(R.id.modern_shorts_state)
        time = findViewById(R.id.modern_shorts_time)

        bindRow(subscribe, R.drawable.modern_ic_add, context.getString(com.campsite1191.cove.smartyoutubetv2.common.R.string.action_subscribe))
        channel.setOnClickListener { listener!!.onShortsAction(com.campsite1191.cove.smartyoutubetv2.common.R.id.action_channel) }
        subscribe.setOnClickListener {
            listener!!.onShortsAction(com.campsite1191.cove.smartyoutubetv2.common.R.id.action_subscribe)
            // The player updates the state asynchronously
            postDelayed({ refreshActions() }, 500)
        }

        addAction(com.campsite1191.cove.smartyoutubetv2.common.R.id.action_thumbs_up, com.campsite1191.cove.smartyoutubetv2.common.R.string.action_like)
        addAction(com.campsite1191.cove.smartyoutubetv2.common.R.id.action_thumbs_down, com.campsite1191.cove.smartyoutubetv2.common.R.string.action_dislike)
        addAction(com.campsite1191.cove.smartyoutubetv2.common.R.id.action_chat, com.campsite1191.cove.smartyoutubetv2.common.R.string.open_comments)
        val more = addButton(R.drawable.modern_ic_more_vert, com.campsite1191.cove.smartyoutubetv2.common.R.string.context_menu)
        more.setOnClickListener { listener!!.onShortsMore() }
    }

    fun setListener(listener: Listener?) {
        this.listener = listener
    }

    fun bind(video: Video) {
        title.text = video.getTitle()
        bindRow(channel, 0, video.getAuthor())
        val avatar = channel.findViewById<ImageView>(R.id.modern_shorts_row_icon)
        ImageViewCompat.setImageTintList(avatar, null)
        refreshActions()
    }

    /**
     * A collaboration's first two channels as a group (see ChannelAvatars)
     */
    fun setChannelIcons(urls: List<String>?) {
        val request = ++channelIconRequest

        if (urls == null || urls.isEmpty() || !this::channel.isInitialized) {
            return
        }

        val avatar = channel.findViewById<ImageView>(R.id.modern_shorts_row_icon)

        if (urls.size == 1) {
            Glide.with(context).load(urls[0]).transform(CircleCrop()).into(avatar)
            return
        }

        // An avatar still loading would come over the group
        Glide.with(context).clear(avatar)
        ChannelAvatars.loadGroup(context, urls, resources.getDimensionPixelSize(R.dimen.modern_rail_avatar_size)) { group ->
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
        val subscribed = listener != null && listener.isShortsActionActive(com.campsite1191.cove.smartyoutubetv2.common.R.id.action_subscribe)
        bindRow(subscribe, if (subscribed) R.drawable.modern_ic_notifications_filled else R.drawable.modern_ic_add,
            context.getString(if (subscribed) com.campsite1191.cove.smartyoutubetv2.common.R.string.subscribed_to_channel else com.campsite1191.cove.smartyoutubetv2.common.R.string.action_subscribe))

        for (i in 0 until actions.childCount) {
            val button = actions.getChildAt(i)
            val id = button.tag
            if (id is Int && listener != null) {
                val icon = ModernActionStyle.iconOf(id, listener.isShortsActionActive(id))
                if (icon != 0) {
                    (button as ImageView).setImageResource(icon)
                }
            }
        }
    }

    fun setVideoRect(left: Int, top: Int, right: Int, bottom: Int) {
        videoRect.set(left.toFloat(), top.toFloat(), right.toFloat(), bottom.toFloat())

        // Play icon in the middle of the video, time at its bottom start
        val stateSize = resources.getDimensionPixelSize(R.dimen.modern_shorts_state_size)
        val stateParams = state.layoutParams as LayoutParams
        stateParams.leftMargin = (left + right - stateSize) / 2
        stateParams.topMargin = (top + bottom - stateSize) / 2
        state.layoutParams = stateParams

        val margin = resources.getDimensionPixelSize(R.dimen.modern_shorts_time_margin)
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

        val duration = listener.getShortsDurationMs()
        val position = max(0, listener.getShortsPositionMs())
        val progress = if (duration > 0) min(1f, position / duration.toFloat()) else 0f
        val paused = !listener.isShortsPlaying()

        if (progress != this.progress) {
            this.progress = progress
            invalidate()
        }

        state.visibility = if (paused) View.VISIBLE else View.GONE
        time.visibility = if (paused && duration > 0) View.VISIBLE else View.GONE

        if (paused && duration > 0) {
            time.text = String.format("%s / %s", formatTime(position), formatTime(duration))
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

    fun isPanelFocused(): Boolean {
        return panel.hasFocus()
    }

    /**
     * Keys while the video (not the panel) is focused.
     */
    fun onVideoKey(event: KeyEvent): Boolean {
        if (event.action != KeyEvent.ACTION_DOWN) {
            return isHandledKey(event.keyCode)
        }

        when (event.keyCode) {
            KeyEvent.KEYCODE_DPAD_DOWN -> {
                listener!!.onShortsNext()
                return true
            }
            KeyEvent.KEYCODE_DPAD_UP -> {
                listener!!.onShortsPrevious()
                return true
            }
            KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER -> {
                listener!!.onShortsTogglePlayback()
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
        val radius = resources.getDimension(R.dimen.modern_shorts_video_radius)
        background.reset()
        background.fillType = Path.FillType.EVEN_ODD
        background.addRect(0f, 0f, width.toFloat(), height.toFloat(), Path.Direction.CW)
        if (!videoRect.isEmpty) {
            background.addRoundRect(videoRect, radius, radius, Path.Direction.CW)
        }
        canvas.drawPath(background, backgroundPaint)

        if (!videoRect.isEmpty) {
            // Progress line along the bottom of the video, inside its rounded corners
            val height = resources.getDimensionPixelSize(R.dimen.modern_shorts_progress_height)
            videoClip.reset()
            videoClip.addRoundRect(videoRect, radius, radius, Path.Direction.CW)
            canvas.save()
            canvas.clipPath(videoClip)
            canvas.drawRect(videoRect.left, videoRect.bottom - height, videoRect.right, videoRect.bottom, trackPaint)
            canvas.drawRect(videoRect.left, videoRect.bottom - height, videoRect.left + videoRect.width() * progress, videoRect.bottom, progressPaint)
            canvas.restore()
        }

        super.onDraw(canvas)
    }

    private fun bindRow(row: View, iconResId: Int, text: CharSequence?) {
        val icon = row.findViewById<ImageView>(R.id.modern_shorts_row_icon)
        if (iconResId != 0) {
            icon.setImageResource(iconResId)
            ImageViewCompat.setImageTintList(icon, ContextCompat.getColorStateList(context, R.color.modern_pill_text))
        }
        (row.findViewById<TextView>(R.id.modern_shorts_row_text)).text = text
    }

    private fun addAction(actionId: Int, labelResId: Int) {
        val button = addButton(ModernActionStyle.iconOf(actionId, false), labelResId)
        button.tag = actionId
        button.setOnClickListener {
            listener!!.onShortsAction(actionId)
            // The player updates the state asynchronously
            postDelayed({ refreshActions() }, 500)
        }
    }

    private fun addButton(iconResId: Int, labelResId: Int): View {
        val button = ImageView(context)
        val size = resources.getDimensionPixelSize(R.dimen.modern_player_button)
        val padding = (size - resources.getDimensionPixelSize(R.dimen.modern_player_button_icon)) / 2
        button.setPadding(padding, padding, padding, padding)
        button.setImageResource(iconResId)
        button.setBackgroundResource(R.drawable.modern_player_button_bg_grouped)
        button.isFocusable = true
        button.isFocusableInTouchMode = true
        button.contentDescription = context.getString(labelResId)
        val tint = ContextCompat.getColorStateList(context, R.color.modern_pill_text)
        ImageViewCompat.setImageTintList(button, tint)
        val params = LinearLayout.LayoutParams(size, size)
        params.rightMargin = resources.getDimensionPixelSize(R.dimen.modern_player_group_gap) * 2
        actions.addView(button, params)
        return button
    }

    companion object {
        private const val TICK_MS = 250L

        private fun formatTime(ms: Long): String {
            val seconds = ms / 1_000
            return String.format(Locale.US, "%d:%02d", seconds / 60, seconds % 60)
        }

        private fun isHandledKey(keyCode: Int): Boolean {
            return keyCode == KeyEvent.KEYCODE_DPAD_DOWN || keyCode == KeyEvent.KEYCODE_DPAD_UP || keyCode == KeyEvent.KEYCODE_DPAD_CENTER
                    || keyCode == KeyEvent.KEYCODE_ENTER || keyCode == KeyEvent.KEYCODE_DPAD_LEFT || keyCode == KeyEvent.KEYCODE_DPAD_RIGHT
        }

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

        @JvmStatic
        fun inflate(parent: ViewGroup): ModernShortsOverlay {
            return LayoutInflater.from(parent.context).inflate(R.layout.modern_shorts_overlay, parent, false) as ModernShortsOverlay
        }
    }
}
