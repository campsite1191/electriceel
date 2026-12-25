package com.campsite1191.cove.ui.channel

import android.content.Context
import android.os.Bundle
import android.text.Layout
import android.text.TextUtils
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.ViewTreeObserver
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import androidx.annotation.NonNull
import androidx.annotation.Nullable
import coil3.dispose
import coil3.load
import coil3.request.ErrorResult
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.transformations
import coil3.transform.CircleCropTransformation
import com.campsite1191.cove.R
import com.campsite1191.cove.config.prefs.MainUIData
import com.campsite1191.cove.manager.CrashRestorer
import com.campsite1191.cove.model.Video
import com.campsite1191.cove.model.VideoGroup
import com.campsite1191.cove.presenter.ChannelPresenter
import com.campsite1191.cove.presenter.dialogs.menu.VideoMenuPresenter
import com.campsite1191.cove.ui.browse.RowsView
import com.campsite1191.cove.ui.components.ColorScheme
import com.campsite1191.cove.ui.components.Spinner
import com.campsite1191.cove.ui.common.ScreenController
import com.campsite1191.cove.ui.components.SearchBoxViews
import androidx.appcompat.widget.AppCompatImageView
import androidx.core.content.ContextCompat
import androidx.core.widget.ImageViewCompat
import android.content.res.ColorStateList
import android.util.TypedValue
import android.widget.ImageView.ScaleType
import com.campsite1191.cove.ui.components.Theme
import com.campsite1191.cove.ui.search.VoiceMic
import com.campsite1191.cove.ui.search.VoiceSearch
import com.campsite1191.cove.util.SimpleEditDialog
import com.campsite1191.cove.util.helpers.Helpers
import com.campsite1191.cove.view.ChannelView
import kotlin.math.ceil
import kotlin.math.max
import kotlin.properties.Delegates


/**
 * Channel page: the channel's art in the background (none when it has none), the mic and the search box of the main screen
 * searching inside the channel, header with actions, shelves below. The page shows once its rows, its art, its avatar and the images
 * of its first cards are in, all at once: nothing pops in after it.
 */
