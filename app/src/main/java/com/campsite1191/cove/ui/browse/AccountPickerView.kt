package com.campsite1191.cove.ui.browse

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Canvas
import android.util.TypedValue
import android.view.FocusFinder
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.widget.AppCompatImageView
import androidx.core.content.ContextCompat
import androidx.core.graphics.withClip
import androidx.core.graphics.withTranslation
import androidx.core.view.isNotEmpty
import androidx.core.widget.ImageViewCompat
import coil3.load
import coil3.request.error
import coil3.request.placeholder
import coil3.request.transformations
import coil3.transform.CircleCropTransformation
import com.campsite1191.cove.R
import com.campsite1191.cove.R as CommonR
import com.campsite1191.cove.media.mediaserviceinterfaces.oauth.Account
import com.campsite1191.cove.ui.components.ColorScheme
import com.campsite1191.cove.ui.components.RingFrame
import com.campsite1191.cove.util.ImageRefresh
import com.campsite1191.cove.util.ViewUtil

/** Profile picker: one round tile per account, an "add account" tile and the guest button (built in code). */
class AccountPickerView(context: Context) : FrameLayout(context) {
    interface Listener {
        fun onAccountSelected(account: Account?)
        fun onAccountSettings()
        fun onAddAccount()
    }

    private val scroll: HorizontalScrollView
    private val accountsView: LinearLayout
    private val guest: TextView
    private var ringExtent = 0f
    private var listener: Listener? = null
    private val failedAvatars = hashMapOf<ImageView, String>()

    init {
        setWillNotDraw(false)
        clipChildren = false
        isClickable = true
        setBackgroundColor(ColorScheme.shelfBackground(context))
        val res = resources
        ringExtent = res.getDimension(R.dimen.focus_ring_inset) + res.getDimension(R.dimen.focus_ring_width)

        val title = TextView(context).apply {
            id = R.id.picker_title
            val lp = FrameLayout.LayoutParams(FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.CENTER_HORIZONTAL)
            lp.topMargin = res.getDimensionPixelSize(R.dimen.picker_title_top)
            layoutParams = lp
            setTypeface(typeface, android.graphics.Typeface.BOLD)
            includeFontPadding = false
            setText(R.string.who_is_watching)
            setTextColor(ColorScheme.textPrimary(context))
            setTextSize(TypedValue.COMPLEX_UNIT_PX, res.getDimension(R.dimen.picker_title_size))
        }
        addView(title)

        scroll = HorizontalScrollView(context).apply {
            id = R.id.picker_scroll
            val lp = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT)
            lp.topMargin = res.getDimensionPixelSize(R.dimen.picker_row_top)
            layoutParams = lp
            isFillViewport = true
            overScrollMode = View.OVER_SCROLL_NEVER
            isHorizontalScrollBarEnabled = false
            setOnScrollChangeListener { _, _, _, _, _ -> invalidate() }
        }
        accountsView = LinearLayout(context).apply {
            id = R.id.picker_accounts
            clipChildren = false
            clipToPadding = false
            gravity = Gravity.CENTER_HORIZONTAL
            orientation = LinearLayout.HORIZONTAL
            val pad = res.getDimensionPixelSize(R.dimen.content_left)
            setPadding(pad, 0, pad, 0)
        }
        scroll.addView(accountsView, FrameLayout.LayoutParams(FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT))
        addView(scroll)

