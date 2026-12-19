package com.liskovsoft.smartyoutubetv2.tv.ui.modern.browse

import com.liskovsoft.smartyoutubetv2.common.R as CommonR

import android.content.Context
import android.graphics.Canvas
import android.graphics.drawable.Drawable
import android.util.AttributeSet
import android.view.FocusFinder
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import com.bumptech.glide.Glide
import com.bumptech.glide.RequestBuilder
import com.bumptech.glide.load.DataSource
import com.bumptech.glide.load.engine.GlideException
import com.bumptech.glide.load.resource.bitmap.CircleCrop
import com.bumptech.glide.request.RequestListener
import com.bumptech.glide.request.target.Target
import com.liskovsoft.mediaserviceinterfaces.oauth.Account
import com.liskovsoft.smartyoutubetv2.common.utils.ImageRefresh
import com.liskovsoft.smartyoutubetv2.common.utils.NetworkReturn
import com.liskovsoft.smartyoutubetv2.tv.R
import com.liskovsoft.smartyoutubetv2.tv.ui.modern.common.ModernColorScheme
import com.liskovsoft.smartyoutubetv2.tv.ui.modern.widgets.ModernRingFrame
import com.liskovsoft.smartyoutubetv2.tv.util.ViewUtil

/**
 * Profile picker: one round tile per account, an "add account" tile and the guest button.
 */