class ChannelController(context: Context) :
    ScreenController(context),
    ChannelView {
    private var mainUIDataBacking: MainUIData? = null
    var mainUIData: MainUIData
        get() = requireNotNull(mainUIDataBacking)
        set(value) { mainUIDataBacking = value }
    private var actionsBacking: LinearLayout? = null
    private var actions: LinearLayout
        get() = requireNotNull(actionsBacking)
        set(value) { actionsBacking = value }

    private var presenterBacking: ChannelPresenter? = null
    var presenter: ChannelPresenter
        get() = requireNotNull(presenterBacking)
        set(value) { presenterBacking = value }

    private var videoMenuPresenterBacking: VideoMenuPresenter? = null
    var videoMenuPresenter: VideoMenuPresenter
        get() = requireNotNull(videoMenuPresenterBacking)
        set(value) { videoMenuPresenterBacking = value }
    private var crashRestorer: CrashRestorer by Delegates.notNull()
    private var pageBacking: View? = null
    private var page: View
        get() = requireNotNull(pageBacking)
        set(value) { pageBacking = value }
    private var header: View by Delegates.notNull()
    private var art: ImageView by Delegates.notNull()
    private var scrim: View by Delegates.notNull()
    private var avatar: ImageView by Delegates.notNull()
    private var name: TextView by Delegates.notNull()
    private var info: TextView by Delegates.notNull()
    private var rowsBacking: RowsView? = null
    private var rows: RowsView
        get() = requireNotNull(rowsBacking)
        set(value) { rowsBacking = value }
    private var progress: View? = null
    private var searchGroup: View by Delegates.notNull()
    private var mic: View by Delegates.notNull()
    private var voiceMic: VoiceMic by Delegates.notNull()
    private var searchBox: TextView by Delegates.notNull()
    private var voiceBacking: VoiceSearch? = null
    private var voice: VoiceSearch
        get() = requireNotNull(voiceBacking)
        set(value) { voiceBacking = value }
    private var subscribe: View by Delegates.notNull()
    private var subscribeTextBacking: TextView? = null
    private var subscribeText: TextView
        get() = requireNotNull(subscribeTextBacking)
        set(value) { subscribeTextBacking = value }
    private var firstVideo: Video? = null
    private var artUrl: String? = null
    private var avatarUrl: String? = null

    // What the page waits for, so it shows complete at once (see showPageIfLoaded): its rows, its art, its avatar, the images of its
    // first cards
    private var isLoading = false
    private var isArtLoading = false
    private var isAvatarLoading = false
    private var isCardsLoading = false
    private var isPageShown = true

    // The art is in: it shows with the page (see showPage)
    private var hasArt = false

    // The page the waits are for, not one of a channel opened before (see clear)
    private var pageId = 0
    private var cardsWait: ViewTreeObserver.OnPreDrawListener? = null
    private var isFragmentCreated = false
    private val focusListener = ViewTreeObserver.OnGlobalFocusChangeListener { _, newFocus -> onFocusMoved(newFocus) }

    override fun onCreate(@Nullable savedInstanceState: Bundle?) {
        crashRestorer = CrashRestorer(context, savedInstanceState)
        isFragmentCreated = true
        presenter.view = this
    }

    override fun onCreateView(savedInstanceState: Bundle?): View {
        val res = resources
        val root = FrameLayout(context).apply { clipChildren = false }

        art = ImageView(context).apply {
            id = R.id.channel_art
            scaleType = ScaleType.CENTER_CROP
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
            visibility = View.INVISIBLE
            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
        }
        root.addView(art)

        scrim = View(context).apply {
            id = R.id.channel_scrim
            setBackgroundColor(ColorScheme.shelfBackground(context))
            visibility = View.INVISIBLE
            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
        }
        root.addView(scrim)

        val page = FrameLayout(context).apply {
            id = R.id.channel_page
            clipChildren = false
            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
        }
        this.page = page

        val header = LinearLayout(context).apply {
            id = R.id.channel_header
            orientation = LinearLayout.VERTICAL
            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT).apply {
                marginStart = res.getDimensionPixelSize(R.dimen.channel_left)
                topMargin = res.getDimensionPixelSize(R.dimen.channel_header_top)
            }
        }
        this.header = header

        val headerRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        avatar = ImageView(context).apply {
            id = R.id.channel_avatar
            val size = res.getDimensionPixelSize(R.dimen.channel_avatar)
            layoutParams = LinearLayout.LayoutParams(size, size).apply { marginEnd = res.getDimensionPixelSize(R.dimen.channel_pill_icon_gap) }
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        }
        headerRow.addView(avatar)
        val titles = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
        name = TextView(context).apply {
            id = R.id.channel_name
            includeFontPadding = false
            isSingleLine = true
            setTextColor(ColorScheme.textPrimary(context))
            setTextSize(TypedValue.COMPLEX_UNIT_PX, res.getDimension(R.dimen.channel_name_size))
            setTypeface(typeface, android.graphics.Typeface.BOLD)
        }
        info = TextView(context).apply {
            id = R.id.channel_info
            includeFontPadding = false
            isSingleLine = true
            setTextColor(ColorScheme.textPrimary(context))
            setTextSize(TypedValue.COMPLEX_UNIT_PX, res.getDimension(R.dimen.tile_meta_size))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                topMargin = res.getDimensionPixelSize(R.dimen.tile_meta_line_gap)
            }
        }
        titles.addView(name)
        titles.addView(info)
        headerRow.addView(titles)
        header.addView(headerRow)

        val actions = LinearLayout(context).apply {
            id = R.id.channel_actions
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                topMargin = res.getDimensionPixelSize(R.dimen.channel_actions_top)
            }
        }
        this.actions = actions
        header.addView(actions)
        page.addView(header)
        addAction(actions, R.drawable.ic_play_arrow_filled, com.campsite1191.cove.R.string.play_video).setOnClickListener {
            firstVideo?.let { presenter.onVideoItemClicked(it) }
        }
        subscribe = addAction(actions, R.drawable.ic_notifications, com.campsite1191.cove.R.string.action_subscribe)
        subscribeText = subscribe.findViewById(R.id.pill_text)
        reserveSubscribeWidth()
        subscribe.setOnClickListener {
            presenter.toggleSubscribe()
            updateSubscribeButton()
        }
        subscribe.setOnFocusChangeListener { _, _ -> updateSubscribeButton() }
        subscribe.setOnLongClickListener {
            presenter.channelProp?.let { videoMenuPresenter.also { menu -> menu.context = context }.showMenu(it) }
            true
        }

        val rowsContainer = FrameLayout(context).apply {
            id = R.id.channel_rows
            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, res.getDimensionPixelSize(R.dimen.channel_rows_height)).apply {
                topMargin = res.getDimensionPixelSize(R.dimen.channel_rows_top)
            }
        }
        rows = RowsView(requireContext(), presenter)
        rows.updateContentLeft(res.getDimensionPixelSize(R.dimen.channel_left))
        rows.updateEnlargeFocusedShelf(false)
        rowsContainer.addView(rows)
        page.addView(rowsContainer)
        root.addView(page)

        val searchGroup = LinearLayout(context).apply {
            id = R.id.channel_search_group
            orientation = LinearLayout.HORIZONTAL
            clipChildren = false
            visibility = if (mainUIData.isChannelSearchBarEnabled) View.VISIBLE else View.INVISIBLE
            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.WRAP_CONTENT, res.getDimensionPixelSize(R.dimen.search_box_height)).apply {
                marginStart = res.getDimensionPixelSize(R.dimen.content_left)
                topMargin = res.getDimensionPixelSize(R.dimen.topbar_top)
            }
            addView(SearchBoxViews.createMic(context))
            addView(SearchBoxViews.createSearchField(context))
        }
        this.searchGroup = searchGroup
        root.addView(searchGroup)

        searchBox = searchGroup.findViewById(R.id.top_bar_search)
        searchBox.setOnClickListener { showSearchKeyboard() }
        mic = searchGroup.findViewById(R.id.top_bar_mic)
        voiceMic = VoiceMic(mic as ImageView)
        mic.setOnClickListener { voice.start() }
        voice = VoiceSearch(
            requireContext(),
            object : VoiceSearch.Callback {
                override fun onListening(listening: Boolean) {
                    voiceMic.updateListening(listening)
                    searchBox.setText(if (listening) com.campsite1191.cove.R.string.search_speak_now else com.campsite1191.cove.R.string.settings_search)
                }

                override fun onPartialResult(text: String) {
                    searchBox.text = text
                }

                override fun onResult(text: String) {
                    if (!TextUtils.isEmpty(text)) {
                        presenter.onSearchSubmit(text)
                    }
                }

                override fun onUnavailable() {
                    showSearchKeyboard()
                }
            }
        )

        if (mainUIData.isChannelSearchBarEnabled) {
            addAction(actions, R.drawable.ic_swap_vert, com.campsite1191.cove.R.string.search_sorting).setOnClickListener { presenter.onSearchSettingsClicked() }
        }

        val spinner = ProgressBar(context, null, android.R.attr.progressBarStyleLarge).apply {
            id = R.id.channel_progress
            visibility = View.GONE
            layoutParams = FrameLayout.LayoutParams(res.getDimensionPixelSize(R.dimen.spinner_size), res.getDimensionPixelSize(R.dimen.spinner_size), Gravity.CENTER)
        }
        progress = spinner
        Spinner.apply(spinner)
        root.addView(spinner)
        rootView = root
        return root
    }

    override fun onViewCreated(@NonNull view: View, @Nullable savedInstanceState: Bundle?) {
        view.viewTreeObserver.addOnGlobalFocusChangeListener(focusListener)
        presenter.onViewInitialized()
        crashRestorer.restoreHeader { idx, _ -> updatePosition(idx) }
        crashRestorer.restorePlayback()
        updateHeader()
        updateSubscribeButton()
    }

    override fun onPause() {
        if ((voiceBacking != null)) voice.stop()
    }

    override fun onSaveInstanceState(@NonNull outState: Bundle) {
        crashRestorer.persistHeaderIndex(outState, rows.positionValue)
    }

    override fun onResume() {
        if (!isFragmentCreated) {
            presenter.onViewResumed()
        }
        isFragmentCreated = false
        // Back from the channel's menu, which subscribes too
        updateSubscribeButton()
    }

    override fun onDestroyView() {
        view?.viewTreeObserver?.removeOnGlobalFocusChangeListener(focusListener)
    }

    override fun onDestroy() {
        // The activity of another skin may have taken its place already (see Skins)
        if (!presenter.isReplacedView(this)) {
            presenter.onViewDestroyed()
        }
    }

    fun onFinish() {
        presenter.onFinish()
    }

    // ChannelView

    override fun update(videoGroup: VideoGroup) {
        rows.update(videoGroup)

        if (firstVideo == null && !videoGroup.isEmpty) {
            firstVideo = videoGroup.get(0)
        }

        // The art comes on the rows of the channel's page, not on their next pages or the rows of its search and sorting
        if (artUrl == null && videoGroup.mediaGroup != null) {
            artUrl = requireNotNull(videoGroup.mediaGroup).channelBannerUrl

            if (artUrl != null) {
                loadArt(requireNotNull(artUrl))
            }
        }

        updateHeader()
        // Subscribed as the page has it, once it's loaded (see ChannelPresenter.isSubscribed)
        updateSubscribeButton()
    }

    override fun updatePosition(index: Int) {
        rows.updatePosition(index)
    }

    override fun showProgressBar(show: Boolean) {
        isLoading = show

        // The rows are in (or failed): their first cards are bound in the next layout, the page waits for their images
        if (!show && isCardsLoading) {
            waitForCards()
        }

        showPageIfLoaded()
    }

    override fun clear() {
        firstVideo = null
        pageId++
        artUrl = null
        avatarUrl = null
        hasArt = false
        isArtLoading = false
        isAvatarLoading = false
        isCardsLoading = true
        cardsWait = null
        rows.clear()
        // Nor the images of the channel before, if they're still loading
        art.dispose()
        art.setImageDrawable(null)
        avatar.dispose()
        avatar.setImageDrawable(null)
        showArt(false)
        // Till all of it is in (see showPageIfLoaded)
        showPage(false)
        updateSubscribeButton()
    }

    // Internal

    /**
     * The page shows once all of it is in, at once: nothing pops in after it. No time limit: an image
     * that failed for good (Coil's timeouts) is left out.
     */
    private fun showPageIfLoaded() {
        if (!isLoading && !isArtLoading && !isAvatarLoading && !isCardsLoading) {
            showPage(true)
        } else {
            updateProgressBar()
        }
    }

    /**
     * Hidden while it loads: transparent, so it keeps its place and its focus. The spinner meanwhile.
     */
    private fun showPage(show: Boolean) {
        if (!(pageBacking != null)) {
            return
        }

        isPageShown = show
        val alpha = if (show) 1f else 0f
        page.alpha = alpha
        searchGroup.alpha = alpha
        // The art with the page, not behind the spinner before it
        showArt(show && hasArt)
        updateProgressBar()
    }

    private fun updateProgressBar() {
        progress?.visibility = if (isLoading || !isPageShown) View.VISIBLE else View.GONE
    }

    /**
     * The cards of the first rows, bound in the layout after the rows came: waits for them, then the shelves in place
     */
    private fun waitForCards() {
        if (cardsWait != null) {
            return
        }

        val waitPageId = pageId
        cardsWait = object : ViewTreeObserver.OnPreDrawListener {
            override fun onPreDraw(): Boolean {
                rows.viewTreeObserver.removeOnPreDrawListener(this)

                if (cardsWait === this) {
                    cardsWait = null
                }

                // The shelves in place: the ones just inserted fade in
                rows.runWhenSettled {
                    // Not the cards of a channel opened before (see clear)
                    if (waitPageId == this@ChannelController.pageId && isCardsLoading) {
                        isCardsLoading = false
                        showPageIfLoaded()
                    }
                }

                return true
            }
        }
        rows.viewTreeObserver.addOnPreDrawListener(cardsWait)
        // A frame even when nothing else changes (e.g. no rows came): the spinner animates without one, and the hidden page isn't
        // drawn, so a layout rather than an invalidate
        rows.requestLayout()
    }

    private fun loadArt(url: String) {
        isArtLoading = true

        art.load(url) {
            listener(
                pageImage { isLoaded ->
                    // Not the art of a channel opened before (see clear)
                    if (isArtLoading && url == artUrl) {
                        isArtLoading = false
                        hasArt = isLoaded

                        // Otherwise it shows with the page (see showPage)
                        if (isPageShown) {
                            showArt(isLoaded)
                        }

                        showPageIfLoaded()
                    }
                }
            )
        }
    }

    /**
     * Once per channel: the header is updated with each row
     */
    private fun loadAvatar(url: String?) {
        if (url == null || url == avatarUrl) {
            return
        }

        avatarUrl = url
        isAvatarLoading = true

        avatar.load(url) {
            transformations(CircleCropTransformation())
            listener(
                pageImage { _ ->
                    // Not the avatar of a channel opened before (see clear)
                    if (isAvatarLoading && url == avatarUrl) {
                        isAvatarLoading = false
                        showPageIfLoaded()
                    }
                }
            )
        }
    }

    private fun interface OnPageImage {
        fun onPageImage(isLoaded: Boolean)
    }

    private fun updateSubscribeButton() {
        if (!(subscribeTextBacking != null)) {
            return
        }

        subscribeText.setText(
            if (!presenter.isSubscribed) {
                com.campsite1191.cove.R.string.action_subscribe
            } else if (subscribe.isFocused) {
                com.campsite1191.cove.R.string.action_unsubscribe
            } else {
                com.campsite1191.cove.R.string.subscribed_to_channel
            }
        )
    }

    /**
     * The button as wide as the longest of its labels, whichever it shows: the actions after it never move
     */
    private fun reserveSubscribeWidth() {
        var textWidth = 0f

        for (labelResId in intArrayOf(
            com.campsite1191.cove.R.string.action_subscribe,
            com.campsite1191.cove.R.string.subscribed_to_channel,
            com.campsite1191.cove.R.string.action_unsubscribe
        )) {
            textWidth = max(textWidth, Layout.getDesiredWidth(getString(labelResId), subscribeText.paint))
        }

        val params = subscribeText.layoutParams
        params.width = ceil(textWidth.toDouble()).toInt() + subscribeText.compoundPaddingLeft + subscribeText.compoundPaddingRight
        subscribeText.layoutParams = params
        subscribeText.gravity = Gravity.CENTER
    }

    private fun showSearchKeyboard() {
        SimpleEditDialog.showSearch(context, getString(com.campsite1191.cove.R.string.settings_search), null) { query ->
            if (!TextUtils.isEmpty(query)) {
                presenter.onSearchSubmit(query)
            }
            true
        }
    }

    /**
     * The art and its scrim together: a channel without art keeps the background of the skin as it is
     */
    private fun showArt(show: Boolean) {
        val visibility = if (show) View.VISIBLE else View.INVISIBLE
        art.visibility = visibility
        scrim.visibility = visibility
    }

    private fun updateHeader() {
        val channel = presenter.channelProp

        if (channel == null) {
            val id = presenter.channelIdProp
            name.text = if (Helpers.startsWith(id, "@")) id else null
            // No subscriber count, as below for a channel without one: the actions on the same pixels whichever way it was opened
            info.text = null
            info.visibility = View.GONE
            return
        }

        name.setText(channel.displayAuthor() ?: channel.displayTitle())
        info.text = channel.subscriberCount
        info.visibility = if (TextUtils.isEmpty(channel.subscriberCount)) View.GONE else View.VISIBLE

        loadAvatar(channel.preferredImageUrl())
    }

    /**
     * Up from the first shelf goes back to the header actions (the shelves don't let the focus out by themselves).
     * @return true if consumed
     */
    fun onUpKey(): Boolean {
        if (!(rowsBacking != null) || !(actionsBacking != null) || !rows.view.hasFocus() || rows.positionValue > 0) {
            return false
        }

        for (i in 0 until actions.childCount) {
            val action = actions.getChildAt(i)
            if (action.visibility == View.VISIBLE && action.requestFocus()) {
                return true
            }
        }

        return false
    }

    /**
     * Shelves scroll the page up and the header fades out, like the reference.
     */
    private fun onFocusMoved(focused: View?) {
        if (!(pageBacking != null) || focused == null) {
            return
        }

        val inRows = isInside(focused, rows)
        val target = if (inRows) resources.getDimension(R.dimen.channel_rows_focused_top) - resources.getDimension(R.dimen.channel_rows_top) else 0f

        if (page.translationY != target) {
            page.animate().translationY(target).setDuration(Theme.ANIM_SCROLL_MS.toLong()).interpolator = Theme.scrollInterpolator()
            header.animate().alpha(if (inRows) 0f else 1f).setDuration(Theme.ANIM_FAST_MS.toLong())
            art.animate().alpha(if (inRows) 0.4f else 1f).setDuration(Theme.ANIM_SCROLL_MS.toLong())
        }
    }

    private companion object {
        private fun addAction(parent: LinearLayout, iconResId: Int, textResId: Int): View {
            val context = parent.context
            val res = context.resources
            val pill = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                isFocusable = true
                isFocusableInTouchMode = true
                setBackgroundResource(R.drawable.player_pill_bg)
                val pad = res.getDimensionPixelSize(R.dimen.player_pill_padding)
                setPadding(pad, 0, pad, 0)
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, res.getDimensionPixelSize(R.dimen.player_button)).apply {
                    marginEnd = res.getDimensionPixelSize(R.dimen.player_group_gap)
                }
            }
            val icon = AppCompatImageView(context).apply {
                id = R.id.pill_icon
                val size = res.getDimensionPixelSize(R.dimen.player_button_icon)
                layoutParams = LinearLayout.LayoutParams(size, size).apply { marginEnd = res.getDimensionPixelSize(R.dimen.channel_pill_icon_gap) }
                isDuplicateParentStateEnabled = true
                importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
                setImageResource(iconResId)
                ImageViewCompat.setImageTintList(this, ColorStateList.valueOf(ContextCompat.getColor(context, R.color.pill_text)))
            }
            pill.addView(icon)
            val text = TextView(context).apply {
                id = R.id.pill_text
                isDuplicateParentStateEnabled = true
                setTypeface(android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL))
                includeFontPadding = false
                isSingleLine = true
                setTextColor(ContextCompat.getColor(context, R.color.pill_text))
                setTextSize(TypedValue.COMPLEX_UNIT_PX, res.getDimension(R.dimen.player_pill_text))
                setText(textResId)
            }
            pill.addView(text)
            parent.addView(pill)
            return pill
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

        /**
         * An image the page waits for: in, or failed for good. Called before the image is set on its view, in the same pass: the first
         * frame of the page has it. One in the cache is in at once.
         */
        private fun pageImage(callback: OnPageImage): ImageRequest.Listener = object : ImageRequest.Listener {
            override fun onError(request: ImageRequest, result: ErrorResult) {
                callback.onPageImage(false)
            }

            override fun onSuccess(request: ImageRequest, result: SuccessResult) {
                callback.onPageImage(true)
            }
        }
    }
}
