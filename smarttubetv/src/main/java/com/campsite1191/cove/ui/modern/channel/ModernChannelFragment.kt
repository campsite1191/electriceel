package com.campsite1191.cove.ui.modern.channel

import android.graphics.drawable.Drawable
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
import androidx.fragment.app.Fragment
import androidx.leanback.widget.SinglePresenterSelector
import com.bumptech.glide.Glide
import com.bumptech.glide.load.DataSource
import com.bumptech.glide.load.engine.GlideException
import com.bumptech.glide.load.resource.bitmap.CircleCrop
import com.bumptech.glide.request.RequestListener
import com.bumptech.glide.request.target.Target
import com.campsite1191.cove.sharedutils.helpers.Helpers
import com.campsite1191.cove.smartyoutubetv2.common.app.models.data.Video
import com.campsite1191.cove.smartyoutubetv2.common.app.models.data.VideoGroup
import com.campsite1191.cove.smartyoutubetv2.common.app.presenters.ChannelPresenter
import com.campsite1191.cove.smartyoutubetv2.common.app.presenters.dialogs.menu.VideoMenuPresenter
import com.campsite1191.cove.smartyoutubetv2.common.app.views.ChannelView
import com.campsite1191.cove.smartyoutubetv2.common.misc.CrashRestorer
import com.campsite1191.cove.smartyoutubetv2.common.prefs.MainUIData
import com.campsite1191.cove.smartyoutubetv2.common.utils.SimpleEditDialog
import com.campsite1191.cove.R
import com.campsite1191.cove.presenter.CardHold
import com.campsite1191.cove.ui.modern.browse.ModernRowsView
import com.campsite1191.cove.ui.modern.common.ModernSpinner
import com.campsite1191.cove.ui.modern.common.ModernTheme
import com.campsite1191.cove.ui.modern.search.ModernVoiceMic
import com.campsite1191.cove.ui.modern.search.ModernVoiceSearch
import com.campsite1191.cove.ui.modern.widgets.ModernCardPresenter
import kotlin.math.ceil
import kotlin.math.max

/**
 * Channel page: the channel's art in the background (none when it has none), the mic and the search box of the main screen
 * searching inside the channel, header with actions, shelves below. The page shows once its rows, its art, its avatar and the images
 * of its first cards are in, all at once: nothing pops in after it.
 */