class ModernAccountPickerView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
) : FrameLayout(context, attrs) {
    interface Listener {
        fun onAccountSelected(account: Account?)
        fun onAccountSettings()
        fun onAddAccount()
    }

    private lateinit var scroll: HorizontalScrollView
    private lateinit var accountsView: LinearLayout
    private lateinit var guest: View
    private var ringExtent = 0f
    private var listener: Listener? = null
    private val failedAvatars = hashMapOf<ImageView, String>()
    private val networkListener = object : NetworkReturn.Listener {
        override fun onNetworkReturned() { onNetworkReturned() }
    }

    init {
        setWillNotDraw(false)
    }

    override fun onFinishInflate() {
        super.onFinishInflate()
        val gradient = ModernColorScheme.backgroundDrawable(context)
        if (gradient != null) {
            background = gradient
        }
        scroll = findViewById(R.id.modern_picker_scroll)
        accountsView = findViewById(R.id.modern_picker_accounts)
        scroll.setOnScrollChangeListener { _, _, _, _, _ -> invalidate() }
        ringExtent = resources.getDimension(R.dimen.modern_focus_ring_inset) +
            resources.getDimension(R.dimen.modern_focus_ring_width)
        guest = findViewById(R.id.modern_picker_guest)
        guest.setOnClickListener { listener?.onAccountSelected(null) }
    }

    override fun focusSearch(focused: View, direction: Int): View {
        val next = FocusFinder.getInstance().findNextFocus(this, focused, direction)
        return next ?: focused
    }

    fun setListener(listener: Listener?) {
        this.listener = listener
    }

    fun setAccounts(accounts: List<Account>?) {
        accountsView.removeAllViews()
        failedAvatars.clear()
        NetworkReturn.removeListener(networkListener)
        val gap = resources.getDimensionPixelSize(R.dimen.modern_picker_gap)
        var focus: View? = null

        if (accounts != null) {
            for (account in accounts) {
                val tile = addTile(gap)
                bindAccount(tile, account)
                if (account.isSelected || focus == null) {
                    focus = tile.findViewById(R.id.modern_account_avatar_frame)
                }
            }
        }

        val add = addTile(gap)
        bindAdd(add)

        if (focus == null) {
            focus = add.findViewById(R.id.modern_account_avatar_frame)
        }

        val target = focus as View
        target.requestFocus()
        post {
            if (!target.hasFocus()) {
                target.requestFocus()
            }
        }
    }

    private fun addTile(gap: Int): View {
        val tile = LayoutInflater.from(context).inflate(R.layout.modern_account_tile, accountsView, false)
        val params = tile.layoutParams as LinearLayout.LayoutParams
        if (accountsView.childCount > 0) {
            params.marginStart = gap
        }
        accountsView.addView(tile, params)
        return tile
    }

    private fun bindAccount(tile: View, account: Account) {
        val frame = tile.findViewById<ModernRingFrame>(R.id.modern_account_avatar_frame)
        val avatar = tile.findViewById<ImageView>(R.id.modern_account_avatar)
        val name = tile.findViewById<TextView>(R.id.modern_account_name)
        val handle = tile.findViewById<TextView>(R.id.modern_account_handle)
        val settings = tile.findViewById<View>(R.id.modern_account_settings)

        name.text = account.name ?: account.email
        // The frame takes the focus: it is what a screen reader announces
        frame.contentDescription = name.text
        handle.text = if (account.name != null) account.email else null
        handle.visibility = if (handle.text.isNotEmpty()) View.VISIBLE else View.GONE
        loadAvatar(avatar, account.avatarImageUrl, false)

        frame.setOnClickListener { listener?.onAccountSelected(account) }
        settings.setOnClickListener { listener?.onAccountSettings() }

        val focusListener = OnFocusChangeListener { _, _ -> updateTile(tile) }
        frame.setExtraFocusListener(focusListener)
        settings.setOnFocusChangeListener(focusListener)
        updateTile(tile)
    }

    private fun loadAvatar(avatar: ImageView, url: String?, keepShown: Boolean) {
        val shown = if (keepShown) ViewUtil.copyOfImage(avatar) else null
        val version = ImageRefresh.getVersion(context, url)
        var request: RequestBuilder<Drawable> = Glide.with(context)
            .load(url)
            .signature(ImageRefresh.getSignature(version))
            .transform(CircleCrop())
        request = if (shown != null) {
            request.placeholder(shown)
        } else {
            request.placeholder(R.drawable.modern_ic_account_circle)
        }
        request.error(R.drawable.modern_ic_account_circle)
            .listener(object : RequestListener<Drawable> {
                override fun onLoadFailed(
                    e: GlideException?,
                    model: Any?,
                    target: Target<Drawable>,
                    isFirstResource: Boolean,
                ): Boolean {
                    if (url != null && isCurrentTile(avatar)) {
                        failedAvatars[avatar] = url
                        if (isAttachedToWindow) {
                            NetworkReturn.addListener(context, networkListener)
                        }
                    }
                    return false
                }

                override fun onResourceReady(
                    resource: Drawable,
                    model: Any,
                    target: Target<Drawable>,
                    dataSource: DataSource,
                    isFirstResource: Boolean,
                ): Boolean {
                    if (failedAvatars.remove(avatar) != null && failedAvatars.isEmpty()) {
                        NetworkReturn.removeListener(networkListener)
                    }

                    ImageRefresh.onShown(context, model, version, dataSource) {
                        if (isAttachedToWindow && isCurrentTile(avatar)) {
                            loadAvatar(avatar, url, true)
                        }
                    }
                    return false
                }
            })
            .into(avatar)
    }

    private fun isCurrentTile(avatar: ImageView): Boolean {
        val frame = avatar.parent
        val tile = frame?.parent
        return tile != null && tile.parent === accountsView
    }

    private fun onNetworkReturned() {
        for ((avatar, url) in failedAvatars.toList()) {
            loadAvatar(avatar, url, false)
        }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()

        if (failedAvatars.isNotEmpty()) {
            NetworkReturn.addListener(context, networkListener)
        }
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        NetworkReturn.removeListener(networkListener)
    }

    private fun bindAdd(tile: View) {
        val frame = tile.findViewById<ModernRingFrame>(R.id.modern_account_avatar_frame)
        tile.findViewById<View>(R.id.modern_account_add).visibility = View.VISIBLE
        tile.findViewById<TextView>(R.id.modern_account_name).setText(CommonR.string.modern_add_account)
        frame.contentDescription = tile.context.getString(CommonR.string.modern_add_account)
        tile.findViewById<View>(R.id.modern_account_handle).visibility = View.GONE
        tile.findViewById<View>(R.id.modern_account_settings).visibility = View.GONE
        frame.setOnClickListener { listener?.onAddAccount() }
        frame.setExtraFocusListener { _, _ -> updateTile(tile) }
        updateTile(tile)
    }

    private fun updateTile(tile: View) {
        val frame = tile.findViewById<View>(R.id.modern_account_avatar_frame)
        val settings = tile.findViewById<View>(R.id.modern_account_settings)
        val active = frame.hasFocus() || settings.hasFocus()

        tile.findViewById<TextView>(R.id.modern_account_name).setTextColor(
            if (active) ModernColorScheme.textPrimary(context) else ModernColorScheme.textSecondary(context),
        )

        if (settings.visibility != View.GONE) {
            settings.visibility = if (active) View.VISIBLE else View.INVISIBLE
        }

        accountsView.invalidate()
        invalidate()
    }

    override fun dispatchDraw(canvas: Canvas) {
        super.dispatchDraw(canvas)

        canvas.save()
        canvas.clipRect(
            scroll.left.toFloat(),
            scroll.top - ringExtent,
            scroll.right.toFloat(),
            scroll.bottom + ringExtent,
        )

        for (i in 0 until accountsView.childCount) {
            val tile = accountsView.getChildAt(i) as ViewGroup
            val frame = tile.findViewById<ModernRingFrame>(R.id.modern_account_avatar_frame)
            canvas.save()
            canvas.translate(
                (scroll.left - scroll.scrollX + accountsView.left + tile.left).toFloat(),
                (scroll.top + accountsView.top + tile.top).toFloat(),
            )
            frame.drawRing(canvas)
            canvas.restore()
        }

        canvas.restore()
    }

    companion object {
        @JvmStatic
        fun inflate(parent: ViewGroup): ModernAccountPickerView {
            return LayoutInflater.from(parent.context)
                .inflate(R.layout.modern_account_picker, parent, false) as ModernAccountPickerView
        }
    }
}
