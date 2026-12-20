package com.liskovsoft.smartyoutubetv2.tv.ui.modern.widgets

import android.animation.ValueAnimator
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.drawable.Drawable
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.KeyEvent
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.ViewTreeObserver
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.annotation.Nullable
import androidx.core.widget.ImageViewCompat
import com.bumptech.glide.Glide
import com.bumptech.glide.RequestBuilder
import com.bumptech.glide.load.DataSource
import com.bumptech.glide.load.engine.GlideException
import com.bumptech.glide.load.resource.bitmap.CircleCrop
import com.bumptech.glide.request.RequestListener
import com.bumptech.glide.request.target.Target
import com.liskovsoft.smartyoutubetv2.common.app.models.data.BrowseSection
import com.liskovsoft.smartyoutubetv2.common.utils.ImageRefresh
import com.liskovsoft.smartyoutubetv2.common.utils.NetworkReturn
import com.liskovsoft.smartyoutubetv2.tv.R
import com.liskovsoft.smartyoutubetv2.tv.ui.modern.browse.RailModel
import com.liskovsoft.smartyoutubetv2.tv.ui.modern.common.ModernColorScheme
import com.liskovsoft.smartyoutubetv2.tv.ui.modern.common.ModernIcons
import com.liskovsoft.smartyoutubetv2.tv.ui.modern.common.ModernRtl
import com.liskovsoft.smartyoutubetv2.tv.ui.modern.common.ModernText
import com.liskovsoft.smartyoutubetv2.tv.ui.modern.common.ModernTheme
import com.liskovsoft.smartyoutubetv2.tv.util.ViewUtil
import java.util.ArrayList
import java.util.List

/**
 * Navigation rail at the start of the screen (the right in a right-to-left language). Collapsed it shows icons only, focused
 * it expands and shows labels.<br></br>
 * The rail has a fixed size: expanding only animates alpha and translations (no relayout per frame).<br></br>
 * While collapsed it can't take focus by itself, the host enters it with [focusSelected].
 */
class ModernNavRail(context: Context) : FrameLayout(context) {
    private val handler = Handler(Looper.getMainLooper())
    private val items = ArrayList<View>()
    private val backgroundView: View
    /**
     * Of a gradient color scheme, null for the others
     */
    private val edge: View?
    private val list: LinearLayout
    private val scroll: ScrollView
    private val accountItem: View
    private val listShiftCollapsed: Int
    private val collapsedWidth: Int
    private val primaryColor: Int
    private val inactiveColor: Int
    private val onLightColor: Int
    private var listener: Listener? = null
    private var model: RailModel? = null
    private var selectedId = -1
    private var expanded = false
    private var avatarUrl: String? = null
    // The avatar is shown (untinted), not the account icon in its place
    private var isAvatarShown = false
    private var isAvatarFailed = false
    private var expandFraction = 0f
    private var animator: ValueAnimator? = null
    private var pendingFocus: Runnable? = null
    private val focusListener = ViewTreeObserver.OnGlobalFocusChangeListener { _, newFocus -> onFocusMoved(newFocus) }
    private val networkListener = NetworkReturn.Listener { onNetworkReturned() }

    interface Listener {
        fun onSectionFocused(sectionId: Int)
        fun onSectionClicked(sectionId: Int)
        fun onSectionLongPressed(sectionId: Int)
        fun onAccountClicked()
        fun onAccountLongClicked()
        fun onExpandChanged(fraction: Float)
    }

    private class Entry(val type: Int, val id: Int)