class ModernChannelFragment : Fragment(), ChannelView {
    private lateinit var actions: LinearLayout
    private lateinit var presenter: ChannelPresenter
    private lateinit var crashRestorer: CrashRestorer
    private lateinit var page: View
    private lateinit var header: View
    private lateinit var art: ImageView
    private lateinit var scrim: View
    private lateinit var avatar: ImageView
    private lateinit var name: TextView
    private lateinit var info: TextView
    private lateinit var rows: ModernRowsView
    private var progress: View? = null
    private lateinit var searchGroup: View
    private lateinit var mic: View
    private lateinit var voiceMic: ModernVoiceMic
    private lateinit var searchBox: TextView
    private lateinit var voice: ModernVoiceSearch
    private lateinit var subscribe: View
    private lateinit var subscribeText: TextView
    private var firstVideo: Video? = null
    private lateinit var cardHold: CardHold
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
        super.onCreate(null)
        crashRestorer = CrashRestorer(context, savedInstanceState)
        isFragmentCreated = true
        presenter = ChannelPresenter.instance(context)
        presenter.view = this
    }

    @Nullable
    override fun onCreateView(
        @NonNull inflater: LayoutInflater,
        @Nullable container: ViewGroup?,
        @Nullable savedInstanceState: Bundle?
    ): View {
        val root = inflater.inflate(R.layout.modern_channel, container, false)
        page = root.findViewById(R.id.modern_channel_page)
        header = root.findViewById(R.id.modern_channel_header)
        art = root.findViewById(R.id.modern_channel_art)
        scrim = root.findViewById(R.id.modern_channel_scrim)
        avatar = root.findViewById(R.id.modern_channel_avatar)
        name = root.findViewById(R.id.modern_channel_name)
        info = root.findViewById(R.id.modern_channel_info)
        progress = root.findViewById(R.id.modern_channel_progress)
        ModernSpinner.apply(progress as ProgressBar)

        val cardPresenter = ModernCardPresenter()
        // As the classic screens: the cards bound together show together, with their images (see CardHold). The page with its first ones.
        cardHold = CardHold()
        cardPresenter.enableImageHold(cardHold)
        cardPresenter.setOnItemViewLongPressedListener { _, item ->
            if (item is Video) {
                presenter.onVideoItemLongClicked(item)
            }
        }
        rows = ModernRowsView(requireContext(), presenter, SinglePresenterSelector(cardPresenter))
        rows.setContentLeft(resources.getDimensionPixelSize(R.dimen.modern_channel_left))
        rows.setEnlargeFocusedShelf(false)
        (root.findViewById<FrameLayout>(R.id.modern_channel_rows)).addView(rows)

        val actions = root.findViewById<LinearLayout>(R.id.modern_channel_actions)
        this.actions = actions
        addAction(inflater, actions, R.drawable.modern_ic_play_arrow_filled, com.campsite1191.cove.smartyoutubetv2.common.R.string.play_video).setOnClickListener {
            firstVideo?.let { presenter.onVideoItemClicked(it) }
        }
        // As YouTube's: Subscribe, or Subscribed, which reads Unsubscribe while it's focused. A press does what it reads.
        subscribe = addAction(inflater, actions, R.drawable.modern_ic_notifications, com.campsite1191.cove.smartyoutubetv2.common.R.string.action_subscribe)
        subscribeText = subscribe.findViewById(R.id.modern_pill_text)
        reserveSubscribeWidth()
        subscribe.setOnClickListener {
            presenter.toggleSubscribe()
            updateSubscribeButton()
        }
        subscribe.setOnFocusChangeListener { _, _ -> updateSubscribeButton() }
        // The channel's menu, which a press opened before (e.g. subscription groups, blocking the channel)
        subscribe.setOnLongClickListener {
            val channel = presenter.getChannel()
            val context = context
            if (channel != null && context != null) {
                VideoMenuPresenter.instance(context).showMenu(channel)
            }
            true
        }

        // UI setting: search inside the channel and sort its videos, like the classic channel header. The search is the mic and
        // the search box of the main screen (see modern_channel), its results in place of the rows; the sort an action.
        val isSearchEnabled = MainUIData.instance(context).isChannelSearchBarEnabled
        searchGroup = root.findViewById(R.id.modern_channel_search_group)
        searchGroup.visibility = if (isSearchEnabled) View.VISIBLE else View.INVISIBLE
        searchBox = root.findViewById(R.id.modern_top_bar_search)
        searchBox.setOnClickListener { showSearchKeyboard() }
        mic = root.findViewById(R.id.modern_top_bar_mic)
        // Listening in the accent of the scheme and throbbing, as the mic of the search screen
        voiceMic = ModernVoiceMic(root.findViewById(R.id.modern_top_bar_mic))
        mic.setOnClickListener { voice.start() }
        voice = ModernVoiceSearch(requireContext(), object : ModernVoiceSearch.Callback {
            override fun onListening(listening: Boolean) {
                voiceMic.setListening(listening)
                searchBox.setText(if (listening) androidx.leanback.R.string.lb_search_bar_hint_speech else com.campsite1191.cove.smartyoutubetv2.common.R.string.settings_search)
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
                // As the search screen: the keyboard, with its own voice input where it has one
                showSearchKeyboard()
            }
        })

        if (isSearchEnabled) {
            addAction(inflater, actions, R.drawable.modern_ic_swap_vert, com.campsite1191.cove.smartyoutubetv2.common.R.string.search_sorting).setOnClickListener { presenter.onSearchSettingsClicked() }
        }

        return root
    }

    override fun onViewCreated(@NonNull view: View, @Nullable savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        view.viewTreeObserver.addOnGlobalFocusChangeListener(focusListener)
        presenter.onViewInitialized()
        crashRestorer.restoreHeader { idx, _ -> setPosition(idx) }
        crashRestorer.restorePlayback()
        updateHeader()
        updateSubscribeButton()
    }

    override fun onPause() {
        super.onPause()
        if (this::voice.isInitialized) voice.stop()
    }

    override fun onSaveInstanceState(@NonNull outState: Bundle) {
        super.onSaveInstanceState(outState)
        crashRestorer.persistHeaderIndex(outState, rows.getPosition())
    }

    override fun onResume() {
        super.onResume()
        if (!isFragmentCreated) {
            presenter.onViewResumed()
        }
        isFragmentCreated = false
        // Back from the channel's menu, which subscribes too
        updateSubscribeButton()
    }

    override fun onDestroyView() {
        view?.viewTreeObserver?.removeOnGlobalFocusChangeListener(focusListener)
        super.onDestroyView()
    }

    override fun onDestroy() {
        super.onDestroy()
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
        if (artUrl == null && videoGroup.getMediaGroup() != null) {
            artUrl = videoGroup.getMediaGroup()!!.channelBannerUrl

            if (artUrl != null) {
                loadArt(artUrl!!)
            }
        }

        updateHeader()
        // Subscribed as the page has it, once it's loaded (see ChannelPresenter.isSubscribed)
        updateSubscribeButton()
    }

    override fun setPosition(index: Int) {
        rows.setPosition(index)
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
        Glide.with(this).clear(art)
        art.setImageDrawable(null)
        Glide.with(this).clear(avatar)
        showArt(false)
        // Till all of it is in (see showPageIfLoaded)
        showPage(false)
        updateSubscribeButton()
    }

    // Internal

    /**
     * The page shows once all of it is in, at once: nothing pops in after it. No time limit, as for the cards (see CardHold): an image
     * that failed for good (Glide's timeouts) is left out.
     */
    private fun showPageIfLoaded() {
        if (!isLoading && !isArtLoading && !isAvatarLoading && !isCardsLoading) {
            showPage(true)
        } else {
            updateProgressBar()
        }
    }

    /**
     * Hidden while it loads, as a held card (see CardHold): transparent, so it keeps its place and its focus. The spinner meanwhile.
     */
    private fun showPage(show: Boolean) {
        if (!this::page.isInitialized) {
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
     * The cards of the first rows, bound in the layout after the rows came: held till their images are in (see CardHold)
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

                // The images of the cards, then the shelves in place: the ones just inserted fade in
                cardHold.runWhenShown {
                    rows.runWhenSettled {
                        // Not the cards of a channel opened before (see clear)
                        if (waitPageId == this@ModernChannelFragment.pageId && isCardsLoading) {
                            isCardsLoading = false
                            showPageIfLoaded()
                        }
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

        Glide.with(this)
            .load(url)
            .listener(pageImage { isLoaded ->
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
            })
            .into(art)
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

        Glide.with(this)
            .load(url)
            .transform(CircleCrop())
            .listener(pageImage { _ ->
                // Not the avatar of a channel opened before (see clear)
                if (isAvatarLoading && url == avatarUrl) {
                    isAvatarLoading = false
                    showPageIfLoaded()
                }
            })
            .into(avatar)
    }

    private fun interface OnPageImage {
        fun onPageImage(isLoaded: Boolean)
    }

    private fun updateSubscribeButton() {
        if (!this::subscribeText.isInitialized) {
            return
        }

        subscribeText.setText(
            if (!presenter.isSubscribed) com.campsite1191.cove.smartyoutubetv2.common.R.string.action_subscribe
            else if (subscribe.isFocused) com.campsite1191.cove.smartyoutubetv2.common.R.string.action_unsubscribe
            else com.campsite1191.cove.smartyoutubetv2.common.R.string.subscribed_to_channel
        )
    }

    /**
     * The button as wide as the longest of its labels, whichever it shows: the actions after it never move
     */
    private fun reserveSubscribeWidth() {
        var textWidth = 0f

        for (labelResId in intArrayOf(
            com.campsite1191.cove.smartyoutubetv2.common.R.string.action_subscribe,
            com.campsite1191.cove.smartyoutubetv2.common.R.string.subscribed_to_channel,
            com.campsite1191.cove.smartyoutubetv2.common.R.string.action_unsubscribe
        )) {
            textWidth = max(textWidth, Layout.getDesiredWidth(getString(labelResId), subscribeText.paint))
        }

        val params = subscribeText.layoutParams
        params.width = ceil(textWidth.toDouble()).toInt() + subscribeText.compoundPaddingLeft + subscribeText.compoundPaddingRight
        subscribeText.layoutParams = params
        subscribeText.gravity = Gravity.CENTER
    }

    private fun showSearchKeyboard() {
        SimpleEditDialog.showSearch(context, getString(androidx.leanback.R.string.lb_search_bar_hint), null) { query ->
            if (!TextUtils.isEmpty(query)) {
                presenter.onSearchSubmit(query)
            }
            true
        }
    }

    /**
     * The art and its scrim together: a channel without art keeps the background of the skin as it is (e.g. the hybrid's)
     */
    private fun showArt(show: Boolean) {
        val visibility = if (show) View.VISIBLE else View.INVISIBLE
        art.visibility = visibility
        scrim.visibility = visibility
    }

    private fun updateHeader() {
        val channel = presenter.getChannel()

        if (channel == null) {
            val id = presenter.getChannelId()
            name.text = if (Helpers.startsWith(id, "@")) id else null
            // No subscriber count, as below for a channel without one: the actions on the same pixels whichever way it was opened
            info.text = null
            info.visibility = View.GONE
            return
        }

        name.setText(Helpers.firstNonNull(channel.getAuthor(), channel.getTitle()))
        info.text = channel.subscriberCount
        info.visibility = if (TextUtils.isEmpty(channel.subscriberCount)) View.GONE else View.VISIBLE

        loadAvatar(channel.getCardImageUrl())
    }

    /**
     * Up from the first shelf goes back to the header actions (the shelves don't let the focus out by themselves).
     * @return true if consumed
     */
    fun onUpKey(): Boolean {
        if (!this::rows.isInitialized || !this::actions.isInitialized || !rows.getView().hasFocus() || rows.getPosition() > 0) {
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
        if (!this::page.isInitialized || focused == null) {
            return
        }

        val inRows = isInside(focused, rows)
        val target = if (inRows) resources.getDimension(R.dimen.modern_channel_rows_focused_top) - resources.getDimension(R.dimen.modern_channel_rows_top) else 0f

        if (page.translationY != target) {
            page.animate().translationY(target).setDuration(ModernTheme.ANIM_SCROLL_MS.toLong()).interpolator = ModernTheme.scrollInterpolator()
            header.animate().alpha(if (inRows) 0f else 1f).setDuration(ModernTheme.ANIM_FAST_MS.toLong())
            art.animate().alpha(if (inRows) 0.4f else 1f).setDuration(ModernTheme.ANIM_SCROLL_MS.toLong())
        }
    }

    private companion object {
        private fun addAction(inflater: LayoutInflater, parent: LinearLayout, iconResId: Int, textResId: Int): View {
            val pill = inflater.inflate(R.layout.modern_channel_pill, parent, false)
            (pill.findViewById<ImageView>(R.id.modern_pill_icon)).setImageResource(iconResId)
            (pill.findViewById<TextView>(R.id.modern_pill_text)).setText(textResId)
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
        private fun pageImage(callback: OnPageImage): RequestListener<Drawable> {
            return object : RequestListener<Drawable> {
                override fun onLoadFailed(
                    @Nullable e: GlideException?,
                    model: Any?,
                    target: Target<Drawable>,
                    isFirstResource: Boolean
                ): Boolean {
                    callback.onPageImage(false)
                    return false
                }

                override fun onResourceReady(
                    resource: Drawable,
                    model: Any?,
                    target: Target<Drawable>,
                    dataSource: DataSource,
                    isFirstResource: Boolean
                ): Boolean {
                    callback.onPageImage(true)
                    return false
                }
            }
        }
    }
}
