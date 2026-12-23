package com.campsite1191.cove.ui.widgets.browse

import android.app.Activity
import android.content.Context
import android.graphics.Color
import android.graphics.Rect
import android.util.AttributeSet
import android.view.View
import android.widget.TextView
import androidx.annotation.NonNull
import androidx.compose.ui.platform.ComposeView
import androidx.core.content.ContextCompat
import androidx.core.content.res.getColorOrThrow
import androidx.core.content.res.getDrawableOrThrow
import androidx.core.view.isVisible
import androidx.leanback.widget.SearchOrbView
import androidx.leanback.widget.SearchOrbView.Colors
import androidx.leanback.widget.TitleView
import androidx.leanback.widget.TitleViewAdapter
import coil3.asDrawable
import coil3.imageLoader
import coil3.request.CachePolicy
import coil3.request.ImageRequest
import coil3.request.transformations
import coil3.transform.CircleCropTransformation
import com.campsite1191.cove.R
import com.campsite1191.cove.config.prefs.AiSListFilterData
import com.campsite1191.cove.config.prefs.GeneralData
import com.campsite1191.cove.config.prefs.MainUIData
import com.campsite1191.cove.config.prefs.common.DataChangeBase.OnDataChange
import com.campsite1191.cove.di.AccountSelectionEntryPoint
import com.campsite1191.cove.di.AccountSettingsPresenterEntryPoint
import com.campsite1191.cove.di.AiSListFilterDataEntryPoint
import com.campsite1191.cove.di.BrowseEntryPoint
import com.campsite1191.cove.di.ChannelGroupFilterDataEntryPoint
import com.campsite1191.cove.di.CollaborationsDataEntryPoint
import com.campsite1191.cove.di.GeneralDataEntryPoint
import com.campsite1191.cove.di.HideContentDataEntryPoint
import com.campsite1191.cove.di.MainUIDataEntryPoint
import com.campsite1191.cove.di.MediaServiceEntryPoint
import com.campsite1191.cove.di.OldVideosDataEntryPoint
import com.campsite1191.cove.di.OpenedVideosDataEntryPoint
import com.campsite1191.cove.di.PlaybackEntryPoint
import com.campsite1191.cove.di.QuickTogglePresenterEntryPoint
import com.campsite1191.cove.di.StreamedDataEntryPoint
import com.campsite1191.cove.di.ViewManagerEntryPoint
import com.campsite1191.cove.di.WatchLaterDataEntryPoint
import com.campsite1191.cove.manager.MediaServiceManager
import com.campsite1191.cove.manager.MediaServiceManager.AccountChangeListener
import com.campsite1191.cove.media.mediaserviceinterfaces.oauth.Account
import com.campsite1191.cove.model.BrowseSection
import com.campsite1191.cove.playback.ui.playerglue.tooltips.TooltipCompatHandler
import com.campsite1191.cove.ui.widgets.search.LongClickSearchOrbView
import com.campsite1191.cove.ui.widgets.time.CornerClocksUpdater
import com.campsite1191.cove.ui.widgets.time.setTitleClocksContent
import com.campsite1191.cove.util.Utils
import com.campsite1191.cove.util.ViewUtil
import com.campsite1191.cove.view.PlaybackView

/**
 * View that supports dpad navigation between children<br></br>
 * NOTE: You should set android:nextFocusLeft and android:nextFocusRight<br></br>
 * https://stackoverflow.com/questions/38169378/use-multiple-orb-buttons-or-other-buttons-in-the-leanbacks-title-view<br></br>
 * https://stackoverflow.com/questions/40802470/add-button-to-browsefragment
 */