    init {
        val res = resources
        listShiftCollapsed = res.getDimensionPixelSize(R.dimen.modern_rail_first_item_y_collapsed) -
                res.getDimensionPixelSize(R.dimen.modern_rail_first_item_y_expanded)
        primaryColor = ModernColorScheme.textPrimary(context)
        inactiveColor = ModernColorScheme.iconInactive(context)
        onLightColor = ModernColorScheme.onFocusedPill(context)
        val itemX = res.getDimensionPixelSize(R.dimen.modern_rail_item_x)
        val itemHeight = res.getDimensionPixelSize(R.dimen.modern_rail_item_height)
        // The strip of the icons, from the edge of the screen
        collapsedWidth = itemX + res.getDimensionPixelSize(R.dimen.modern_rail_item_width_collapsed)

        // Collapsed the rail is transparent so tiles next to it are never covered
        backgroundView = View(context)
        // A gradient scheme: a layer of it as Discord's server rail, lighter than the screen, the gradient staying still and one
        // across both, with Discord's subtle edge where the rows begin. The others: their brand color.
        val isLayer = ModernColorScheme.setLayerBackground(backgroundView, ModernColorScheme.Layer.HIGHER)

        if (!isLayer) {
            backgroundView.setBackgroundColor(ModernColorScheme.brand(context))
        }

        // Only its alpha changes as the rail expands: no offscreen layer needed
        backgroundView.alpha = 0f
        addView(backgroundView, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))

        if (isLayer) {
            edge = View(context)
            edge.setBackgroundColor(ModernColorScheme.borderSubtle(context))
            edge.alpha = 0f
            addView(edge, LayoutParams(res.getDimensionPixelSize(R.dimen.modern_layer_edge), LayoutParams.MATCH_PARENT, Gravity.END))
        } else {
            edge = null
        }

        accountItem = createItem(Entry(TYPE_ACCOUNT, -1))

        // The avatar twice the size of the icons, on the same center (its name stays with the other labels)
        val iconSize = res.getDimensionPixelSize(R.dimen.modern_rail_icon_size)
        val avatarSize = res.getDimensionPixelSize(R.dimen.modern_rail_account_avatar_size)
        val avatar = accountItem.findViewById<View>(R.id.modern_rail_icon)
        val avatarParams = avatar.layoutParams as FrameLayout.LayoutParams
        avatarParams.width = avatarSize
        avatarParams.height = avatarSize
        avatarParams.marginStart = res.getDimensionPixelSize(R.dimen.modern_rail_icon_start) - (avatarSize - iconSize) / 2
        avatar.layoutParams = avatarParams

        val accountParams = LayoutParams(LayoutParams.MATCH_PARENT, itemHeight)
        accountParams.leftMargin = itemX
        accountParams.rightMargin = itemX
        accountParams.topMargin = res.getDimensionPixelSize(R.dimen.modern_rail_account_y)
        addView(accountItem, accountParams)

        scroll = ScrollView(context)
        scroll.isVerticalScrollBarEnabled = false
        scroll.isVerticalFadingEdgeEnabled = true
        scroll.setFadingEdgeLength(itemHeight)
        list = LinearLayout(context)
        list.orientation = LinearLayout.VERTICAL
        list.setPadding(itemX, 0, itemX, 0)
        scroll.addView(list, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        val scrollParams = LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT)
        scrollParams.topMargin = res.getDimensionPixelSize(R.dimen.modern_rail_first_item_y_expanded)
        // One list, as the classic sidebar: Settings in its place, no separator, no Search (the top bar searches)
        scrollParams.bottomMargin = res.getDimensionPixelSize(R.dimen.modern_rail_settings_bottom)
        addView(scroll, scrollParams)