        guest = TextView(context).apply {
            id = R.id.picker_guest
            val lp = FrameLayout.LayoutParams(res.getDimensionPixelSize(R.dimen.picker_guest_width), res.getDimensionPixelSize(R.dimen.player_button), Gravity.CENTER_HORIZONTAL)
            lp.topMargin = res.getDimensionPixelSize(R.dimen.picker_guest_top)
            layoutParams = lp
            setBackgroundResource(R.drawable.player_pill_bg)
            isFocusable = true
            isFocusableInTouchMode = true
            typeface = android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL)
            gravity = Gravity.CENTER
            includeFontPadding = false
            setText(R.string.watch_as_guest)
            setTextColor(ContextCompat.getColor(context, R.color.pill_text))
            setTextSize(TypedValue.COMPLEX_UNIT_PX, res.getDimension(R.dimen.player_pill_text))
            setOnClickListener { listener?.onAccountSelected(null) }
        }
        addView(guest)
    }

    override fun focusSearch(focused: View, direction: Int): View {
        val next = FocusFinder.getInstance().findNextFocus(this, focused, direction)
        return next ?: focused
    }

    fun updateListener(listener: Listener?) {
        this.listener = listener
    }

    fun updateAccounts(accounts: List<Account>?) {
        accountsView.removeAllViews()
        failedAvatars.clear()
        val gap = resources.getDimensionPixelSize(R.dimen.picker_gap)
        var focus: View? = null

        if (accounts != null) {
            for (account in accounts) {
                val tile = addTile(gap)
                bindAccount(tile, account)
                if (account.isSelected || focus == null) {
                    focus = tile.findViewById(R.id.account_avatar_frame)
                }
            }
        }
        val add = addTile(gap)
        bindAdd(add)
        if (focus == null) focus = add.findViewById(R.id.account_avatar_frame)
        val target = focus as View
        target.requestFocus()
        post { if (!target.hasFocus()) target.requestFocus() }
    }

    private fun addTile(gap: Int): View {
        val res = resources
        val tile = LinearLayout(context).apply {
            clipChildren = false
            clipToPadding = false
            gravity = Gravity.CENTER_HORIZONTAL
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(res.getDimensionPixelSize(R.dimen.picker_avatar), LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                if (accountsView.isNotEmpty()) marginStart = gap
            }
        }
        val frame = RingFrame(context).apply {
            id = R.id.account_avatar_frame
            val size = res.getDimensionPixelSize(R.dimen.picker_avatar)
            layoutParams = LinearLayout.LayoutParams(size, size)
            setBackgroundResource(R.drawable.account_circle)
            isFocusable = true
            isFocusableInTouchMode = true
        }
        val avatar = ImageView(context).apply {
            id = R.id.account_avatar
            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
            scaleType = ImageView.ScaleType.CENTER_CROP
        }
        frame.addView(avatar)
        val add = AppCompatImageView(context).apply {
            id = R.id.account_add
            val size = res.getDimensionPixelSize(R.dimen.picker_add_icon)
            layoutParams = FrameLayout.LayoutParams(size, size, Gravity.CENTER)
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
            setImageResource(R.drawable.ic_add)
            ImageViewCompat.setImageTintList(this, ColorStateList.valueOf(ColorScheme.textPrimary(context)))
            visibility = View.GONE
        }
        frame.addView(add)
        tile.addView(frame)
        tile.addView(TextView(context).apply {
            id = R.id.account_name
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                topMargin = res.getDimensionPixelSize(R.dimen.picker_name_top)
            }
            ellipsize = android.text.TextUtils.TruncateAt.END
            includeFontPadding = false
            maxWidth = res.getDimensionPixelSize(R.dimen.tile_width_row)
            isSingleLine = true
            setTextColor(ColorScheme.textSecondary(context))
            typeface = android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL)
            setTextSize(TypedValue.COMPLEX_UNIT_PX, res.getDimension(R.dimen.picker_name_size))
        })
        tile.addView(TextView(context).apply {
            id = R.id.account_handle
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                topMargin = res.getDimensionPixelSize(R.dimen.picker_handle_top)
            }
            ellipsize = android.text.TextUtils.TruncateAt.END
            includeFontPadding = false
            isSingleLine = true
            setTextColor(ColorScheme.textSecondary(context))
            setTextSize(TypedValue.COMPLEX_UNIT_PX, res.getDimension(R.dimen.picker_handle_size))
        })
        tile.addView(AppCompatImageView(context).apply {
            id = R.id.account_settings
            val size = res.getDimensionPixelSize(R.dimen.picker_gear)
            layoutParams = LinearLayout.LayoutParams(size, size).apply { topMargin = res.getDimensionPixelSize(R.dimen.picker_gear_top) }
            setBackgroundResource(R.drawable.player_button_bg)
            contentDescription = context.getString(R.string.settings_accounts)
            isFocusable = true
            isFocusableInTouchMode = true
            val pad = res.getDimensionPixelSize(R.dimen.picker_gear_padding)
            setPadding(pad, pad, pad, pad)
            setImageResource(R.drawable.ic_settings)
            ImageViewCompat.setImageTintList(this, ColorStateList.valueOf(ContextCompat.getColor(context, R.color.top_bar_content)))
            visibility = View.INVISIBLE
        })
        accountsView.addView(tile)
        return tile
    }

    private fun bindAccount(tile: View, account: Account) {
        val frame = tile.findViewById<RingFrame>(R.id.account_avatar_frame)
        val avatar = tile.findViewById<ImageView>(R.id.account_avatar)
        val name = tile.findViewById<TextView>(R.id.account_name)
        val handle = tile.findViewById<TextView>(R.id.account_handle)
        val settings = tile.findViewById<View>(R.id.account_settings)
        name.text = account.name ?: account.email
        frame.contentDescription = name.text
        handle.text = if (account.name != null) account.email else null
        handle.visibility = if (handle.text.isNotEmpty()) View.VISIBLE else View.GONE
        loadAvatar(avatar, account.avatarImageUrl)
        frame.setOnClickListener { listener?.onAccountSelected(account) }
        settings.setOnClickListener { listener?.onAccountSettings() }
        val focusListener = OnFocusChangeListener { _, _ -> updateTile(tile) }
        frame.updateExtraFocusListener(focusListener)
        settings.setOnFocusChangeListener(focusListener)
        updateTile(tile)
    }

    private fun loadAvatar(avatar: ImageView, url: String?) {
        val version = ImageRefresh.getVersion(context, url)
        avatar.load(url) {
            if (version != 0L) memoryCacheKeyExtra(ImageRefresh.VERSION_KEY, ImageRefresh.getVersionKey(version))
            transformations(CircleCropTransformation())
            placeholder(R.drawable.ic_account_circle)
            error(R.drawable.ic_account_circle)
            listener(onSuccess = { _, result ->
                ImageRefresh.onShown(context, result.request.data, version, result.dataSource) {}
            })
        }
    }

    private fun bindAdd(tile: View) {
        val frame = tile.findViewById<RingFrame>(R.id.account_avatar_frame)
        tile.findViewById<View>(R.id.account_add).visibility = View.VISIBLE
        tile.findViewById<TextView>(R.id.account_name).setText(CommonR.string.add_account)
        frame.contentDescription = tile.context.getString(CommonR.string.add_account)
        tile.findViewById<View>(R.id.account_handle).visibility = View.GONE
        tile.findViewById<View>(R.id.account_settings).visibility = View.GONE
        frame.setOnClickListener { listener?.onAddAccount() }
        frame.updateExtraFocusListener { _, _ -> updateTile(tile) }
        updateTile(tile)
    }

    private fun updateTile(tile: View) {
        val frame = tile.findViewById<View>(R.id.account_avatar_frame)
        val settings = tile.findViewById<View>(R.id.account_settings)
        val active = frame.hasFocus() || settings.hasFocus()
        tile.findViewById<TextView>(R.id.account_name).setTextColor(
            if (active) ColorScheme.textPrimary(context) else ColorScheme.textSecondary(context)
        )
        if (settings.visibility != View.GONE) settings.visibility = if (active) View.VISIBLE else View.INVISIBLE
        accountsView.invalidate()
        invalidate()
    }

    override fun dispatchDraw(canvas: Canvas) {
        super.dispatchDraw(canvas)
        canvas.withClip(scroll.left.toFloat(), scroll.top - ringExtent, scroll.right.toFloat(), scroll.bottom + ringExtent) {
            for (i in 0 until accountsView.childCount) {
                val tile = accountsView.getChildAt(i) as ViewGroup
                val frame = tile.findViewById<RingFrame>(R.id.account_avatar_frame)
                withTranslation(
                    (scroll.left - scroll.scrollX + accountsView.left + tile.left).toFloat(),
                    (scroll.top + accountsView.top + tile.top).toFloat()
                ) { frame.drawRing(this) }
            }
        }
    }

    companion object {
        fun inflate(parent: ViewGroup): AccountPickerView = AccountPickerView(parent.context).also {
            it.layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        }
    }
}