class NavigateTitleView :
    TitleView,
    OnDataChange,
    AccountChangeListener {
    private lateinit var accountView: LongClickSearchOrbView

    // The Videos/Shorts toggle of Watch later, History and My videos (see setKindToggle)
    private var kindToggleView: SearchOrbView? = null
    private var isKindToggleShown = false
    private var isShortsShown = false
    private lateinit var quickToggleView: SearchOrbView
    private var exitPip: SearchOrbView? = null
    private var pipTitle: TextView? = null
    private var searchVisibility = View.INVISIBLE
    private var brandingVisibility = View.INVISIBLE
    private lateinit var globalClock: ComposeView
    private var clockUpdater: CornerClocksUpdater? = null
    private lateinit var searchOrbView: SearchOrbView
    private var initDone = false
    private var flags = TitleViewAdapter.FULL_VIEW_VISIBLE
    private var iconWidth = 0
    private var iconHeight = 0
    private var isSearchOrbEnabled = false
    private var isAccountViewEnabled = false
    private var isQuickToggleViewEnabled = false
    private var isGlobalClockEnabled = false

    // Held here, the data keeps its listeners weakly. Doesn't reload the other buttons (e.g. the avatar).
    private val onQuickToggleChange = OnDataChange { updateQuickToggle() }

    constructor(context: Context) : super(context)

    constructor(context: Context, attrs: AttributeSet?) : super(context, attrs)

    constructor(context: Context, attrs: AttributeSet?, defStyleAttr: Int) : super(context, attrs, defStyleAttr) {
        // findViewById is null in constructor. Init mAccountView later.
    }

    override fun focusSearch(focused: View?, direction: Int): View? {
        var nextFoundFocusableViewInLayout: View? = null

        // Only concerned about focusing left and right at the moment
        if (direction == View.FOCUS_LEFT || direction == View.FOCUS_RIGHT) {
            // Try to find the next focusable item in this layout for the supplied direction
            val nextFoundFocusableViewInLayoutId = when (direction) {
                View.FOCUS_LEFT -> focused?.nextFocusLeftId ?: -1
                View.FOCUS_RIGHT -> focused?.nextFocusRightId ?: -1
                else -> -1
            }

            // View id for next focus direction found....get the View
            if (nextFoundFocusableViewInLayoutId != -1) {
                nextFoundFocusableViewInLayout = findViewById(nextFoundFocusableViewInLayoutId)
            }
        }

        //  Return the found View in the layout if it's focusable
        val next = nextFoundFocusableViewInLayout
        return if (next != null && next != focused && next.isFocusable) {
            if (next.isVisible) {
                next
            } else {
                focusSearch(next, direction)
            }
        } else {
            // No focusable view found in layout...propagate to super (should invoke the BrowseFrameLayout.OnFocusSearchListener
            super.focusSearch(focused, direction)
        }
    }

    override fun onRequestFocusInDescendants(direction: Int, previouslyFocusedRect: Rect?): Boolean {
        // Gives focus to the SearchOrb first....if not...default to normal descendant focus search
        return searchAffordanceView.requestFocus() ||
            super.onRequestFocusInDescendants(direction, previouslyFocusedRect)
    }

    override fun updateComponentsVisibility(flags: Int) {
        // Fix for: Fatal Exception: java.lang.IllegalStateException
        // Fragment has not been attached yet.
        // Inside: super.updateComponentsVisibility(flags);
        if (windowToken == null) {
            return
        }

        super.updateComponentsVisibility(flags)

        init()

        this.flags = flags

        searchVisibility = if (flags and TitleViewAdapter.SEARCH_VIEW_VISIBLE == TitleViewAdapter.SEARCH_VIEW_VISIBLE) {
            View.VISIBLE
        } else {
            View.INVISIBLE
        }

        brandingVisibility = if (flags and TitleViewAdapter.BRANDING_VIEW_VISIBLE == TitleViewAdapter.BRANDING_VIEW_VISIBLE) {
            View.VISIBLE
        } else {
            View.INVISIBLE
        }

        if (isSearchOrbEnabled) {
            searchOrbView.visibility = View.GONE
        }

        if (isAccountViewEnabled) {
            accountView.visibility = searchVisibility
        }

        // Gone on the other sections: the buttons after it sit next to the account button
        kindToggleView?.visibility = if (isKindToggleShown) searchVisibility else View.GONE

        if (isQuickToggleViewEnabled) {
            quickToggleView.visibility = searchVisibility
        }

        val exitPip = exitPip
        if (exitPip != null && (PlaybackEntryPoint.from(context).isRunningInBackground() || searchVisibility != View.VISIBLE)) {
            exitPip.visibility = searchVisibility
            pipTitle?.visibility = searchVisibility
        }

        if (isGlobalClockEnabled) {
            globalClock.visibility = brandingVisibility
        }
    }

    private fun init() {
        if (initDone) {
            return
        }

        MediaServiceEntryPoint.from(context).addAccountListener(this)

        setupButtons()

        val mainUIData = MainUIDataEntryPoint.from(context)
        mainUIData.setOnChange(this)

        OldVideosDataEntryPoint.from(context).setOnChange(onQuickToggleChange)
        HideContentDataEntryPoint.from(context).setOnChange(onQuickToggleChange)
        WatchLaterDataEntryPoint.from(context).setOnChange(onQuickToggleChange)
        AiSListFilterDataEntryPoint.from(context).setOnChange(onQuickToggleChange)
        StreamedDataEntryPoint.from(context).setOnChange(onQuickToggleChange)
        CollaborationsDataEntryPoint.from(context).setOnChange(onQuickToggleChange)
        // The watched quick toggle waits for a watched option, some of them are here
        ChannelGroupFilterDataEntryPoint.from(context).setOnChange(onQuickToggleChange)
        OpenedVideosDataEntryPoint.from(context).setOnChange(onQuickToggleChange)

        initDone = true
    }

    private fun setupButtons() {
        val mainUIData = MainUIDataEntryPoint.from(context)

        searchOrbView = findViewById(R.id.title_orb)

        accountView = findViewById(R.id.account_orb)
        accountView.setOnOrbClickedListener { AccountSelectionEntryPoint.from(context).nextAccountOrDialog() }
        accountView.setOnOrbLongClickedListener {
            AccountSettingsPresenterEntryPoint.from(context).show()
            true
        }
        TooltipCompatHandler.setTooltipText(
            accountView,
            context.getString(com.campsite1191.cove.R.string.settings_accounts)
        )

        kindToggleView = findViewById(R.id.kind_toggle_orb)
        kindToggleView?.setOnOrbClickedListener {
            val presenter = BrowseEntryPoint.from(context)
            val section: BrowseSection? = presenter.currentSection

            if (section != null) {
                presenter.toggleKind(section.id)
            }
        }
        updateKindToggleIcon()

        quickToggleView = findViewById(R.id.quick_toggle_orb)
        quickToggleView.setOnOrbClickedListener {
            QuickTogglePresenterEntryPoint.from(context).onClick()
            updateQuickToggleIcon()
        }

        exitPip = findViewById(R.id.exit_pip)
        pipTitle = findViewById(R.id.pip_title)
        exitPip?.setOnOrbClickedListener { ViewManagerEntryPoint.from(context).startView(PlaybackView::class.java) }
        pipTitle?.let {
            ViewUtil.enableMarquee(it)
            ViewUtil.setTextScrollSpeed(it, mainUIData.cardTextScrollSpeed)
        }
        TooltipCompatHandler.setTooltipText(
            exitPip,
            context.getString(com.campsite1191.cove.R.string.return_to_background_video)
        )

        globalClock = findViewById(R.id.global_clock)
        val updater = CornerClocksUpdater(context)
        clockUpdater = updater
        globalClock.setTitleClocksContent(updater, Color.WHITE)

        updateButtonsVisibility()
    }

    private fun updateGlobalClock() {
        globalClock.visibility = if (isGlobalClockEnabled) View.VISIBLE else View.GONE
        clockUpdater?.showClock = isGlobalClockEnabled
        clockUpdater?.showDate = isGlobalClockEnabled
        clockUpdater?.setEnabled(isGlobalClockEnabled)
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()

        clockUpdater?.setEnabled(false)
    }

    private fun updateButtonsVisibility() {
        val mainUIData = MainUIDataEntryPoint.from(context)

        isSearchOrbEnabled = !mainUIData.isTopButtonEnabled(MainUIData.TOP_BUTTON_SEARCH)
        // Another account would leave Child mode (it's kept per account)
        isAccountViewEnabled = !isChildMode && mainUIData.isTopButtonEnabled(MainUIData.TOP_BUTTON_BROWSE_ACCOUNTS)
        isQuickToggleViewEnabled = isQuickToggleShown
        isGlobalClockEnabled = GeneralDataEntryPoint.from(context).isGlobalClockEnabled

        searchOrbView.visibility = if (isSearchOrbEnabled) View.VISIBLE else View.GONE
        accountView.visibility = if (isAccountViewEnabled) View.VISIBLE else View.GONE
        quickToggleView.visibility = if (isQuickToggleViewEnabled) View.VISIBLE else View.GONE
        updateGlobalClock()

        Utils.postDelayed({ updateAccountIcon() }, 1_000) // give a time to engine to fetch an updated icon url
        // updateAccountIcon();
        updateQuickToggleIcon()
    }

    override fun onVisibilityChanged(changedView: View, visibility: Int) {
        super.onVisibilityChanged(changedView, visibility)

        if (visibility == View.VISIBLE) { // scroll grid up, scroll grid down
            applyPipParameters()
        }
    }

    override fun onWindowFocusChanged(hasWindowFocus: Boolean) {
        super.onWindowFocusChanged(hasWindowFocus)

        if (hasWindowFocus) { // pip window closed, dialog closed
            applyPipParameters()
            // The quick toggles are changed in the settings and in the panel of the button
            updateQuickToggle()
        }
    }

    override fun onAccountChanged(account: Account?) {
        updateAccountIcon()
    }

    private fun applyPipParameters() {
        val exitPip = exitPip
        if (exitPip != null) {
            val newVisibility = if (PlaybackEntryPoint.from(context).isRunningInBackground()) searchVisibility else View.INVISIBLE
            exitPip.visibility = newVisibility
            pipTitle?.visibility = newVisibility

            if (newVisibility == View.VISIBLE) {
                val video = PlaybackEntryPoint.from(context).getVideo()
                pipTitle?.text = if (video != null) String.format("%s - %s", video.displayTitle(), video.displayAuthor()) else ""
            }
        }
    }

    private fun updateAccountIcon() {
        if (!isAccountViewEnabled) {
            return
        }

        val current = MediaServiceEntryPoint.from(context).getSelectedAccount()

        if (current != null && current.avatarImageUrl != null) {
            loadIcon(accountView, current.avatarImageUrl!!, false)
            val accountName = current.name ?: current.email
            // TooltipCompatHandler.setTooltipText(mAccountView, Utils.updateTooltip(getContext(), accountName));
            TooltipCompatHandler.setTooltipText(accountView, accountName)
        } else {
            val orbColors = accountView.getOrbColors()
            accountView.setOrbColors(
                LongClickSearchOrbView.Colors(
                    orbColors.color,
                    orbColors.brightColor,
                    ContextCompat.getColor(context, R.color.orb_icon_color)
                )
            )
            accountView.setOrbIcon(
                ContextCompat.getDrawable(
                    context,
                    com.campsite1191.cove.R.drawable.browse_title_account
                )
            )
            TooltipCompatHandler.setTooltipText(
                accountView,
                context.getString(com.campsite1191.cove.R.string.dialog_account_none)
            )
        }
    }

    /**
     * The Videos/Shorts toggle of the section shown in the browse screen (see BrowsePresenter.hasKindToggle): the kind its grid shows,
     * by its icon; OK shows the other (see BrowsePresenter.toggleKind). Right after the account button, spaced as the buttons before it.
     * Gone elsewhere: the quick toggle takes its place next to the account button.
     */
    fun setKindToggle(isShown: Boolean, isShorts: Boolean) {
        isKindToggleShown = isShown
        isShortsShown = isShorts

        if (kindToggleView == null) {
            return
        }

        kindToggleView?.visibility = if (isShown) searchVisibility else View.GONE
        updateKindToggleIcon()
    }

    /**
     * By its icon alone, no tooltip. Its name only for what reads the screen aloud.
     */
    private fun updateKindToggleIcon() {
        val kindToggle = kindToggleView ?: return
        kindToggle.setOrbIcon(
            ContextCompat.getDrawable(
                context,
                if (isShortsShown) R.drawable.ic_shorts else R.drawable.ic_smart_display
            ) ?: return
        )
        kindToggle.contentDescription = context.getString(
            if (isShortsShown) {
                com.campsite1191.cove.R.string.header_shorts
            } else {
                com.campsite1191.cove.R.string.context_menu_videos
            }
        )
    }

    /**
     * Shown while a filter has its quick toggle enabled
     */
    private fun updateQuickToggle() {
        if (!::quickToggleView.isInitialized) {
            return
        }

        isQuickToggleViewEnabled = isQuickToggleShown
        quickToggleView.visibility = if (isQuickToggleViewEnabled) searchVisibility else View.GONE
        updateQuickToggleIcon()
    }

    /**
     * Not in Child mode: the filters are set by the parent
     */
    private val isQuickToggleShown: Boolean
        get() = !isChildMode && QuickTogglePresenterEntryPoint.from(context).isEnabled()

    /**
     * Turning it on or off changes the top buttons too (see GeneralSettingsPresenter.enableChildMode), so the buttons are updated
     */
    private val isChildMode: Boolean
        get() = GeneralDataEntryPoint.from(context).isChildModeEnabled

    /**
     * Same orb and icon in all the states, the three lines of the quick toggles: with a single filter it toggles it, its state in the
     * tooltip; else it opens the panel with them all
     */
    private fun updateQuickToggleIcon() {
        if (!isQuickToggleViewEnabled || !::quickToggleView.isInitialized) {
            return
        }

        val presenter = QuickTogglePresenterEntryPoint.from(context)
        val toggle = presenter.getSingleToggle()

        quickToggleView.setOrbIcon(ContextCompat.getDrawable(context, R.drawable.browse_title_quick_toggles) ?: return)
        TooltipCompatHandler.setTooltipText(
            quickToggleView,
            if (toggle == -1) {
                context.getString(com.campsite1191.cove.R.string.quick_toggles)
            } else {
                presenter.getState(toggle)
            }
        )
    }

    private fun loadIcon(view: View?, url: String, useCache: Boolean) {
        if (view == null) {
            return
        }

        // The view with GONE visibility has zero width and height
        if (view.width <= 0 || view.height <= 0) {
            Utils.postDelayed({ loadIcon(view, url, useCache) }, 500)
            return
        }

        val context = view.context

        if (context is Activity && !Utils.checkActivity(context)) {
            return
        }

        // Size of the view might increase after icon change (bug on some firmwares). So, it's better to cache initial values.
        if (iconWidth == 0 || iconHeight == 0) {
            iconWidth = view.width
            iconHeight = view.height
        }

        try {
            loadIcon(context, view, url, iconWidth, iconHeight, useCache)
        } catch (e: ExceptionInInitializerError) {
            // Coil Kivi error
            e.printStackTrace()
        }
    }

    override fun onDataChange() {
        try {
            updateButtonsVisibility()
            updateComponentsVisibility(flags)
        } catch (e: IllegalStateException) {
            // Fragment BrowseFragment has not been attached yet.
            e.printStackTrace()
        }
    }

    companion object {
        private fun loadIcon(
            context: Context,
            view: View,
            url: String,
            iconWidth: Int,
            iconHeight: Int,
            useCache: Boolean
        ) {
            context.imageLoader.enqueue(
                ImageRequest.Builder(context)
                    .data(url)
                    .size(iconWidth, iconHeight)
                    .transformations(CircleCropTransformation()) // resize image
                    .diskCachePolicy(if (useCache) CachePolicy.ENABLED else CachePolicy.DISABLED)
                    .memoryCachePolicy(CachePolicy.DISABLED)
                    .target(
                        onSuccess = { image ->
                            val resource = image.asDrawable(context.resources)
                            when (view) {
                                is SearchOrbView -> {
                                    view.getOrbColors()?.let {
                                        view.setOrbColors(Colors(it.color, it.brightColor, Color.TRANSPARENT))
                                    }
                                    view.setOrbIcon(resource)
                                }

                                is LongClickSearchOrbView -> {
                                    view.getOrbColors()?.let {
                                        view.setOrbColors(
                                            LongClickSearchOrbView.Colors(
                                                it.color,
                                                it.brightColor,
                                                Color.TRANSPARENT
                                            )
                                        )
                                    }
                                    view.setOrbIcon(resource)
                                }
                            }
                        }
                    )
                    .build()
            )
        }
    }
}