        layoutParams = ViewGroup.LayoutParams(res.getDimensionPixelSize(R.dimen.modern_rail_width_expanded), ViewGroup.LayoutParams.MATCH_PARENT)
        descendantFocusability = FOCUS_BLOCK_DESCENDANTS
        applyExpand()
    }

    fun setListener(listener: Listener?) {
        this.listener = listener
    }

    val expandShift: Int
        get() = resources.getDimensionPixelSize(R.dimen.modern_rail_content_shift_expanded)

    /**
     * Rebuild items after sections changed.
     */
    fun setModel(model: RailModel) {
        this.model = model
        val focused = findFocus()
        val focusedEntry = if (focused != null) findEntry(focused) else null

        list.removeAllViews()
        items.clear()
        items.add(accountItem)

        for (i in 0 until model.size()) {
            addListItem(createItem(Entry(TYPE_SECTION, model.get(i).id)))
        }

        applyExpand()
        applyState()

        if (focusedEntry != null) {
            val restored = findItem(focusedEntry.type, focusedEntry.id)
            restored?.requestFocus()
        }
    }

    fun setSelectedSection(sectionId: Int) {
        selectedId = sectionId
        applyState()
    }

    /**
     * The account item can be hidden (top buttons setting).
     */
    fun setAccountVisible(visible: Boolean) {
        accountItem.visibility = if (visible) View.VISIBLE else View.GONE
    }

    private fun firstVisibleIndex(): Int {
        for (i in items.indices) {
            if (items[i].visibility == View.VISIBLE) {
                return i
            }
        }
        return 0
    }

    fun setAccount(name: String?, avatarUrl: String?) {
        val label = accountItem.findViewById<TextView>(R.id.modern_rail_label)
        label.text = name
        this.avatarUrl = avatarUrl

        if (avatarUrl == null) {
            setAvatarFailed(false)
        }

        loadAvatar(false)
    }

    /**
     * The account icon in the avatar's place while it loads, and if it fails: loaded again when the network comes back
     *
     * @param keepShown the avatar shown stays till the new one is in (it changed at its url, see ImageRefresh)
     */
    private fun loadAvatar(keepShown: Boolean) {
        val icon = accountItem.findViewById<ImageView>(R.id.modern_rail_icon)
        val url = avatarUrl
        val shown = if (keepShown && isAvatarShown) ViewUtil.copyOfImage(icon) else null
        // The avatar kept: untinted still
        isAvatarShown = shown != null

        if (url == null) {
            Glide.with(context).clear(icon)
            icon.setImageResource(R.drawable.modern_ic_account_circle)
        } else {
            val version = ImageRefresh.getVersion(context, url)
            var request: RequestBuilder<Drawable> = Glide.with(context)
                .load(url)
                .signature(ImageRefresh.getSignature(version))
                .transform(CircleCrop())
            request = if (shown != null) request.placeholder(shown) else request.placeholder(R.drawable.modern_ic_account_circle)
            request.error(R.drawable.modern_ic_account_circle)
                .listener(object : RequestListener<Drawable> {
                    override fun onLoadFailed(
                        @Nullable e: GlideException?,
                        model: Any?,
                        target: Target<Drawable>,
                        isFirstResource: Boolean
                    ): Boolean {
                        if (url == avatarUrl) {
                            // The account icon in its place: tinted
                            isAvatarShown = false
                            setAvatarFailed(true)
                            applyState()
                        }

                        return false
                    }

                    override fun onResourceReady(
                        resource: Drawable,
                        model: Any?,
                        target: Target<Drawable>,
                        dataSource: DataSource,
                        isFirstResource: Boolean
                    ): Boolean {
                        if (url == avatarUrl) {
                            setAvatarFailed(false)
                            // Untinted before the avatar is set, in the same frame
                            isAvatarShown = true
                            applyState()
                            ImageRefresh.onShown(context, model, version, dataSource) {
                                if (isAttachedToWindow && url == avatarUrl) {
                                    loadAvatar(true)
                                }
                            }
                        }

                        return false
                    }
                })
                .into(icon)
        }

        applyState()
    }

    /**
     * Failed: waits for the network to come back while the rail is shown. Kept through the retries, till one loads, so a return
     * during one isn't missed.
     */
    private fun setAvatarFailed(failed: Boolean) {
        isAvatarFailed = failed

        if (failed && isAttachedToWindow) {
            NetworkReturn.addListener(context, networkListener)
        } else if (!failed) {
            NetworkReturn.removeListener(networkListener)
        }
    }

    private fun onNetworkReturned() {
        if (isAvatarFailed) {
            loadAvatar(false)
        }
    }

    /**
     * Enter the rail from the content: focus the selected section.
     */
    fun focusSelected(): Boolean {
        descendantFocusability = FOCUS_AFTER_DESCENDANTS
        var item = findItem(TYPE_SECTION, selectedId)

        if (item == null) {
            item = firstSection()
        }

        val focused = item != null && item.requestFocus()

        if (!focused) {
            descendantFocusability = FOCUS_BLOCK_DESCENDANTS
        }

        return focused
    }

    val isExpanded: Boolean
        get() = expanded

    /**
     * Collapsed, the rail keeps its expanded size (see [applyExpand]): past the icons it lies over the content,
     * transparent. A mouse (or a touch screen) there reaches the content, not the hidden labels and list of the rail.<br></br>
     * Decided on the down event: the rest of a gesture goes where its down went.
     */
    override fun dispatchTouchEvent(event: MotionEvent): Boolean {
        if (event.actionMasked == MotionEvent.ACTION_DOWN && isOverContent(event)) {
            return false
        }

        return super.dispatchTouchEvent(event)
    }

    /**
     * The mouse wheel past the icons scrolls the content, not the hidden list of the rail.
     */
    override fun dispatchGenericMotionEvent(event: MotionEvent): Boolean {
        if (event.actionMasked == MotionEvent.ACTION_SCROLL && isOverContent(event)) {
            return false
        }

        return super.dispatchGenericMotionEvent(event)
    }

    private fun isOverContent(event: MotionEvent): Boolean {
        if (expanded) {
            return false
        }

        val fromStart = if (ModernRtl.isRtl(this)) width - event.x else event.x

        return fromStart >= collapsedWidth
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        viewTreeObserver.addOnGlobalFocusChangeListener(focusListener)

        if (isAvatarFailed) {
            NetworkReturn.addListener(context, networkListener)
        }
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        viewTreeObserver.removeOnGlobalFocusChangeListener(focusListener)
        NetworkReturn.removeListener(networkListener)
        handler.removeCallbacksAndMessages(null)
        animator?.cancel()
    }

    private fun addListItem(item: View) {
        list.addView(item, LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, resources.getDimensionPixelSize(R.dimen.modern_rail_item_height)))
        items.add(item)
    }

    private fun createItem(entry: Entry): View {
        val item = LayoutInflater.from(context).inflate(R.layout.modern_rail_item, this, false)
        item.tag = entry
        val label = item.findViewById<TextView>(R.id.modern_rail_label)

        when (entry.type) {
            TYPE_ACCOUNT -> {
                (item.findViewById<ImageView>(R.id.modern_rail_icon)).setImageResource(R.drawable.modern_ic_account_circle)
                item.setOnClickListener {
                    // Now, not after the focus delay: the account picker takes the focus, which would cancel it
                    showTopSection()
                    listener!!.onAccountClicked()
                }
                item.setOnLongClickListener {
                    listener!!.onAccountLongClicked()
                    true
                }
            }
            else -> {
                val section = model!!.get(model!!.indexOf(entry.id))
                label.text = ModernText.sentenceCase(section.getTitle())
                item.setOnClickListener { listener!!.onSectionClicked(entry.id) }
                item.setOnLongClickListener {
                    listener!!.onSectionLongPressed(entry.id)
                    true
                }
            }
        }

        item.setOnKeyListener { v, keyCode, event ->
            if (event.action != KeyEvent.ACTION_DOWN) {
                return@setOnKeyListener false
            }

            // Leave the rail only toward the content. The start key (the screen edge), above the first and below the last
            // item are dead ends.
            val index = items.indexOf(v)
            keyCode == ModernRtl.startKey(v) ||
                    (keyCode == KeyEvent.KEYCODE_DPAD_UP && index == firstVisibleIndex()) ||
                    (keyCode == KeyEvent.KEYCODE_DPAD_DOWN && index == items.size - 1)
        }

        return item
    }

    private fun onFocusMoved(newFocus: View?) {
        val inside = newFocus != null && isDescendant(newFocus)

        if (inside != expanded) {
            expanded = inside
            if (!inside) {
                descendantFocusability = FOCUS_BLOCK_DESCENDANTS
            }
            animateExpand(if (inside) 1f else 0f)
        }

        // Visual state follows the focus immediately, content loading is debounced
        applyState()

        if (!inside || newFocus == null) {
            handler.removeCallbacks(pendingFocus ?: return)
            return
        }

        val entry = findEntry(newFocus)

        handler.removeCallbacks(pendingFocus ?: return)

        if (entry == null) {
            return
        }

        if (entry.type == TYPE_ACCOUNT) {
            // The account entry shows the top section, not the one shown before
            pendingFocus = Runnable { showTopSection() }
        } else if (entry.id != selectedId) {
            pendingFocus = Runnable {
                selectedId = entry.id
                listener!!.onSectionFocused(entry.id)
            }
        } else {
            return
        }

        handler.postDelayed(pendingFocus!!, SECTION_FOCUS_DELAY_MS.toLong())
    }

    /**
     * The section the account entry shows: the top one
     */
    private fun showTopSection() {
        pendingFocus?.let { handler.removeCallbacks(it) }

        val model = model ?: return

        if (model.size() == 0) {
            return
        }

        val sectionId = model.get(0).id

        if (sectionId != selectedId) {
            selectedId = sectionId
            listener!!.onSectionFocused(sectionId)
        }
    }

    private fun animateExpand(target: Float) {
        animator?.cancel()

        animator = ValueAnimator.ofFloat(expandFraction, target).apply {
            duration = ModernTheme.ANIM_FAST_MS.toLong()
            interpolator = ModernTheme.fastInterpolator()
            addUpdateListener { animation ->
                expandFraction = animation.animatedValue as Float
                applyExpand()
            }
            start()
        }
    }

    /**
     * Only alpha and translations: cheap enough for every frame on low end devices.
     */
    private fun applyExpand() {
        val collapse = 1 - expandFraction
        backgroundView.alpha = expandFraction
        edge?.alpha = expandFraction
        scroll.translationY = (listShiftCollapsed * collapse).toFloat()

        for (item in items) {
            item.findViewById<View>(R.id.modern_rail_label).alpha = expandFraction
        }

        listener?.onExpandChanged(expandFraction)
    }

    private fun applyState() {
        val focusedView = findFocus()
        val focusedEntry = if (focusedView != null) findEntry(focusedView) else null

        for (item in items) {
            val entry = item.tag as Entry
            val focused = focusedEntry == entry
            val pill = focused && expanded
            // Expanded: the focused section shows the filled icon right away
            val filled = entry.type == TYPE_SECTION && (if (expanded && focusedEntry != null) focused else entry.id == selectedId)

            item.setBackgroundResource(if (pill) R.drawable.modern_rail_pill else 0)

            val color = if (pill) onLightColor else if (expanded || filled) primaryColor else inactiveColor
            val icon = item.findViewById<ImageView>(R.id.modern_rail_icon)
            val label = item.findViewById<TextView>(R.id.modern_rail_label)
            label.setTextColor(if (pill) onLightColor else primaryColor)

            if (entry.type == TYPE_SECTION) {
                icon.setImageResource(ModernIcons.forSection(entry.id, filled))
            }

            val isAvatar = entry.type == TYPE_ACCOUNT && isAvatarShown
            ImageViewCompat.setImageTintList(icon, if (isAvatar) null else ColorStateList.valueOf(color))
        }
    }

    private fun isDescendant(view: View): Boolean {
        var current: View? = view

        while (current != null) {
            if (current == this) {
                return true
            }
            current = current.parent as? View
        }

        return false
    }

    private fun findEntry(view: View): Entry? {
        var current: View? = view

        while (current != null && current != this) {
            val tag = current.tag
            if (tag is Entry) {
                return tag
            }
            current = current.parent as? View
        }

        return null
    }

    @Nullable
    private fun firstSection(): View? {
        for (item in items) {
            if ((item.tag as Entry).type == TYPE_SECTION) {
                return item
            }
        }

        return null
    }

    private fun findItem(type: Int, id: Int): View? {
        for (item in items) {
            val entry = item.tag as Entry
            if (entry.type == type && (type != TYPE_SECTION || entry.id == id)) {
                return item
            }
        }

        return null
    }

    private companion object {
        private const val SECTION_FOCUS_DELAY_MS = 300
        private const val TYPE_ACCOUNT = 0
        private const val TYPE_SECTION = 2
    }
}
